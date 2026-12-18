package com.kpssprep.session;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudySessionRepository extends JpaRepository<StudySession, Long> {

    Optional<StudySession> findByClientRequestId(UUID clientRequestId);

    Optional<StudySession> findByIdAndUserId(Long id, Long userId);

    Optional<StudySession> findFirstByUserIdAndStatus(Long userId, SessionStatus status);

    /**
     * [start, end) aralığıyla çakışan başka bir oturum var mı?
     * Çalışan (bitişi olmayan) oturumlar sonsuza kadar sürüyor kabul edilir.
     * excludeId: güncellemede oturumun kendisiyle çakışmasını yok saymak için (-1 = hiçbiri).
     */
    @Query("""
            select count(s) > 0 from StudySession s
            where s.userId = :userId
              and s.id <> :excludeId
              and s.startedAt < :end
              and (s.endedAt is null or s.endedAt > :start)
            """)
    boolean existsOverlapping(@Param("userId") Long userId,
                              @Param("start") Instant start,
                              @Param("end") Instant end,
                              @Param("excludeId") Long excludeId);

    List<StudySession> findByUserIdAndStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAtDesc(
            Long userId, Instant from, Instant to);

    List<StudySession> findByUserIdAndStatusAndStartedAtGreaterThanEqualAndStartedAtLessThan(
            Long userId, SessionStatus status, Instant from, Instant to);

    @Query("select coalesce(sum(s.durationMinutes), 0) from StudySession s where s.userId = :userId and s.status = com.kpssprep.session.SessionStatus.COMPLETED")
    long totalCompletedMinutes(@Param("userId") Long userId);
}
