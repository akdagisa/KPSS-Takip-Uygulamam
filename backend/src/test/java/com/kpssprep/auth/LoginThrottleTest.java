package com.kpssprep.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {

    private Instant now = Instant.parse("2026-12-22T12:00:00Z");
    private final LoginThrottle throttle = new LoginThrottle(new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    });

    private void useAllAttempts(String address) {
        for (int i = 0; i < LoginThrottle.MAX_ATTEMPTS; i++) assertThat(throttle.tryAcquire(address)).isTrue();
    }

    @Test
    void sixthAttemptWaitsFifteenMinutes() {
        useAllAttempts("1.1.1.1");
        assertThat(throttle.tryAcquire("1.1.1.1")).isFalse();
        now = now.plus(LoginThrottle.WAIT).minusSeconds(1);
        assertThat(throttle.tryAcquire("1.1.1.1")).isFalse(); // reddedilen deneme süreyi uzatmaz
        now = now.plusSeconds(1);
        assertThat(throttle.tryAcquire("1.1.1.1")).isTrue();
    }

    @Test
    void addressesAreCountedSeparately() {
        useAllAttempts("1.1.1.1");
        assertThat(throttle.tryAcquire("2.2.2.2")).isTrue();
    }

    @Test
    void successfulLoginResetsCounter() {
        throttle.tryAcquire("1.1.1.1");
        throttle.reset("1.1.1.1");
        useAllAttempts("1.1.1.1");
    }
}
