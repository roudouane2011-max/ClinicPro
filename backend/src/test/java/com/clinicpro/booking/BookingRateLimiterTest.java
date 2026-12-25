package com.clinicpro.booking;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Item C1 — the public booking per-IP rate limiter, unit-tested directly
 * against the class with an injected clock (no sleeping, no Spring):
 * 10 submissions per rolling hour per IP pass, the 11th is refused, IPs
 * are independent, and the window really rolls.
 */
class BookingRateLimiterTest {

    @Test
    void tenPerHourPerIpThenRefusedAndWindowRolls() {
        AtomicLong now = new AtomicLong(1_000_000_000L);
        BookingRateLimiter limiter = new BookingRateLimiter(now::get);

        for (int i = 0; i < BookingRateLimiter.MAX_PER_WINDOW; i++) {
            assertTrue(limiter.tryAcquire("1.1.1.1"), "attempt " + (i + 1) + " must pass");
        }
        assertFalse(limiter.tryAcquire("1.1.1.1"), "the 11th attempt inside the hour is refused");
        assertEquals(BookingRateLimiter.MAX_PER_WINDOW, limiter.currentCount("1.1.1.1"));

        assertTrue(limiter.tryAcquire("2.2.2.2"), "another IP has its own window");

        now.addAndGet(BookingRateLimiter.WINDOW_MS + 1);
        assertTrue(limiter.tryAcquire("1.1.1.1"), "after the window rolls the IP may book again");
    }
}
