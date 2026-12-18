package com.kpssprep.subject;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.SqlValues;
import com.kpssprep.subject.SubjectDtos.TopicRequest;
import com.kpssprep.subject.SubjectDtos.TopicResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TopicService {

    private final TopicRepository repository;
    private final SubjectLookup lookup;
    private final CurrentUserProvider currentUser;

    public TopicService(TopicRepository repository, SubjectLookup lookup, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.lookup = lookup;
        this.currentUser = currentUser;
    }

    /** Filtreler opsiyonel. Veri küçük olduğundan filtreleme bellekte yapılıyor (sade ve okunur). */
    @Transactional(readOnly = true)
    public List<TopicResponse> list(Long subjectId, TopicStatus status) {
        List<Topic> topics = repository.findAllForUser(currentUser.userId()).stream()
                .filter(t -> subjectId == null || t.getSubject().getId().equals(subjectId))
                .filter(t -> status == null || t.getStatus() == status)
                .toList();
        return toResponses(topics);
    }

    @Transactional(readOnly = true)
    public List<TopicResponse> dueForReview(LocalDate today) {
        return toResponses(repository.findDueForReview(currentUser.userId(), today));
    }

    @Transactional(readOnly = true)
    public TopicResponse get(Long id) {
        return toResponses(List.of(lookup.requireTopic(id))).getFirst();
    }

    @Transactional
    public TopicResponse create(Long subjectId, TopicRequest req) {
        Subject subject = lookup.requireSubject(subjectId);
        String name = req.name().trim();
        if (repository.existsBySubjectIdAndNameIgnoreCase(subjectId, name)) {
            throw new ConflictException("Bu derste aynı isimde bir konu zaten var.");
        }
        Topic t = new Topic();
        t.setSubject(subject);
        apply(t, req, name);
        return toResponses(List.of(repository.save(t))).getFirst();
    }

    @Transactional
    public TopicResponse update(Long id, TopicRequest req) {
        Topic t = lookup.requireTopic(id);
        String name = req.name().trim();
        if (repository.existsBySubjectIdAndNameIgnoreCaseAndIdNot(t.getSubject().getId(), name, id)) {
            throw new ConflictException("Bu derste aynı isimde bir konu zaten var.");
        }
        apply(t, req, name);
        return toResponses(List.of(t)).getFirst();
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(lookup.requireTopic(id));
        repository.flush();
    }

    private static void apply(Topic t, TopicRequest req, String trimmedName) {
        if (req.lastReviewedOn() != null && req.nextReviewOn() != null
                && req.nextReviewOn().isBefore(req.lastReviewedOn())) {
            throw new BusinessRuleException("Sonraki tekrar tarihi son tekrar tarihinden önce olamaz.");
        }
        t.setName(trimmedName);
        if (req.status() != null) t.setStatus(req.status());
        if (req.priority() != null) t.setPriority(req.priority());
        t.setEstimatedMinutes(req.estimatedMinutes());
        t.setLearningLevel(req.learningLevel());
        t.setLastReviewedOn(req.lastReviewedOn());
        t.setNextReviewOn(req.nextReviewOn());
        t.setNotes(req.notes());
        if (req.sortOrder() != null) t.setSortOrder(req.sortOrder());
    }

    /** Konu listesine oturumlardan hesaplanan süre ve son çalışma zamanını tek sorguda ekler (N+1 yok). */
    private List<TopicResponse> toResponses(List<Topic> topics) {
        if (topics.isEmpty()) return List.of();
        Map<Long, Object[]> stats = new HashMap<>();
        for (Object[] row : repository.findStudyStats(topics.stream().map(Topic::getId).toList())) {
            stats.put(SqlValues.toLong(row[0]), row);
        }
        return topics.stream().map(t -> {
            Object[] s = stats.get(t.getId());
            long minutes = s == null ? 0 : SqlValues.toLong(s[1]);
            Instant last = s == null ? null : SqlValues.toInstant(s[2]);
            return new TopicResponse(
                    t.getId(), t.getSubject().getId(), t.getSubject().getName(), t.getName(),
                    t.getStatus(), t.getPriority(), t.getEstimatedMinutes(), minutes,
                    t.getLearningLevel(), last, t.getLastReviewedOn(), t.getNextReviewOn(), t.getNotes());
        }).toList();
    }
}
