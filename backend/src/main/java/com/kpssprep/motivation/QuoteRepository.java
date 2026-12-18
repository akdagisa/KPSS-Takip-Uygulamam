package com.kpssprep.motivation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    List<Quote> findByUserIdOrderBySortOrderAscIdAsc(Long userId);

    Optional<Quote> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndText(Long userId, String text);

    @Query("select coalesce(max(q.sortOrder), 0) from Quote q where q.userId = :userId")
    int maxSortOrder(Long userId);
}
