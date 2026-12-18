package com.kpssprep.subject;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.SqlValues;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.subject.SubjectDtos.ReviewRequest;
import com.kpssprep.subject.SubjectDtos.ReviewResponse;
import com.kpssprep.subject.SubjectDtos.TopicRequest;
import com.kpssprep.subject.SubjectDtos.TopicResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TopicService {

    private final TopicRepository repository;
    private final TopicReviewRepository reviews;
    private final SubjectLookup lookup;
    private final CurrentUserProvider currentUser;
    private final SettingsService settings;
    private final Clock clock;

    public TopicService(TopicRepository repository, TopicReviewRepository reviews, SubjectLookup lookup,
                        CurrentUserProvider currentUser, SettingsService settings, Clock clock) {
        this.clock = clock;
        this.repository = repository;
        this.reviews = reviews;
        this.lookup = lookup;
        this.currentUser = currentUser;
        this.settings = settings;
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

    /**
     * Bir tekrarı kaydeder ve sonraki tekrarı ReviewSchedule kuralına göre planlar.
     * Kayıt silinmez/güncellenmez: tekrar geçmişi denetlenebilir kalır.
     */
    @Transactional
    public TopicResponse review(Long id, ReviewRequest req) {
        Topic t = lookup.requireTopic(id);
        LocalDate today = settings.today();
        LocalDate on = req.reviewedOn() != null ? req.reviewedOn() : today;
        if (on.isAfter(today)) {
            throw new BusinessRuleException("Gelecek tarihli tekrar kaydedilemez.");
        }
        ReviewSchedule.Result r = ReviewSchedule.afterReview(t.getReviewStage(), req.quality(), on);
        reviews.save(new TopicReview(t, on, req.quality(), r.stageAfter(), r.nextReviewOn(), req.notes()));
        t.setReviewStage(r.stageAfter());
        t.setLastReviewedOn(on);
        t.setNextReviewOn(r.nextReviewOn());
        if (r.needsRevision()) {
            t.changeStatus(TopicStatus.NEEDS_REVISION, clock.instant());
        } else if (t.getStatus() == TopicStatus.NEEDS_REVISION) {
            t.changeStatus(TopicStatus.COMPLETED, clock.instant());
        }
        return toResponses(List.of(t)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> reviewHistory(Long id) {
        lookup.requireTopic(id);
        return reviews.findByTopicIdOrderByReviewedOnDescIdDesc(id).stream()
                .map(r -> new ReviewResponse(r.getId(), r.getReviewedOn(), r.getQuality(), r.getStageAfter(),
                        r.getNextReviewOn(), r.getNotes()))
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(lookup.requireTopic(id));
        repository.flush();
    }

    private void apply(Topic t, TopicRequest req, String trimmedName) {
        if (req.lastReviewedOn() != null && req.nextReviewOn() != null
                && req.nextReviewOn().isBefore(req.lastReviewedOn())) {
            throw new BusinessRuleException("Sonraki tekrar tarihi son tekrar tarihinden önce olamaz.");
        }
        boolean newlyCompleted = req.status() == TopicStatus.COMPLETED && t.getStatus() != TopicStatus.COMPLETED;
        t.setName(trimmedName);
        if (req.status() != null) t.changeStatus(req.status(), clock.instant());
        if (req.priority() != null) t.setPriority(req.priority());
        t.setEstimatedMinutes(req.estimatedMinutes());
        t.setLearningLevel(req.learningLevel());
        t.setLastReviewedOn(req.lastReviewedOn());
        t.setNextReviewOn(req.nextReviewOn());
        if (newlyCompleted && req.nextReviewOn() == null) {
            // Konu yeni tamamlandı ve kullanıcı tarih vermedi: tekrar döngüsünü başlat.
            t.setReviewStage(0);
            t.setNextReviewOn(ReviewSchedule.firstReview(settings.today()));
        }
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
                    t.getLearningLevel(), last, t.getLastReviewedOn(), t.getNextReviewOn(), t.getReviewStage(), t.getNotes());
        }).toList();
    }
}
