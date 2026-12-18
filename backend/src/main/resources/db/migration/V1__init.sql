-- =====================================================================
-- V1: MVP şeması
-- Kurallar:
--  * Tüm zaman damgaları timestamptz (UTC saklanır).
--  * Enum'lar varchar + CHECK (JPA EnumType.STRING ile birebir).
--  * Türetilmiş veriler (net, topic gerçekleşen süresi) saklanmaz.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;  -- exclusion constraint için (user_id = AND zaman aralığı &&)

-- ---------------------------------------------------------------------
-- Kullanıcı (MVP'de tek kullanıcı: id = 1)
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id           BIGSERIAL PRIMARY KEY,
    display_name VARCHAR(100) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_settings (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT       NOT NULL UNIQUE REFERENCES app_user (id) ON DELETE CASCADE,
    target_exam_year    INT          NOT NULL CHECK (target_exam_year BETWEEN 2024 AND 2100),
    weekly_goal_minutes INT          NOT NULL CHECK (weekly_goal_minutes BETWEEN 1 AND 10080),
    timezone            VARCHAR(64)  NOT NULL DEFAULT 'Europe/Istanbul',
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- Ders & Konu
-- ---------------------------------------------------------------------
CREATE TABLE subject (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name       VARCHAR(100) NOT NULL,
    color      VARCHAR(7)   NOT NULL DEFAULT '#6366f1' CHECK (color ~ '^#[0-9a-fA-F]{6}$'),
    sort_order INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_subject_user_name ON subject (user_id, lower(name));

CREATE TABLE topic (
    id                BIGSERIAL PRIMARY KEY,
    subject_id        BIGINT       NOT NULL REFERENCES subject (id) ON DELETE CASCADE,
    name              VARCHAR(200) NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'NOT_STARTED'
                      CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'NEEDS_REVISION')),
    priority          VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    estimated_minutes INT          CHECK (estimated_minutes IS NULL OR estimated_minutes > 0),
    learning_level    INT          CHECK (learning_level IS NULL OR learning_level BETWEEN 1 AND 5),
    last_reviewed_on  DATE,
    next_review_on    DATE,
    notes             TEXT,
    sort_order        INT          NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_topic_subject_name ON topic (subject_id, lower(name));
CREATE INDEX ix_topic_next_review ON topic (next_review_on);

-- ---------------------------------------------------------------------
-- Plan (görevler)
-- ---------------------------------------------------------------------
CREATE TABLE study_task (
    id                   BIGSERIAL PRIMARY KEY,
    user_id              BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    subject_id           BIGINT      REFERENCES subject (id) ON DELETE CASCADE,
    topic_id             BIGINT      REFERENCES topic (id) ON DELETE SET NULL,
    task_date            DATE        NOT NULL,
    start_time           TIME,
    end_time             TIME,
    planned_minutes      INT         NOT NULL CHECK (planned_minutes BETWEEN 1 AND 1440),
    study_type           VARCHAR(20) NOT NULL
                         CHECK (study_type IN ('LEARNING', 'PRACTICE', 'REVIEW', 'MOCK_EXAM', 'MISTAKE_ANALYSIS')),
    status               VARCHAR(20) NOT NULL DEFAULT 'PLANNED'
                         CHECK (status IN ('PLANNED', 'DONE', 'SKIPPED', 'CARRIED_OVER')),
    carried_from_task_id BIGINT      REFERENCES study_task (id) ON DELETE SET NULL,
    notes                TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_task_times CHECK (start_time IS NULL OR end_time IS NULL OR end_time > start_time)
);
CREATE INDEX ix_task_user_date ON study_task (user_id, task_date);

-- ---------------------------------------------------------------------
-- Çalışma oturumları (gerçekleşen çalışmanın TEK doğruluk kaynağı)
-- ---------------------------------------------------------------------
CREATE TABLE study_session (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    subject_id        BIGINT      REFERENCES subject (id) ON DELETE SET NULL,
    topic_id          BIGINT      REFERENCES topic (id) ON DELETE SET NULL,
    task_id           BIGINT      REFERENCES study_task (id) ON DELETE SET NULL,
    started_at        TIMESTAMPTZ NOT NULL,
    ended_at          TIMESTAMPTZ,
    break_minutes     INT         NOT NULL DEFAULT 0 CHECK (break_minutes >= 0),
    -- Süre her zaman başlangıç/bitişten türetilir; elle girilemez, çelişemez.
    duration_minutes  INT GENERATED ALWAYS AS (
                          (EXTRACT(EPOCH FROM (ended_at - started_at)) / 60)::int - break_minutes
                      ) STORED,
    study_type        VARCHAR(20) NOT NULL
                      CHECK (study_type IN ('LEARNING', 'PRACTICE', 'REVIEW', 'MOCK_EXAM', 'MISTAKE_ANALYSIS')),
    status            VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'COMPLETED')),
    source            VARCHAR(20) NOT NULL CHECK (source IN ('MANUAL', 'TIMER')),
    questions_solved  INT         CHECK (questions_solved IS NULL OR questions_solved >= 0),
    correct_count     INT         CHECK (correct_count IS NULL OR correct_count >= 0),
    wrong_count       INT         CHECK (wrong_count IS NULL OR wrong_count >= 0),
    blank_count       INT         CHECK (blank_count IS NULL OR blank_count >= 0),
    self_rating       INT         CHECK (self_rating IS NULL OR self_rating BETWEEN 1 AND 5),
    notes             TEXT,
    client_request_id UUID        NOT NULL UNIQUE,  -- idempotency: aynı istek iki kez gelirse tek kayıt
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT ck_session_state CHECK (
        (status = 'RUNNING' AND ended_at IS NULL)
        OR (status = 'COMPLETED' AND ended_at IS NOT NULL AND ended_at > started_at)
    ),
    CONSTRAINT ck_session_break CHECK (
        ended_at IS NULL OR break_minutes * 60 < EXTRACT(EPOCH FROM (ended_at - started_at))
    ),
    CONSTRAINT ck_session_answers CHECK (
        questions_solved IS NULL
        OR COALESCE(correct_count, 0) + COALESCE(wrong_count, 0) + COALESCE(blank_count, 0) <= questions_solved
    ),
    -- Aynı kullanıcının iki oturumu zaman olarak çakışamaz (çift sayımın DB seviyesindeki son savunması).
    CONSTRAINT ex_session_no_overlap EXCLUDE USING gist (
        user_id WITH =,
        tstzrange(started_at, COALESCE(ended_at, 'infinity'::timestamptz), '[)') WITH &&
    )
);
-- Aynı anda en fazla bir çalışan kronometre.
CREATE UNIQUE INDEX ux_session_one_running ON study_session (user_id) WHERE status = 'RUNNING';
CREATE INDEX ix_session_user_started ON study_session (user_id, started_at);
CREATE INDEX ix_session_topic ON study_session (topic_id);

