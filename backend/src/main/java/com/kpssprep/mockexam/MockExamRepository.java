package com.kpssprep.mockexam;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MockExamRepository extends JpaRepository<MockExam, Long> {

    @EntityGraph(attributePaths = {"examType"})
    List<MockExam> findByUserIdOrderByExamDateDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"examType"})
    Optional<MockExam> findByIdAndUserId(Long id, Long userId);
}
