package com.kpssprep.subject;

import com.kpssprep.subject.SubjectDtos.SubjectRequest;
import com.kpssprep.subject.SubjectDtos.SubjectResponse;
import com.kpssprep.subject.SubjectDtos.TopicRequest;
import com.kpssprep.subject.SubjectDtos.TopicResponse;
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
@RequestMapping("/api/subjects")
public class SubjectController {

    private final SubjectService subjects;
    private final TopicService topics;

    public SubjectController(SubjectService subjects, TopicService topics) {
        this.subjects = subjects;
        this.topics = topics;
    }

    @GetMapping
    public List<SubjectResponse> list() {
        return subjects.list();
    }

    @GetMapping("/{id}")
    public SubjectResponse get(@PathVariable Long id) {
        return subjects.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectResponse create(@Valid @RequestBody SubjectRequest request) {
        return subjects.create(request);
    }

    @PutMapping("/{id}")
    public SubjectResponse update(@PathVariable Long id, @Valid @RequestBody SubjectRequest request) {
        return subjects.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        subjects.delete(id);
    }

    @GetMapping("/{id}/topics")
    public List<TopicResponse> listTopics(@PathVariable Long id) {
        subjects.get(id); // 404 kontrolü
        return topics.list(id, null);
    }

    @PostMapping("/{id}/topics")
    @ResponseStatus(HttpStatus.CREATED)
    public TopicResponse createTopic(@PathVariable Long id, @Valid @RequestBody TopicRequest request) {
        return topics.create(id, request);
    }
}
