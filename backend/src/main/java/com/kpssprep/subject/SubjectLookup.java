package com.kpssprep.subject;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Diğer modüllerin (plan, oturum, deneme) ders/konu doğrulaması ve isim çözümlemesi için kullandığı
 * dar arayüz. Diğer modüller subject modülünün iç detaylarını bilmez, sadece bunu kullanır.
 */
@Component
public class SubjectLookup {

    private final SubjectRepository subjects;
    private final TopicRepository topics;
    private final CurrentUserProvider currentUser;

    public SubjectLookup(SubjectRepository subjects, TopicRepository topics, CurrentUserProvider currentUser) {
        this.subjects = subjects;
        this.topics = topics;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Subject requireSubject(Long subjectId) {
        return subjects.findByIdAndUserId(subjectId, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Ders", subjectId));
    }

    @Transactional(readOnly = true)
    public Topic requireTopic(Long topicId) {
        return topics.findOwned(topicId, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Konu", topicId));
    }

    /**
     * Ders/konu referanslarını doğrular ve çözümlenmiş ders id'sini döndürür.
     * Sadece konu verilmişse ders konudan çıkarılır; ikisi verilmişse konu o derse ait olmalıdır.
     */
    @Transactional(readOnly = true)
    public Long resolveSubjectId(Long subjectId, Long topicId) {
        if (topicId != null) {
            Topic topic = requireTopic(topicId);
            Long topicSubjectId = topic.getSubject().getId();
            if (subjectId != null && !subjectId.equals(topicSubjectId)) {
                throw new BusinessRuleException("Seçilen konu seçilen derse ait değil.");
            }
            return topicSubjectId;
        }
        if (subjectId != null) {
            requireSubject(subjectId);
        }
        return subjectId;
    }

    @Transactional(readOnly = true)
    public Map<Long, Subject> subjectsById(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return subjects.findAllById(ids).stream().collect(Collectors.toMap(Subject::getId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public Map<Long, String> topicNames(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return topics.findAllById(ids).stream().collect(Collectors.toMap(Topic::getId, Topic::getName));
    }

    /** Sahiplik filtreli toplu konu getirme (konunun dersi de erişilebilir). */
    @Transactional(readOnly = true)
    public List<Topic> topicsByIds(Collection<Long> ids) {
        if (ids.isEmpty()) return List.of();
        long userId = currentUser.userId();
        return topics.findAllById(ids).stream()
                .filter(t -> t.getSubject().getUserId().equals(userId))
                .toList();
    }

    /** Bir konu üzerinde ilk kez çalışıldığında durumunu otomatik "In Progress" yapar. */
    @Transactional
    public void markTopicStartedIfNew(Long topicId) {
        if (topicId == null) return;
        topics.findById(topicId).ifPresent(t -> {
            if (t.getStatus() == TopicStatus.NOT_STARTED) {
                t.changeStatus(TopicStatus.IN_PROGRESS, java.time.Instant.now());
            }
        });
    }
}
