package com.kpssprep.mockexam;

import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.mockexam.ExamDtos.ExamTypeRequest;
import com.kpssprep.mockexam.ExamDtos.ExamTypeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ExamTypeService {

    private final ExamTypeRepository repository;
    private final CurrentUserProvider currentUser;

    public ExamTypeService(ExamTypeRepository repository, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<ExamTypeResponse> list() {
        return repository.findByUserIdOrderByNameAsc(currentUser.userId()).stream().map(ExamTypeService::toResponse).toList();
    }

    @Transactional
    public ExamTypeResponse create(ExamTypeRequest req) {
        String name = req.name().trim();
        if (repository.existsByUserIdAndNameIgnoreCase(currentUser.userId(), name)) {
            throw new ConflictException("Bu isimde bir sınav türü zaten var.");
        }
        ExamType t = new ExamType();
        t.setUserId(currentUser.userId());
        apply(t, req, name);
        return toResponse(repository.save(t));
    }

    /** Not: Kuralı değiştirmek eski denemelerin netini DEĞİŞTİRMEZ (denemelerde snapshot var). */
    @Transactional
    public ExamTypeResponse update(Long id, ExamTypeRequest req) {
        ExamType t = require(id);
        String name = req.name().trim();
        if (repository.existsByUserIdAndNameIgnoreCaseAndIdNot(currentUser.userId(), name, id)) {
            throw new ConflictException("Bu isimde bir sınav türü zaten var.");
        }
        apply(t, req, name);
        return toResponse(t);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(require(id));
        repository.flush();
    }

    @Transactional(readOnly = true)
    public ExamType require(Long id) {
        return repository.findByIdAndUserId(id, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Sınav türü", id));
    }

    private static void apply(ExamType t, ExamTypeRequest req, String name) {
        t.setName(name);
        t.setWrongsPerCorrect(req.wrongsPerCorrect());
        t.setDescription(req.description());
    }

    static ExamTypeResponse toResponse(ExamType t) {
        return new ExamTypeResponse(t.getId(), t.getName(), t.getWrongsPerCorrect(), t.getDescription());
    }
}
