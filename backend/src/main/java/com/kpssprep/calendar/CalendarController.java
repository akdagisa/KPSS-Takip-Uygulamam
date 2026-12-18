package com.kpssprep.calendar;

import com.kpssprep.calendar.CalendarDtos.CompleteRequest;
import com.kpssprep.calendar.CalendarDtos.EventRequest;
import com.kpssprep.calendar.CalendarDtos.EventResponse;
import com.kpssprep.calendar.CalendarDtos.MilestoneRequest;
import com.kpssprep.calendar.CalendarDtos.MilestoneResponse;
import com.kpssprep.calendar.CalendarDtos.UpcomingItem;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CalendarController {

    private final CalendarService service;

    public CalendarController(CalendarService service) {
        this.service = service;
    }

    @GetMapping("/calendar/events")
    public List<EventResponse> events(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.events(from, to);
    }

    @PostMapping("/calendar/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse createEvent(@Valid @RequestBody EventRequest request) {
        return service.createEvent(request);
    }

    @PutMapping("/calendar/events/{id}")
    public EventResponse updateEvent(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
        return service.updateEvent(id, request);
    }

    @DeleteMapping("/calendar/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable Long id) {
        service.deleteEvent(id);
    }

    @GetMapping("/calendar/upcoming")
    public List<UpcomingItem> upcoming(@RequestParam(defaultValue = "90") int days, @RequestParam(defaultValue = "10") int limit) {
        return service.upcoming(Math.max(1, Math.min(days, 730)), Math.max(1, Math.min(limit, 50)));
    }

    @GetMapping("/milestones")
    public List<MilestoneResponse> milestones() {
        return service.milestones();
    }

    @PostMapping("/milestones")
    @ResponseStatus(HttpStatus.CREATED)
    public MilestoneResponse createMilestone(@Valid @RequestBody MilestoneRequest request) {
        return service.createMilestone(request);
    }

    @PutMapping("/milestones/{id}")
    public MilestoneResponse updateMilestone(@PathVariable Long id, @Valid @RequestBody MilestoneRequest request) {
        return service.updateMilestone(id, request);
    }

    @PatchMapping("/milestones/{id}/complete")
    public MilestoneResponse complete(@PathVariable Long id, @RequestBody CompleteRequest request) {
        return service.setCompleted(id, request.completed());
    }

    @DeleteMapping("/milestones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMilestone(@PathVariable Long id) {
        service.deleteMilestone(id);
    }
}
