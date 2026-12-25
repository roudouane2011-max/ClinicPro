package com.clinicpro.booking;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Per-IP rate limit for the public booking endpoint (Item C1): at most
 * {@link #MAX_PER_WINDOW} submissions per rolling hour from one IP.
 *
 * The state is deliberately IN-MEMORY: ClinicPro is a single-instance local
 * application (one JVM per clinic), so a shared store would buy nothing; a
 * restart simply resets the windows. The clock is injectable so the window
 * behaviour is unit-testable without sleeping.
 */
@Component
public class BookingRateLimiter {

    static final int MAX_PER_WINDOW = 10;
    static final long WINDOW_MS = 60L * 60 * 1000;
    /** Safety valve so a flood of distinct IPs cannot grow the map without bound. */
    private static final int MAX_TRACKED_IPS = 10_000;

    private final Map<String, Deque<Long>> hitsByIp = new HashMap<>();
    private final LongSupplier clock;

    public BookingRateLimiter() {
        this(System::currentTimeMillis);
    }

    BookingRateLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    /** Records one attempt for the IP and answers whether it is within the limit. */
    public synchronized boolean tryAcquire(String ip) {
        long now = clock.getAsLong();
        if (hitsByIp.size() > MAX_TRACKED_IPS) {
            hitsByIp.values().removeIf(d -> d.isEmpty() || d.peekLast() < now - WINDOW_MS);
        }
        Deque<Long> hits = hitsByIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        while (!hits.isEmpty() && hits.peekFirst() <= now - WINDOW_MS) {
            hits.pollFirst();
        }
        if (hits.size() >= MAX_PER_WINDOW) {
            return false;
        }
        hits.addLast(now);
        return true;
    }

    /** Attempts still inside the window for one IP (test/diagnostic visibility). */
    synchronized int currentCount(String ip) {
        Deque<Long> hits = hitsByIp.get(ip);
        return hits == null ? 0 : hits.size();
    }
}
