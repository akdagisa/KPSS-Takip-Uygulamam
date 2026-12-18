package com.kpssprep.calendar;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

    Optional<CalendarEvent> findByIdAndUserId(Long id, Long userId);

    /** [from, to] aralığıyla kesişen etkinlikler (çok günlü olanlar dahil). */
    @Query("""
            select e from CalendarEvent e
            where e.userId = :userId
              and e.startDate <= :to
              and coalesce(e.endDate, e.startDate) >= :from
            order by e.startDate, e.startTime nulls first, e.id
            """)
    List<CalendarEvent> findOverlapping(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
