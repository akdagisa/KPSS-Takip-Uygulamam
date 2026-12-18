package com.kpssprep.curriculum;

import com.kpssprep.curriculum.CurriculumDtos.ApplyRequest;
import com.kpssprep.curriculum.CurriculumDtos.ApplyResult;
import com.kpssprep.curriculum.CurriculumDtos.Preview;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/curriculum-templates")
public class CurriculumController {

    private final CurriculumService service;

    public CurriculumController(CurriculumService service) {
        this.service = service;
    }

    /** Hiçbir şey değiştirmez: neyin ekleneceğini gösterir. */
    @GetMapping("/{id}/preview")
    public Preview preview(@PathVariable String id) {
        return service.preview(id);
    }

    @PostMapping("/{id}/apply")
    public ApplyResult apply(@PathVariable String id, @RequestBody ApplyRequest request) {
        return service.apply(id, request.createMissingSubjects());
    }
}
