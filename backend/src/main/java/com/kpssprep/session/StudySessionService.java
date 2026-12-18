package com.kpssprep.session;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.planner.StudyTask;
import com.kpssprep.planner.StudyTaskService;
import com.kpssprep.session.SessionDtos.CreateResult;
import com.kpssprep.session.SessionDtos.ManualSessionRequest;
import com.kpssprep.session.SessionDtos.Outcome;
import com.kpssprep.session.SessionDtos.SessionResponse;
import com.kpssprep.session.SessionDtos.StartTimerRequest;
import com.kpssprep.session.SessionDtos.StopTimerRequest;
import com.kpssprep.session.SessionDtos.UpdateSessionRequest;
import com.kpssprep.subject.Subject;
import com.kpssprep.subject.SubjectLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Gerçekleşen çalışmanın tek kaynağı. Çift sayıma karşı üç katmanlı koruma:
 *  1. clientRequestId ile idempotency (çift tıklama / ağ tekrarı aynı kaydı döndürür),
 *  2. bu serviste zaman çakışması kontrolü (anlamlı hata mesajı için),
 *  3. veritabanında exclusion constraint + partial unique index (eşzamanlı isteklerde son savunma).
 */
@Service
public class StudySessionService {

    /** Saat farkı/ağ gecikmesi için gelecekteki bitiş zamanına tanınan tolerans. */
    private static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(2);
    private static final Duration MAX_SESSION = Duration.ofHours(16);
    private static final Duration MIN_SESSION = Duration.ofMinutes(1);
    /** Çalışan kronometre için "bitiş yok" anlamında kullanılan uzak tarih (Instant.MAX PostgreSQL aralığını aşar). */
    private static final Instant FAR_FUTURE = Instant.parse("9999-12-31T00:00:00Z");

