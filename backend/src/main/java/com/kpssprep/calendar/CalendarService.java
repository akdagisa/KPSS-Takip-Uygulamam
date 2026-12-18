package com.kpssprep.calendar;

import com.kpssprep.calendar.CalendarDtos.EventRequest;
import com.kpssprep.calendar.CalendarDtos.EventResponse;
import com.kpssprep.calendar.CalendarDtos.MilestoneRequest;
import com.kpssprep.calendar.CalendarDtos.MilestoneResponse;
import com.kpssprep.calendar.CalendarDtos.UpcomingItem;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.settings.SettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class CalendarService {

    private static final int MAX_RANGE_DAYS = 800;

    private final CalendarEventRepository events;
    private final MilestoneRepository milestones;
    private final SettingsService settings;
    private final CurrentUserProvider currentUser;

    public CalendarService(CalendarEventRepository events, MilestoneRepository milestones,
                           SettingsService settings, CurrentUserProvider currentUser) {
        this.events = events;
        this.milestones = milestones;
        this.settings = settings;
        this.currentUser = currentUser;
    }

    // ------------------------------------------------------------------ etkinlikler

    @Transactional(readOnly = true)
    public List<EventResponse> events(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new BusinessRuleException("Bitiş tarihi başlangıçtan önce olamaz.");
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) throw new BusinessRuleException("Aralık çok geniş.");
        LocalDate today = settings.today();
        return events.findOverlapping(currentUser.userId(), from, to).stream().map(e -> toResponse(e, today)).toList();
    }

    @Transactional
    public EventResponse createEvent(EventRequest req) {
        CalendarEvent e = new CalendarEvent();
        e.setUserId(currentUser.userId());
        apply(e, req);
        return toResponse(events.save(e), settings.today());
    }

    @Transactional
    public EventResponse updateEvent(Long id, EventRequest req) {
        CalendarEvent e = requireEvent(id);
        apply(e, req);
        return toResponse(e, settings.today());
    }

    @Transactional
    public void deleteEvent(Long id) {
        events.delete(requireEvent(id));
    }

    /**
     * Doğrulama kuralları:
     *  - Resmî olmayan (kişisel) etkinlikte kaynak/doğrulama alanları tutulmaz.
     *  - "Doğrulandı" için kaynak bağlantısı şart; doğrulama tarihi verilmezse bugün kabul edilir.
     */
    void apply(CalendarEvent e, EventRequest req) {
        if (req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw new BusinessRuleException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        boolean official = req.official() || req.category() == EventCategory.OFFICIAL_ANNOUNCEMENT;
        VerificationStatus status = req.verificationStatus() == null ? VerificationStatus.UNVERIFIED : req.verificationStatus();
        String url = blankToNull(req.sourceUrl());

        e.setTitle(req.title().trim());
        e.setCategory(req.category());
        e.setStartDate(req.startDate());
        e.setEndDate(req.endDate());
        e.setStartTime(req.startTime());
        e.setDescription(blankToNull(req.description()));
        e.setOfficial(official);

        if (!official) {
            e.setSourceUrl(url); // kişisel etkinlikte de faydalı bir bağlantı olabilir
            e.setPublishedOn(null);
            e.setVerificationStatus(VerificationStatus.UNVERIFIED);
            e.setVerifiedOn(null);
            return;
        }
        if (status == VerificationStatus.VERIFIED && url == null) {
            throw new BusinessRuleException("\"Doğrulandı\" olarak işaretlemek için resmî kaynak bağlantısı gerekli.");
        }
        e.setSourceUrl(url);
        e.setPublishedOn(req.publishedOn());
        e.setVerificationStatus(status);
        e.setVerifiedOn(status == VerificationStatus.VERIFIED
                ? (req.verifiedOn() != null ? req.verifiedOn() : settings.today())
                : null);
    }

    private CalendarEvent requireEvent(Long id) {
        return events.findByIdAndUserId(id, currentUser.userId()).orElseThrow(() -> NotFoundException.of("Etkinlik", id));
    }

    // ------------------------------------------------------------------ kilometre taşları

    @Transactional(readOnly = true)
    public List<MilestoneResponse> milestones() {
        LocalDate today = settings.today();
        return milestones.findByUserIdOrderByTargetDateAscIdAsc(currentUser.userId()).stream()
                .map(m -> toResponse(m, today)).toList();
    }

    @Transactional
    public MilestoneResponse createMilestone(MilestoneRequest req) {
        Milestone m = new Milestone();
        m.setUserId(currentUser.userId());
        m.setTitle(req.title().trim());
        m.setTargetDate(req.targetDate());
        m.setDescription(blankToNull(req.description()));
        return toResponse(milestones.save(m), settings.today());
    }

    @Transactional
    public MilestoneResponse updateMilestone(Long id, MilestoneRequest req) {
        Milestone m = requireMilestone(id);
        m.setTitle(req.title().trim());
        m.setTargetDate(req.targetDate());
        m.setDescription(blankToNull(req.description()));
        return toResponse(m, settings.today());
    }

    @Transactional
    public MilestoneResponse setCompleted(Long id, boolean completed) {
        Milestone m = requireMilestone(id);
        m.setCompletedOn(completed ? settings.today() : null);
        return toResponse(m, settings.today());
    }

    @Transactional
    public void deleteMilestone(Long id) {
        milestones.delete(requireMilestone(id));
    }

    private Milestone requireMilestone(Long id) {
        return milestones.findByIdAndUserId(id, currentUser.userId()).orElseThrow(() -> NotFoundException.of("Kilometre taşı", id));
    }

    // ------------------------------------------------------------------ yaklaşanlar

    /** Devam eden ve önümüzdeki `days` gün içindeki etkinlikler + tamamlanmamış kilometre taşları (gecikenler dahil). */
    @Transactional(readOnly = true)
    public List<UpcomingItem> upcoming(int days, int limit) {
        LocalDate today = settings.today();
        LocalDate horizon = today.plusDays(days);
        List<UpcomingItem> items = new ArrayList<>();
        for (CalendarEvent e : events.findOverlapping(currentUser.userId(), today, horizon)) {
            boolean ongoing = !e.getStartDate().isAfter(today);
            items.add(new UpcomingItem("EVENT", e.getId(), e.getTitle(), e.getCategory().name(), e.getStartDate(),
                    e.getEndDate(), Math.max(0, ChronoUnit.DAYS.between(today, e.getStartDate())), ongoing,
                    e.isOfficial(), e.getVerificationStatus()));
        }
        for (Milestone m : milestones.findByUserIdOrderByTargetDateAscIdAsc(currentUser.userId())) {
            if (m.getCompletedOn() != null || m.getTargetDate().isAfter(horizon)) continue;
            items.add(new UpcomingItem("MILESTONE", m.getId(), m.getTitle(), "MILESTONE", m.getTargetDate(), null,
                    ChronoUnit.DAYS.between(today, m.getTargetDate()), false, false, null));
        }
        items.sort(Comparator.comparingLong(UpcomingItem::daysUntil).thenComparing(UpcomingItem::title));
        return items.stream().limit(limit).toList();
    }

    // ------------------------------------------------------------------ yardımcılar

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static EventResponse toResponse(CalendarEvent e, LocalDate today) {
        return new EventResponse(e.getId(), e.getTitle(), e.getCategory(), e.getStartDate(), e.getEndDate(), e.getStartTime(),
                e.getDescription(), e.isOfficial(), e.getSourceUrl(), e.getPublishedOn(), e.getVerificationStatus(),
                e.getVerifiedOn(), ChronoUnit.DAYS.between(today, e.getStartDate()));
    }

    static MilestoneResponse toResponse(Milestone m, LocalDate today) {
        return new MilestoneResponse(m.getId(), m.getTitle(), m.getTargetDate(), m.getDescription(), m.getCompletedOn(),
                ChronoUnit.DAYS.between(today, m.getTargetDate()));
    }
}
