package com.kpssprep.subject;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TopicRepository extends JpaRepository<Topic, Long> {

    @Query("""
            select t from Topic t join fetch t.subject s
            where s.userId = :userId
            order by s.sortOrder, s.name, t.sortOrder, t.name
            """)
    List<Topic> findAllForUser(@Param("userId") Long userId);

    @Query("""
            select t from Topic t join fetch t.subject s
            where t.id = :id and s.userId = :userId
            """)
    Optional<Topic> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    boolean existsBySubjectIdAndNameIgnoreCase(Long subjectId, String name);

    boolean existsBySubjectIdAndNameIgnoreCaseAndIdNot(Long subjectId, String name, Long id);

    /** Tekrarı gelmiş ya da "Needs Revision" işaretli konular. */
    @Query("""
            select t from Topic t join fetch t.subject s
            where s.userId = :userId
              and (t.status = com.kpssprep.subject.TopicStatus.NEEDS_REVISION
                   or (t.nextReviewOn is not null and t.nextReviewOn <= :today))
            order by t.nextReviewOn nulls first, t.name
            """)
    List<Topic> findDueForReview(@Param("userId") Long userId, @Param("today") LocalDate today);

    /**
     * Konu bazında gerçekleşen süre ve son çalışma zamanı: [topic_id, dakika, son bitiş].
     * Native SQL kullanıyoruz çünkü subject modülü session modülünün sınıflarına bağımlı olmamalı
     * (aksi halde modüller arasında döngüsel bağımlılık oluşur).
     */
    @Query(value = """
            select topic_id, coalesce(sum(duration_minutes), 0), max(ended_at)
            from study_session
            where status = 'COMPLETED' and topic_id in (:ids)
            group by topic_id
            """, nativeQuery = true)
    List<Object[]> findStudyStats(@Param("ids") Collection<Long> ids);
}
