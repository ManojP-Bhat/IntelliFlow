package com.intelliflow.assistant;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A very small "sliding window" limiter: at most "max" calls per "windowMillis" for each key
 * (the key is the user id for logged-in students, or the IP address for visitors).
 * It protects the optional AI service from being used up by one person.
 */
public class RateLimiter {

    private final int max;
    private final long windowMillis;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimiter(int max, long windowMillis) {
        this.max = Math.max(1, max);
        this.windowMillis = Math.max(1000, windowMillis);
    }

    public boolean allow(String key) {
        return allow(key, System.currentTimeMillis());
    }

    /** Same as allow(key) but with an explicit clock, which makes it easy to test. */
    public boolean allow(String key, long now) {
        if (hits.size() > 5000) purge(now);
        Deque<Long> queue = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && now - queue.peekFirst() > windowMillis) queue.pollFirst();
            if (queue.size() >= max) return false;
            queue.addLast(now);
            return true;
        }
    }

    private void purge(long now) {
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || now - e.getValue().peekLast() > windowMillis;
            }
        });
    }
}
