package com.kpssprep.mockexam;

import com.kpssprep.mockexam.ExamDtos.ExamTypeRequest;
import com.kpssprep.mockexam.ExamDtos.ExamTypeResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/exam-types")
public class ExamTypeController {

    private final ExamTypeService service;

    public ExamTypeController(ExamTypeService service) {
        this.service = service;
    }

    @GetMapping
    public List<ExamTypeResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExamTypeResponse create(@Valid @RequestBody ExamTypeRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public ExamTypeResponse update(@PathVariable Long id, @Valid @RequestBody ExamTypeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
