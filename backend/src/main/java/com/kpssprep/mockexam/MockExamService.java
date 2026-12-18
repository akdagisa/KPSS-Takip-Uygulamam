package com.kpssprep.mockexam;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.mockexam.ExamDtos.MockExamRequest;
import com.kpssprep.mockexam.ExamDtos.MockExamResponse;
import com.kpssprep.mockexam.ExamDtos.ResultRequest;
import com.kpssprep.mockexam.ExamDtos.ResultResponse;
import com.kpssprep.mockexam.ExamDtos.WeakTopicResponse;
import com.kpssprep.subject.Subject;
import com.kpssprep.subject.SubjectLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MockExamService {

    private final MockExamRepository repository;
    private final ExamTypeService examTypes;
    private final SubjectLookup lookup;
    private final CurrentUserProvider currentUser;

    public MockExamService(MockExamRepository repository, ExamTypeService examTypes,
                           SubjectLookup lookup, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.examTypes = examTypes;
        this.lookup = lookup;
        this.currentUser = currentUser;
    }

    /** En yeniden eskiye. */
    @Transactional(readOnly = true)
    public List<MockExamResponse> list() {
        return repository.findByUserIdOrderByExamDateDescIdDesc(currentUser.userId()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public MockExamResponse get(Long id) {
        return toResponse(require(id));
    }

    @Transactional
    public MockExamResponse create(MockExamRequest req) {
        MockExam exam = new MockExam();
        exam.setUserId(currentUser.userId());
        ExamType type = examTypes.require(req.examTypeId());
        exam.setExamType(type);
        exam.setWrongsPerCorrect(type.getWrongsPerCorrect()); // snapshot
        apply(exam, req);
        return toResponse(repository.save(exam));
    }

    @Transactional
    public MockExamResponse update(Long id, MockExamRequest req) {
        MockExam exam = require(id);
        if (!exam.getExamType().getId().equals(req.examTypeId())) {
            // Sınav türü değiştiyse yeni türün kuralı alınır; aksi halde kayıttaki snapshot korunur.
            ExamType type = examTypes.require(req.examTypeId());
            exam.setExamType(type);
            exam.setWrongsPerCorrect(type.getWrongsPerCorrect());
        }
        apply(exam, req);
        repository.flush();
        return toResponse(exam);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(require(id));
    }

    private MockExam require(Long id) {
        return repository.findByIdAndUserId(id, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Deneme", id));
    }

    private void apply(MockExam exam, MockExamRequest req) {
        Set<Long> seen = new HashSet<>();
        for (ResultRequest r : req.results()) {
            if (!seen.add(r.subjectId())) {
                throw new BusinessRuleException("Bir denemede aynı ders iki kez girilemez.");
            }
            lookup.requireSubject(r.subjectId());
        }
        Set<Long> weak = new LinkedHashSet<>(req.weakTopicIds() == null ? List.of() : req.weakTopicIds());
        weak.forEach(lookup::requireTopic);

        exam.setName(req.name().trim());
        exam.setExamDate(req.examDate());
        exam.setEvaluation(req.evaluation());
        exam.syncResults(req.results().stream()
                .map(r -> new MockExamResult(r.subjectId(), r.correctCount(), r.wrongCount(), r.blankCount()))
                .toList());
        exam.replaceWeakTopics(weak);
    }

    MockExamResponse toResponse(MockExam exam) {
        BigDecimal wpc = exam.getWrongsPerCorrect();
        Map<Long, Subject> subjects = lookup.subjectsById(
                exam.getResults().stream().map(MockExamResult::getSubjectId).distinct().toList());

        int tc = 0, tw = 0, tb = 0;
        List<ResultResponse> results = new ArrayList<>();
        for (MockExamResult r : exam.getResults()) {
            Subject s = subjects.get(r.getSubjectId());
            tc += r.getCorrectCount();
            tw += r.getWrongCount();
            tb += r.getBlankCount();
            results.add(new ResultResponse(r.getSubjectId(), s == null ? null : s.getName(), s == null ? null : s.getColor(),
                    r.getCorrectCount(), r.getWrongCount(), r.getBlankCount(),
                    NetCalculator.net(r.getCorrectCount(), r.getWrongCount(), wpc)));
        }
        // Toplam net, ders netlerinin toplamı (yuvarlama farklarını önlemek için ham sayılardan hesaplanır).
        BigDecimal totalNet = NetCalculator.net(tc, tw, wpc);

        // Not: Burada requireTopic + try/catch KULLANMIYORUZ. @Transactional bir bean'den fırlayan exception
        // dış transaction'ı rollback-only işaretler; yakalasak bile commit sırasında hata alırız.
        List<WeakTopicResponse> weak = lookup.topicsByIds(exam.getWeakTopicIds()).stream()
                .map(t -> new WeakTopicResponse(t.getId(), t.getName(), t.getSubject().getId(), t.getSubject().getName()))
                .toList();

        return new MockExamResponse(exam.getId(), exam.getName(), exam.getExamDate(),
                exam.getExamType().getId(), exam.getExamType().getName(), wpc, exam.getEvaluation(),
                results, tc, tw, tb, totalNet, weak);
    }
}
