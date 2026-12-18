package com.kpssprep.subject;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    List<Subject> findByUserIdOrderBySortOrderAscNameAsc(Long userId);

    Optional<Subject> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndIdNot(Long userId, String name, Long id);

    /** [subjectId, toplam konu, tamamlanan konu] */
    @Query("""
            select t.subject.id, count(t),
                   sum(case when t.status = com.kpssprep.subject.TopicStatus.COMPLETED then 1 else 0 end)
            from Topic t
            where t.subject.userId = :userId
            group by t.subject.id
            """)
    List<Object[]> countTopicsBySubject(@Param("userId") Long userId);
}
