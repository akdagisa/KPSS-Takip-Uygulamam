package com.kpssprep.dashboard;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardServiceTest {

    @Test
    void goalPercent() {
        assertThat(DashboardService.goalPercent(180, 360)).isEqualTo(50);
        assertThat(DashboardService.goalPercent(0, 360)).isZero();
        assertThat(DashboardService.goalPercent(540, 360)).isEqualTo(150); // hedef aşılabilir
        assertThat(DashboardService.goalPercent(100, 0)).isZero();
    }
}
