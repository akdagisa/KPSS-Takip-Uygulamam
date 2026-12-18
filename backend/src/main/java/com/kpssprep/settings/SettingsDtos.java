package com.kpssprep.settings;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class SettingsDtos {

    private SettingsDtos() {
    }

    public record SettingsResponse(int targetExamYear, int weeklyGoalMinutes, String timezone) {
    }

    public record UpdateSettingsRequest(
            @NotNull @Min(value = 2024, message = "Hedef yıl 2024'ten küçük olamaz")
            @Max(value = 2100, message = "Hedef yıl geçersiz")
            Integer targetExamYear,

            @NotNull @Min(value = 1, message = "Haftalık hedef en az 1 dakika olmalı")
            @Max(value = 10080, message = "Haftalık hedef bir haftadaki dakikadan fazla olamaz")
            Integer weeklyGoalMinutes,

            @NotBlank String timezone
    ) {
    }
}