    private final StudySessionRepository repository;
    private final SubjectLookup lookup;
    private final StudyTaskService tasks;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    public StudySessionService(StudySessionRepository repository, SubjectLookup lookup, StudyTaskService tasks,
                               CurrentUserProvider currentUser, Clock clock) {
        this.repository = repository;
        this.lookup = lookup;
        this.tasks = tasks;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> list(Instant from, Instant to) {
        if (!to.isAfter(from)) throw new BusinessRuleException("Bitiş başlangıçtan sonra olmalı.");
        return toResponses(repository.findByUserIdAndStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAtDesc(
                currentUser.userId(), from, to));
    }

    @Transactional
    public CreateResult createManual(ManualSessionRequest req) {
        Optional<StudySession> existing = repository.findByClientRequestId(req.clientRequestId());
        if (existing.isPresent()) {
            return new CreateResult(toResponse(ownedOrThrow(existing.get())), false);
        }
        long userId = currentUser.userId();
        validateInterval(req.startedAt(), req.endedAt(), req.breakMinutes());
        ensureNoOverlap(userId, req.startedAt(), req.endedAt(), -1L);

        StudySession s = new StudySession();
        s.setUserId(userId);
        s.setClientRequestId(req.clientRequestId());
        s.setSource(SessionSource.MANUAL);
        s.setStatus(SessionStatus.COMPLETED);
        s.setStartedAt(req.startedAt());
        s.setEndedAt(req.endedAt());
        s.setStudyType(req.studyType());
        applyReferences(s, req.subjectId(), req.topicId(), req.taskId());
        applyOutcome(s, req.outcome());

        StudySession saved = repository.saveAndFlush(s);
        afterCompletion(saved, req.markTaskDone());
        return new CreateResult(toResponse(saved), true);
    }

    @Transactional
    public CreateResult startTimer(StartTimerRequest req) {
        Optional<StudySession> existing = repository.findByClientRequestId(req.clientRequestId());
        if (existing.isPresent()) {
            return new CreateResult(toResponse(ownedOrThrow(existing.get())), false);
        }
        long userId = currentUser.userId();
        if (repository.findFirstByUserIdAndStatus(userId, SessionStatus.RUNNING).isPresent()) {
            throw new ConflictException("Zaten çalışan bir kronometre var. Önce onu bitirin.");
        }
        Instant now = clock.instant();
        ensureNoOverlap(userId, now, FAR_FUTURE, -1L);

        StudySession s = new StudySession();
        s.setUserId(userId);
        s.setClientRequestId(req.clientRequestId());
        s.setSource(SessionSource.TIMER);
        s.setStatus(SessionStatus.RUNNING);
        s.setStartedAt(now);
        s.setStudyType(req.studyType());
        applyReferences(s, req.subjectId(), req.topicId(), req.taskId());
        return new CreateResult(toResponse(repository.saveAndFlush(s)), true);
    }

    @Transactional(readOnly = true)
    public Optional<SessionResponse> activeTimer() {
        return repository.findFirstByUserIdAndStatus(currentUser.userId(), SessionStatus.RUNNING).map(this::toResponse);
    }

    @Transactional
    public SessionResponse stopTimer(Long id, StopTimerRequest req) {
        StudySession s = require(id);
        if (s.getStatus() != SessionStatus.RUNNING) {
            throw new ConflictException("Bu oturum zaten tamamlanmış.");
        }
        Instant end = clock.instant();
        if (Duration.between(s.getStartedAt(), end).compareTo(MIN_SESSION) < 0) {
            throw new BusinessRuleException("1 dakikadan kısa oturum kaydedilmez. İsterseniz oturumu silebilirsiniz.");
        }
        validateInterval(s.getStartedAt(), end, req.breakMinutes());
        s.setEndedAt(end);
        s.setStatus(SessionStatus.COMPLETED);
        applyOutcome(s, req.outcome());
        StudySession saved = repository.saveAndFlush(s);
        afterCompletion(saved, req.markTaskDone());
        return toResponse(saved);
    }

    @Transactional
    public SessionResponse update(Long id, UpdateSessionRequest req) {
        StudySession s = require(id);
        if (s.getStatus() == SessionStatus.RUNNING) {
            throw new BusinessRuleException("Çalışan bir oturum düzenlenemez; önce kronometreyi bitirin.");
        }
        validateInterval(req.startedAt(), req.endedAt(), req.breakMinutes());
        ensureNoOverlap(s.getUserId(), req.startedAt(), req.endedAt(), s.getId());
        s.setStartedAt(req.startedAt());
        s.setEndedAt(req.endedAt());
        s.setStudyType(req.studyType());
        applyReferences(s, req.subjectId(), req.topicId(), s.getTaskId());
        applyOutcome(s, req.outcome());
        return toResponse(repository.saveAndFlush(s));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(require(id));
    }

    // ------------------------------------------------------------------ yardımcılar

    private StudySession require(Long id) {
        return repository.findByIdAndUserId(id, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Çalışma oturumu", id));
    }

    private StudySession ownedOrThrow(StudySession s) {
        if (!Objects.equals(s.getUserId(), currentUser.userId())) {
            throw new ConflictException("Bu istek kimliği başka bir kayıt için kullanılmış.");
        }
        return s;
    }

    void validateInterval(Instant start, Instant end, Integer breakMinutes) {
        if (!end.isAfter(start)) {
            throw new BusinessRuleException("Bitiş zamanı başlangıçtan sonra olmalı.");
        }
        if (end.isAfter(clock.instant().plus(FUTURE_TOLERANCE))) {
            throw new BusinessRuleException("Gelecekteki bir zaman için çalışma kaydı girilemez.");
        }
        Duration length = Duration.between(start, end);
        if (length.compareTo(MAX_SESSION) > 0) {
            throw new BusinessRuleException("Tek bir oturum 16 saatten uzun olamaz. Lütfen bölerek girin.");
        }
        int breaks = breakMinutes == null ? 0 : breakMinutes;
        if (Duration.ofMinutes(breaks).compareTo(length) >= 0) {
            throw new BusinessRuleException("Mola süresi oturum süresinden kısa olmalı.");
        }
    }

    private void ensureNoOverlap(long userId, Instant start, Instant end, Long excludeId) {
        if (repository.existsOverlapping(userId, start, end, excludeId)) {
            throw new ConflictException("Bu zaman aralığı başka bir çalışma oturumuyla çakışıyor.");
        }
    }

    private void applyReferences(StudySession s, Long subjectId, Long topicId, Long taskId) {
        Long resolvedSubject = subjectId;
        Long resolvedTopic = topicId;
        if (taskId != null) {
            StudyTask task = tasks.require(taskId);
            // Görevden gelen ders/konu, açıkça verilmemişse varsayılan olur.
            if (resolvedSubject == null && resolvedTopic == null) {
                resolvedSubject = task.getSubjectId();
                resolvedTopic = task.getTopicId();
            }
        }
        s.setSubjectId(lookup.resolveSubjectId(resolvedSubject, resolvedTopic));
        s.setTopicId(resolvedTopic);
        s.setTaskId(taskId);
    }

    static void applyOutcome(StudySession s, Outcome o) {
        int answered = nz(o.correctCount()) + nz(o.wrongCount()) + nz(o.blankCount());
        Integer solved = o.questionsSolved();
        if (solved == null && answered > 0) {
            solved = answered; // çözülen soru girilmediyse D+Y+B toplamı kabul edilir
        }
        if (solved != null && answered > solved) {
            throw new BusinessRuleException("Doğru + yanlış + boş toplamı çözülen soru sayısını aşamaz.");
        }
        s.setBreakMinutes(nz(o.breakMinutes()));
        s.setQuestionsSolved(solved);
        s.setCorrectCount(o.correctCount());
        s.setWrongCount(o.wrongCount());
        s.setBlankCount(o.blankCount());
        s.setSelfRating(o.selfRating());
        s.setNotes(o.notes());
    }

    private void afterCompletion(StudySession s, boolean markTaskDone) {
        lookup.markTopicStartedIfNew(s.getTopicId());
        if (markTaskDone && s.getTaskId() != null) {
            tasks.markDone(s.getTaskId());
        }
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private SessionResponse toResponse(StudySession s) {
        return toResponses(List.of(s)).getFirst();
    }

    private List<SessionResponse> toResponses(List<StudySession> sessions) {
        if (sessions.isEmpty()) return List.of();
        Map<Long, Subject> subjects = lookup.subjectsById(
                sessions.stream().map(StudySession::getSubjectId).filter(Objects::nonNull).distinct().toList());
        Map<Long, String> topics = lookup.topicNames(
                sessions.stream().map(StudySession::getTopicId).filter(Objects::nonNull).distinct().toList());
        return sessions.stream().map(s -> {
            Subject subj = s.getSubjectId() == null ? null : subjects.get(s.getSubjectId());
            return new SessionResponse(
                    s.getId(), s.getSubjectId(), subj == null ? null : subj.getName(), subj == null ? null : subj.getColor(),
                    s.getTopicId(), s.getTopicId() == null ? null : topics.get(s.getTopicId()), s.getTaskId(),
                    s.getStartedAt(), s.getEndedAt(), s.getBreakMinutes(), s.getDurationMinutes(),
                    s.getStudyType(), s.getStatus(), s.getSource(),
                    s.getQuestionsSolved(), s.getCorrectCount(), s.getWrongCount(), s.getBlankCount(),
                    s.getSelfRating(), s.getNotes());
        }).toList();
    }
}
