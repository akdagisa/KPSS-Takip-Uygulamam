package com.kpssprep.motivation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Set;

public final class QuoteDtos {

    private QuoteDtos() {
    }

    public record QuoteResponse(Long id, QuoteCategory category, String text, String source, boolean builtin, boolean active) {
        static QuoteResponse from(Quote q) {
            return new QuoteResponse(q.getId(), q.getCategory(), q.getText(), q.getSource(), q.isBuiltin(), q.isActive());
        }
    }

    /** quote null olabilir: hiç uygun söz yoksa (tüm türler kapalı gibi). */
    public record DailyQuoteResponse(LocalDate date, QuoteResponse quote) {}

    public record CreateQuoteRequest(
            @NotNull(message = "Tür seçilmeli") QuoteCategory category,
            @NotBlank(message = "Söz boş olamaz") @Size(max = 600, message = "Söz en fazla 600 karakter olabilir") String text,
            @NotBlank(message = "Kaynak boş olamaz (ör. sure ve ayet no ya da söyleyen kişi)")
            @Size(max = 200, message = "Kaynak en fazla 200 karakter olabilir") String source) {}

    public record ActiveRequest(@NotNull(message = "active alanı gerekli") Boolean active) {}

    public record CategoriesDto(@NotNull(message = "Tür listesi gerekli") Set<QuoteCategory> categories) {}
}
