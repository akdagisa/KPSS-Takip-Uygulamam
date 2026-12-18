package com.kpssprep.subject;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TopicReviewRepository extends JpaRepository<TopicReview, Long> {
    List<TopicReview> findByTopicIdOrderByReviewedOnDescIdDesc(Long topicId);
}
