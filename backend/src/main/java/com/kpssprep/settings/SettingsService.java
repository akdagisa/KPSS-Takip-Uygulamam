package com.kpssprep.settings;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.settings.SettingsDtos.SettingsResponse;
import com.kpssprep.settings.SettingsDtos.UpdateSettingsRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class SettingsService {

    private final UserSettingsRepository repository;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    public SettingsService(UserSettingsRepository repository, CurrentUserProvider currentUser, Clock clock) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SettingsResponse get() {
        return toResponse(load());
    }

    @Transactional
    public SettingsResponse update(UpdateSettingsRequest req) {
        try {
            ZoneId.of(req.timezone());
        } catch (DateTimeException e) {
            throw new BusinessRuleException("Geçersiz saat dilimi: " + req.timezone());
        }
        UserSettings s = load();
        s.setTargetExamYear(req.targetExamYear());
        s.setWeeklyGoalMinutes(req.weeklyGoalMinutes());
        s.setTimezone(req.timezone());
        return toResponse(s);
    }

    /** Gün/hafta hesaplarında kullanılan saat dilimi. */
    @Transactional(readOnly = true)
    public ZoneId zone() {
        return ZoneId.of(load().getTimezone());
    }

    /** Kullanıcının saat dilimine göre bugün. */
    @Transactional(readOnly = true)
    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone()));
    }

    @Transactional(readOnly = true)
    public UserSettings load() {
        return repository.findByUserId(currentUser.userId())
                .orElseThrow(() -> new IllegalStateException("Kullanıcı ayarları bulunamadı; V1 migration çalıştı mı?"));
    }

    private static SettingsResponse toResponse(UserSettings s) {
        return new SettingsResponse(s.getTargetExamYear(), s.getWeeklyGoalMinutes(), s.getTimezone());
    }
}
