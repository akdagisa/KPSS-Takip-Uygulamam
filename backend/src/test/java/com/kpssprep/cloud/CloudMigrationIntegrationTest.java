package com.kpssprep.cloud;

import com.kpssprep.auth.AccountService;
import com.kpssprep.backup.BackupService;
import com.kpssprep.common.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Aynı sunucuda ikinci bir veritabanı "bulut" yerine geçer. */
@SpringBootTest(properties = "app.backup.enabled=false")
@Testcontainers(disabledWithoutDocker = true)
class CloudMigrationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired CloudMigration migration;
    @Autowired BackupService backups;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;
    @Autowired DataSource source;

    private DataSource target;
    private JdbcClient cloud;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.sql("drop database if exists bulut").update();
        jdbc.sql("create database bulut").update();
        try (var c = source.getConnection()) {
            String url = c.getMetaData().getURL().replaceFirst("(//[^/]+/)[^?]+", "$1bulut");
            target = new DriverManagerDataSource(url, postgres.getUsername(), postgres.getPassword());
        }
        cloud = JdbcClient.create(target);
        accounts.setCredentials("isa", "çok-uzun-şifre-1");

        // Tüm tablolar: silinmiş kayıt (id boşluğu), taşınmış görev, çalışan kronometre, deneme ve zayıf konu dahil.
        jdbc.sql("""
                truncate subject, study_task, study_session, mock_exam, calendar_event, milestone restart identity cascade;
                insert into subject (user_id, name) values (1, 'Silinecek'), (1, 'Matematik'), (1, 'Türkçe');
                delete from subject where name = 'Silinecek';
                insert into topic (subject_id, name, notes) values (3, 'Paragraf', 'ğüşıöç "tırnak"'), (2, 'Problemler', null);
                insert into topic_review (topic_id, reviewed_on, quality, stage_after, next_review_on) values (1, '2026-12-01', 3, 1, '2026-12-08');
                insert into study_task (user_id, subject_id, topic_id, task_date, planned_minutes, study_type, status)
                    values (1, 2, 2, '2026-12-01', 40, 'PRACTICE', 'PLANNED');
                insert into study_task (user_id, subject_id, topic_id, task_date, planned_minutes, study_type, status, carried_from_task_id)
                    values (1, 2, 2, '2026-12-02', 40, 'PRACTICE', 'PLANNED', 1);
                insert into study_session (user_id, subject_id, topic_id, task_id, started_at, ended_at, study_type, status, source, client_request_id)
                    values (1, 2, 2, 2, '2026-12-02T08:00:00.123456Z', '2026-12-02T09:00:00Z', 'PRACTICE', 'COMPLETED', 'MANUAL', gen_random_uuid()),
                           (1, 3, 1, null, '2026-12-03T08:00:00Z', null, 'PRACTICE', 'RUNNING', 'TIMER', gen_random_uuid());
                insert into mock_exam (user_id, exam_type_id, name, exam_date, wrongs_per_correct)
                    select 1, min(id), 'Deneme 1', '2026-12-05', 4 from exam_type;
                insert into mock_exam_result (mock_exam_id, subject_id, correct_count, wrong_count, blank_count) values (1, 3, 25, 4, 1);
                insert into mock_exam_weak_topic (mock_exam_id, topic_id) values (1, 1);
                insert into milestone (user_id, title, target_date) values (1, 'İlk 10 deneme', '2027-03-01');
                """).update();
    }

    @Test
    void copiesEverything_keepsLogin_andLeavesSourceUntouched() {
        var before = CloudMigration.comparable(backups.export());
        assertThat(migration.copyTo(target).alreadyThere()).isFalse();

        assertThat(cloud.sql("select count(*) from study_session").query(Integer.class).single()).isEqualTo(2);
        assertThat(cloud.sql("select s.name from topic t join subject s on s.id = t.subject_id where t.name = 'Paragraf'")
                .query(String.class).single()).isEqualTo("Türkçe");
        String hash = "select password_hash from app_user where username = 'isa'";
        assertThat(cloud.sql(hash).query(String.class).single()).isEqualTo(jdbc.sql(hash).query(String.class).single());
        assertThat(CloudMigration.comparable(backups.export())).isEqualTo(before);
    }

    @Test
    void secondRunChangesNothing() {
        migration.copyTo(target);
        assertThat(migration.copyTo(target).alreadyThere()).isTrue();
        assertThat(cloud.sql("select count(*) from subject").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void refusesToOverwriteDifferentRecords() {
        migration.copyTo(target);
        cloud.sql("insert into subject (user_id, name) values (1, 'Telefondan eklendi')").update();
        assertThatThrownBy(() -> migration.copyTo(target)).isInstanceOf(BusinessRuleException.class).hasMessageContaining("farklı kayıtlar");
        assertThat(cloud.sql("select count(*) from subject where name = 'Telefondan eklendi'").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void ifCopyDiffers_cloudStaysEmpty() {
        migration.copyTo(target); // tabloları kurar
        cloud.sql("""
                truncate subject, study_task, study_session, mock_exam, calendar_event, milestone cascade;
                create function boz() returns trigger language plpgsql as $$ begin new.color := '#000000'; return new; end $$;
                create trigger boz before insert on subject for each row execute function boz();
                """).update();
        assertThatThrownBy(() -> migration.copyTo(target)).isInstanceOf(BusinessRuleException.class).hasMessageContaining("aynı çıkmadı");
        assertThat(cloud.sql("select count(*) from subject").query(Integer.class).single()).isZero();
    }
}
