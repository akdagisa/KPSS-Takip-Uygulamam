package com.kpssprep.ai;

import com.kpssprep.ai.CoachService.CoachReply;
import com.kpssprep.ai.CoachService.CoachRequest;
import com.kpssprep.ai.QuickLogDtos.QuickLogRequest;
import com.kpssprep.ai.QuickLogDtos.SessionDraft;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final OllamaClient ollama;
    private final QuickLogService quickLog;
    private final CoachService coach;

    public AiController(OllamaClient ollama, QuickLogService quickLog, CoachService coach) {
        this.ollama = ollama;
        this.quickLog = quickLog;
        this.coach = coach;
    }

    @GetMapping("/status")
    public OllamaClient.Status status() {
        return ollama.status();
    }

    /** Sadece TASLAK döndürür; kayıt kullanıcının onayıyla /api/sessions üzerinden yapılır. */
    @PostMapping("/quick-log")
    public SessionDraft quickLog(@Valid @RequestBody QuickLogRequest request) {
        return quickLog.parse(request.text());
    }

    @PostMapping("/coach")
    public CoachReply coach(@Valid @RequestBody CoachRequest request) {
        return coach.chat(request.messages());
    }
}
