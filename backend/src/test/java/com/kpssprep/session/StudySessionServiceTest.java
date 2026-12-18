package com.kpssprep.session;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.StudyType;
import com.kpssprep.planner.StudyTaskService;
import com.kpssprep.session.SessionDtos.CreateResult;
import com.kpssprep.session.SessionDtos.ManualSessionRequest;
import com.kpssprep.session.SessionDtos.StopTimerRequest;
import com.kpssprep.subject.SubjectLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudySessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-18T12:00:00Z");

    @Mock StudySessionRepository repository;
    @Mock SubjectLookup lookup;
    @Mock StudyTaskService tasks;

    StudySessionService service;

    @BeforeEach
    void setUp() {
        service = new StudySessionService(repository, lookup, tasks, new CurrentUserProvider(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private ManualSessionRequest manual(UUID id, Instant start, Instant end, Integer breakMin,
                                        Integer solved, Integer c, Integer w, Integer b) {
        return new ManualSessionRequest(id, null, null, null, start, end, StudyType.PRACTICE,
                breakMin, solved, c, w, b, null, null, false);
    }

    @Test
    void sameClientRequestIdReturnsExistingInsteadOfCreatingSecondRecord() {
        UUID id = UUID.randomUUID();
        StudySession existing = new StudySession();
        existing.setUserId(1L);
        existing.setClientRequestId(id);
        when(repository.findByClientRequestId(id)).thenReturn(Optional.of(existing));

        CreateResult result = service.createManual(
                manual(id, NOW.minusSeconds(3600), NOW, 0, null, null, null, null));

        assertThat(result.created()).isFalse();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void overlappingSessionIsRejected() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        when(repository.existsOverlapping(anyLong(), any(), any(), anyLong())).thenReturn(true);

        assertThatThrownBy(() -> service.createManual(
                manual(UUID.randomUUID(), NOW.minusSeconds(3600), NOW, 0, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("çakışıyor");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void endBeforeStartIsRejected() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createManual(
                manual(UUID.randomUUID(), NOW, NOW.minusSeconds(60), 0, null, null, null, null)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void futureSessionIsRejected() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createManual(
                manual(UUID.randomUUID(), NOW.plusSeconds(3600), NOW.plusSeconds(7200), 0, null, null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Gelecekteki");
    }

    @Test
    void breakLongerThanSessionIsRejected() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createManual(
                manual(UUID.randomUUID(), NOW.minusSeconds(1800), NOW, 30, null, null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Mola");
    }

    @Test
    void answersCannotExceedSolvedQuestions() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        when(repository.existsOverlapping(anyLong(), any(), any(), anyLong())).thenReturn(false);
        assertThatThrownBy(() -> service.createManual(
                manual(UUID.randomUUID(), NOW.minusSeconds(3600), NOW, 0, 10, 8, 5, 0)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void solvedDefaultsToSumOfAnswers() {
        StudySession s = new StudySession();
        StudySessionService.applyOutcome(s, new SessionDtos.Outcome(null, null, 20, 5, 3, 4, null));
        assertThat(s.getQuestionsSolved()).isEqualTo(28);
        assertThat(s.getBreakMinutes()).isZero();
    }

    @Test
    void cannotStartSecondTimer() {
        when(repository.findByClientRequestId(any())).thenReturn(Optional.empty());
        when(repository.findFirstByUserIdAndStatus(1L, SessionStatus.RUNNING)).thenReturn(Optional.of(new StudySession()));
        assertThatThrownBy(() -> service.startTimer(
                new SessionDtos.StartTimerRequest(UUID.randomUUID(), null, null, null, StudyType.LEARNING)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void timerShorterThanOneMinuteIsNotSaved() {
        StudySession running = new StudySession();
        running.setUserId(1L);
        running.setStatus(SessionStatus.RUNNING);
        running.setStartedAt(NOW.minusSeconds(30));
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(running));

        assertThatThrownBy(() -> service.stopTimer(5L,
                new StopTimerRequest(0, null, null, null, null, null, null, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 dakikadan");
    }

    @Test
    void stoppingCompletedSessionIsConflict() {
        StudySession done = new StudySession();
        done.setUserId(1L);
        done.setStatus(SessionStatus.COMPLETED);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(done));

        assertThatThrownBy(() -> service.stopTimer(5L,
                new StopTimerRequest(0, null, null, null, null, null, null, false)))
                .isInstanceOf(ConflictException.class);
    }
}
