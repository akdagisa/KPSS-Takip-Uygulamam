package com.kpssprep.calendar;

import com.kpssprep.calendar.CalendarDtos.EventRequest;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.settings.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CalendarServiceTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    @Mock CalendarEventRepository events;
    @Mock MilestoneRepository milestones;
    @Mock SettingsService settings;

    CalendarService service;

    @BeforeEach
    void setUp() {
        service = new CalendarService(events, milestones, settings, new CurrentUserProvider());
        when(settings.today()).thenReturn(TODAY);
    }

    private EventRequest req(EventCategory cat, boolean official, String url, VerificationStatus status) {
        return new EventRequest("Etkinlik", cat, LocalDate.of(2027, 6, 1), null, null, null,
                official, url, null, status, null);
    }

    @Test
    void verifiedWithoutSourceIsRejected() {
        assertThatThrownBy(() -> service.apply(new CalendarEvent(),
                req(EventCategory.KPSS, true, null, VerificationStatus.VERIFIED)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("kaynak bağlantısı");
    }

    @Test
    void verifiedWithSourceGetsVerificationDateToday() {
        CalendarEvent e = new CalendarEvent();
        service.apply(e, req(EventCategory.KPSS, true, "https://www.osym.gov.tr/", VerificationStatus.VERIFIED));
        assertThat(e.getVerificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(e.getVerifiedOn()).isEqualTo(TODAY);
    }

    @Test
    void officialAnnouncementCategoryIsAlwaysOfficialAndDefaultsToUnverified() {
        CalendarEvent e = new CalendarEvent();
        service.apply(e, req(EventCategory.OFFICIAL_ANNOUNCEMENT, false, null, null));
        assertThat(e.isOfficial()).isTrue();
        assertThat(e.getVerificationStatus()).isEqualTo(VerificationStatus.UNVERIFIED);
    }

    @Test
    void personalEventCannotBeMarkedVerified() {
        CalendarEvent e = new CalendarEvent();
        service.apply(e, req(EventCategory.UNIVERSITY_EXAM, false, "https://ubs.example.edu", VerificationStatus.VERIFIED));
        assertThat(e.getVerificationStatus()).isEqualTo(VerificationStatus.UNVERIFIED);
        assertThat(e.getVerifiedOn()).isNull();
        assertThat(e.getSourceUrl()).isEqualTo("https://ubs.example.edu"); // bağlantı kişisel not olarak kalabilir
    }

    @Test
    void endBeforeStartIsRejected() {
        var r = new EventRequest("Staj", EventCategory.INTERNSHIP, LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 1),
                null, null, false, null, null, null, null);
        assertThatThrownBy(() -> service.apply(new CalendarEvent(), r)).isInstanceOf(BusinessRuleException.class);
    }
}
