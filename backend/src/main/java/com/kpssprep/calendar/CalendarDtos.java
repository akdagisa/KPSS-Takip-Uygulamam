package com.kpssprep.calendar;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public final class CalendarDtos {

    private CalendarDtos() {
    }

    public record EventRequest(
            @NotBlank(message = "Başlık zorunlu") @Size(max = 200) String title,
            @NotNull(message = "Kategori zorunlu") EventCategory category,
            @NotNull(message = "Tarih zorunlu") LocalDate startDate,
            LocalDate endDate,
            LocalTime startTime,
            String description,
            boolean official,
            /** Sadece http(s) bağlantıları: "javascript:" gibi adresler link olarak gösterildiğinde XSS riski taşır. */
            @Size(max = 500) @Pattern(regexp = "^https?://\\S+$", message = "Kaynak bağlantısı http:// veya https:// ile başlamalı")
            String sourceUrl,
            LocalDate publishedOn,
            VerificationStatus verificationStatus,
            LocalDate verifiedOn
    ) {
    }

    public record EventResponse(
            Long id, String title, EventCategory category, LocalDate startDate, LocalDate endDate, LocalTime startTime,
            String description, boolean official, String sourceUrl, LocalDate publishedOn,
            VerificationStatus verificationStatus, LocalDate verifiedOn, long daysUntil
    ) {
    }

    public record MilestoneRequest(
            @NotBlank(message = "Başlık zorunlu") @Size(max = 200) String title,
            @NotNull(message = "Hedef tarih zorunlu") LocalDate targetDate,
            String description
    ) {
    }

    public record MilestoneResponse(Long id, String title, LocalDate targetDate, String description,
                                    LocalDate completedOn, long daysUntil) {
    }

    public record CompleteRequest(boolean completed) {
    }

    /** Dashboard ve "yaklaşan" listesi için etkinlik + kilometre taşı ortak görünümü. */
    public record UpcomingItem(
            String kind, Long id, String title, String category, LocalDate date, LocalDate endDate,
            long daysUntil, boolean ongoing, boolean official, VerificationStatus verificationStatus
    ) {
    }
}