-- ---------------------------------------------------------------------
-- Denemeler
-- ---------------------------------------------------------------------
CREATE TABLE exam_type (
    id                 BIGSERIAL PRIMARY KEY,
    user_id            BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name               VARCHAR(100)  NOT NULL,
    -- Kaç yanlış bir doğruyu götürür. NULL = yanlış cezası yok.
    wrongs_per_correct NUMERIC(5, 2) CHECK (wrongs_per_correct IS NULL OR wrongs_per_correct > 0),
    description        TEXT,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_exam_type_user_name ON exam_type (user_id, lower(name));

CREATE TABLE mock_exam (
    id                 BIGSERIAL PRIMARY KEY,
    user_id            BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    exam_type_id       BIGINT        NOT NULL REFERENCES exam_type (id) ON DELETE RESTRICT,
    name               VARCHAR(200)  NOT NULL,
    exam_date          DATE          NOT NULL,
    -- Kayıt anındaki kuralın kopyası: kural sonradan değişse de eski netler değişmez.
    wrongs_per_correct NUMERIC(5, 2) CHECK (wrongs_per_correct IS NULL OR wrongs_per_correct > 0),
    evaluation         TEXT,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_mock_exam_user_date ON mock_exam (user_id, exam_date);

CREATE TABLE mock_exam_result (
    id            BIGSERIAL PRIMARY KEY,
    mock_exam_id  BIGINT NOT NULL REFERENCES mock_exam (id) ON DELETE CASCADE,
    subject_id    BIGINT NOT NULL REFERENCES subject (id) ON DELETE RESTRICT,
    correct_count INT    NOT NULL CHECK (correct_count >= 0),
    wrong_count   INT    NOT NULL CHECK (wrong_count >= 0),
    blank_count   INT    NOT NULL CHECK (blank_count >= 0),
    CONSTRAINT ux_result_exam_subject UNIQUE (mock_exam_id, subject_id)
);

-- Denemede eksik çıkan konular (Phase 4 zayıf konu analizinin girdisi).
CREATE TABLE mock_exam_weak_topic (
    mock_exam_id BIGINT NOT NULL REFERENCES mock_exam (id) ON DELETE CASCADE,
    topic_id     BIGINT NOT NULL REFERENCES topic (id) ON DELETE CASCADE,
    PRIMARY KEY (mock_exam_id, topic_id)
);

-- ---------------------------------------------------------------------
-- Başlangıç verisi: tek kullanıcı + varsayılan ayarlar + varsayılan net kuralı.
-- (KPSS ders listesi bilinçli olarak eklenmedi: resmî yapı kullanıcı tarafından girilir.)
-- ---------------------------------------------------------------------
INSERT INTO app_user (id, display_name) VALUES (1, 'Varsayılan Kullanıcı');
SELECT setval('app_user_id_seq', 1);

INSERT INTO user_settings (user_id, target_exam_year, weekly_goal_minutes, timezone)
VALUES (1, 2028, 360, 'Europe/Istanbul');

INSERT INTO exam_type (user_id, name, wrongs_per_correct, description)
VALUES (1, 'Varsayılan (4 yanlış = 1 doğru)', 4,
        'Düzenlenebilir varsayılan kural. Resmî kuralı ÖSYM kılavuzundan doğrulayıp güncelleyin.');
