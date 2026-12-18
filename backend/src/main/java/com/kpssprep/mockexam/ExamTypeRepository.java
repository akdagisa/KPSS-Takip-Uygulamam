package com.kpssprep.mockexam;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExamTypeRepository extends JpaRepository<ExamType, Long> {
    List<ExamType> findByUserIdOrderByNameAsc(Long userId);

    Optional<ExamType> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndIdNot(Long userId, String name, Long id);
}
