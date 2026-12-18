package com.kpssprep.planner;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudyTaskRepository extends JpaRepository<StudyTask, Long> {

    List<StudyTask> findByUserIdAndTaskDateBetweenOrderByTaskDateAscStartTimeAscIdAsc(
            Long userId, LocalDate from, LocalDate to);

    Optional<StudyTask> findByIdAndUserId(Long id, Long userId);

    /** [task_id, gerçekleşen dakika] — göreve bağlı tamamlanmış oturumlardan. */
    @Query(value = """
            select task_id, coalesce(sum(duration_minutes), 0)
            from study_session
            where status = 'COMPLETED' and task_id in (:ids)
            group by task_id
            """, nativeQuery = true)
    List<Object[]> sumActualMinutesByTask(@Param("ids") Collection<Long> ids);
}
