package com.kpssprep.planner;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.StudyType;
import com.kpssprep.subject.SubjectLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudyTaskServiceTest {

    @Mock StudyTaskRepository repository;
    @Mock SubjectLookup lookup;

    StudyTaskService service;

    @BeforeEach
    void setUp() {
        service = new StudyTaskService(repository, lookup, new CurrentUserProvider());
    }

    private StudyTask task(TaskStatus status, LocalDate date) {
        StudyTask t = new StudyTask();
        t.setUserId(1L);
        t.setTaskDate(date);
        t.setPlannedMinutes(60);
        t.setStudyType(StudyType.PRACTICE);
        t.setStatus(status);
        return t;
    }

    @Test
    void carryOverKeepsOriginalAndCreatesNewPlannedTask() {
        StudyTask original = task(TaskStatus.PLANNED, LocalDate.of(2026, 12, 18));
        when(repository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.carryOver(7L, LocalDate.of(2026, 12, 19));

        assertThat(original.getStatus()).isEqualTo(TaskStatus.CARRIED_OVER);
        ArgumentCaptor<StudyTask> saved = ArgumentCaptor.forClass(StudyTask.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTaskDate()).isEqualTo(LocalDate.of(2026, 12, 19));
        assertThat(saved.getValue().getStatus()).isEqualTo(TaskStatus.PLANNED);
        assertThat(saved.getValue().getPlannedMinutes()).isEqualTo(60);
    }

    @Test
    void doneTaskCannotBeCarriedOver() {
        when(repository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(task(TaskStatus.DONE, LocalDate.of(2026, 12, 18))));
        assertThatThrownBy(() -> service.carryOver(7L, LocalDate.of(2026, 12, 19)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void carryOverMustMoveForward() {
        when(repository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(task(TaskStatus.PLANNED, LocalDate.of(2026, 12, 18))));
        assertThatThrownBy(() -> service.carryOver(7L, LocalDate.of(2026, 12, 18)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void plannedMinutesDerivedFromTimesWhenMissing() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.create(new TaskDtos.TaskRequest(null, null, LocalDate.of(2026, 12, 18),
                LocalTime.of(14, 0), LocalTime.of(15, 30), null, StudyType.LEARNING, null));

        ArgumentCaptor<StudyTask> saved = ArgumentCaptor.forClass(StudyTask.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getPlannedMinutes()).isEqualTo(90);
    }

    @Test
    void endTimeMustBeAfterStart() {
        assertThatThrownBy(() -> service.create(new TaskDtos.TaskRequest(null, null, LocalDate.of(2026, 12, 18),
                LocalTime.of(15, 0), LocalTime.of(14, 0), null, StudyType.LEARNING, null)))
                .isInstanceOf(BusinessRuleException.class);
    }
}
