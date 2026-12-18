package com.kpssprep.session;

import com.kpssprep.session.SessionDtos.CreateResult;
import com.kpssprep.session.SessionDtos.ManualSessionRequest;
import com.kpssprep.session.SessionDtos.SessionResponse;
import com.kpssprep.session.SessionDtos.StartTimerRequest;
import com.kpssprep.session.SessionDtos.StopTimerRequest;
import com.kpssprep.session.SessionDtos.UpdateSessionRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/sessions")
public class StudySessionController {

    private final StudySessionService service;

    public StudySessionController(StudySessionService service) {
        this.service = service;
    }

    @GetMapping
    public List<SessionResponse> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.list(from, to);
    }

    /** 201 = yeni kayıt, 200 = aynı istek daha önce işlenmiş (idempotent tekrar). */
    @PostMapping
    public ResponseEntity<SessionResponse> create(@Valid @RequestBody ManualSessionRequest request) {
        return respond(service.createManual(request));
    }

    @PostMapping("/timer/start")
    public ResponseEntity<SessionResponse> start(@Valid @RequestBody StartTimerRequest request) {
        return respond(service.startTimer(request));
    }

    @GetMapping("/timer/active")
    public ResponseEntity<SessionResponse> active() {
        return service.activeTimer().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{id}/stop")
    public SessionResponse stop(@PathVariable Long id, @Valid @RequestBody StopTimerRequest request) {
        return service.stopTimer(id, request);
    }

    @PutMapping("/{id}")
    public SessionResponse update(@PathVariable Long id, @Valid @RequestBody UpdateSessionRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    private static ResponseEntity<SessionResponse> respond(CreateResult result) {
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.session());
    }
}
