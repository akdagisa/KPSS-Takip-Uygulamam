package com.kpssprep.planner;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.common.SqlValues;
import com.kpssprep.planner.TaskDtos.TaskRequest;
import com.kpssprep.planner.TaskDtos.TaskResponse;
import com.kpssprep.subject.Subject;
import com.kpssprep.subject.SubjectLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class StudyTaskService {

    private static final int MAX_RANGE_DAYS = 366;

    private final StudyTaskRepository repository;
    private final SubjectLookup lookup;
    private final CurrentUserProvider currentUser;

    public StudyTaskService(StudyTaskRepository repository, SubjectLookup lookup, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.lookup = lookup;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new BusinessRuleException("Bitiş tarihi başlangıçtan önce olamaz.");
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) throw new BusinessRuleException("En fazla 1 yıllık aralık sorgulanabilir.");
        return toResponses(repository.findByUserIdAndTaskDateBetweenOrderByTaskDateAscStartTimeAscIdAsc(
                currentUser.userId(), from, to));
    }

    @Transactional
    public TaskResponse create(TaskRequest req) {
        StudyTask t = new StudyTask();
        t.setUserId(currentUser.userId());
        apply(t, req);
        return toResponses(List.of(repository.save(t))).getFirst();
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest req) {
        StudyTask t = require(id);
        if (t.getStatus() == TaskStatus.CARRIED_OVER) {
            throw new BusinessRuleException("Taşınmış görev düzenlenemez; taşındığı gündeki görevi düzenleyin.");
        }
        apply(t, req);
        return toResponses(List.of(t)).getFirst();
    }

    @Transactional
    public TaskResponse changeStatus(Long id, TaskStatus status) {
        if (status == TaskStatus.CARRIED_OVER) {
            throw new BusinessRuleException("Görevi taşımak için carry-over işlemini kullanın.");
        }
        StudyTask t = require(id);
        if (t.getStatus() == TaskStatus.CARRIED_OVER) {
            throw new BusinessRuleException("Taşınmış görevin durumu değiştirilemez.");
        }
        t.setStatus(status);
        return toResponses(List.of(t)).getFirst();
    }

    /**
     * Tamamlanmamış görevi başka bir güne taşır. Eski görev silinmez, CARRIED_OVER olarak işaretlenir:
     * böylece "bu görevi kaç kez erteledim?" sorusu ileride cevaplanabilir.
     */
    @Transactional
    public TaskResponse carryOver(Long id, LocalDate targetDate) {
        StudyTask original = require(id);
        if (original.getStatus() == TaskStatus.DONE || original.getStatus() == TaskStatus.CARRIED_OVER) {
            throw new BusinessRuleException("Sadece planlanmış veya atlanmış görevler taşınabilir.");
        }
        if (!targetDate.isAfter(original.getTaskDate())) {
            throw new BusinessRuleException("Görev ileri bir tarihe taşınmalı.");
        }
        original.setStatus(TaskStatus.CARRIED_OVER);
        StudyTask copy = repository.save(original.copyFor(targetDate));
        return toResponses(List.of(copy)).getFirst();
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(require(id));
    }

    /** Diğer modüller (oturum) için: göreve erişim + sahiplik kontrolü. */
    @Transactional(readOnly = true)
    public StudyTask require(Long id) {
        return repository.findByIdAndUserId(id, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Görev", id));
    }

    @Transactional
    public void markDone(Long id) {
        StudyTask t = require(id);
        if (t.getStatus() == TaskStatus.PLANNED || t.getStatus() == TaskStatus.SKIPPED) {
            t.setStatus(TaskStatus.DONE);
        }
    }

    private void apply(StudyTask t, TaskRequest req) {
        Long subjectId = lookup.resolveSubjectId(req.subjectId(), req.topicId());
        Integer planned = req.plannedMinutes();
        if (req.startTime() != null && req.endTime() != null) {
            if (!req.endTime().isAfter(req.startTime())) {
                throw new BusinessRuleException("Bitiş saati başlangıç saatinden sonra olmalı.");
            }
            if (planned == null) {
                planned = (int) Duration.between(req.startTime(), req.endTime()).toMinutes();
            }
        }
        if (planned == null) {
            throw new BusinessRuleException("Planlanan süre ya da başlangıç/bitiş saati girilmeli.");
        }
        t.setSubjectId(subjectId);
        t.setTopicId(req.topicId());
        t.setTaskDate(req.taskDate());
        t.setStartTime(req.startTime());
        t.setEndTime(req.endTime());
        t.setPlannedMinutes(planned);
        t.setStudyType(req.studyType());
        t.setNotes(req.notes());
    }

    /** Toplu DTO üretimi: isimler ve gerçekleşen süreler tek seferde çekilir (N+1 sorgu yok). */
    List<TaskResponse> toResponses(List<StudyTask> tasks) {
        if (tasks.isEmpty()) return List.of();
        Map<Long, Subject> subjects = lookup.subjectsById(
                tasks.stream().map(StudyTask::getSubjectId).filter(Objects::nonNull).distinct().toList());
        Map<Long, String> topics = lookup.topicNames(
                tasks.stream().map(StudyTask::getTopicId).filter(Objects::nonNull).distinct().toList());
        Map<Long, Long> actual = new HashMap<>();
        for (Object[] row : repository.sumActualMinutesByTask(tasks.stream().map(StudyTask::getId).toList())) {
            actual.put(SqlValues.toLong(row[0]), SqlValues.toLong(row[1]));
        }
        return tasks.stream().map(t -> {
            Subject s = t.getSubjectId() == null ? null : subjects.get(t.getSubjectId());
            return new TaskResponse(
                    t.getId(), t.getTaskDate(), t.getStartTime(), t.getEndTime(),
                    t.getSubjectId(), s == null ? null : s.getName(), s == null ? null : s.getColor(),
                    t.getTopicId(), t.getTopicId() == null ? null : topics.get(t.getTopicId()),
                    t.getPlannedMinutes(), actual.getOrDefault(t.getId(), 0L),
                    t.getStudyType(), t.getStatus(), t.getCarriedFromTaskId(), t.getNotes());
        }).toList();
    }
}
