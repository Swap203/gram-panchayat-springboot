package com.grampanchayat.portal.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/** Blocks an IP for 15 minutes after 8 failed logins. */
@Service
public class LoginAttemptService {
    private static final int MAX = 8;
    private static final long WINDOW_SEC = 900;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void failed(String ip) {
        failures.computeIfAbsent(ip, k -> new ConcurrentLinkedDeque<>()).add(Instant.now());
    }
    public void succeeded(String ip) { failures.remove(ip); }

    public boolean blocked(String ip) {
        Deque<Instant> d = failures.get(ip);
        if (d == null) return false;
        Instant cut = Instant.now().minusSeconds(WINDOW_SEC);
        while (!d.isEmpty() && d.peekFirst().isBefore(cut)) d.pollFirst();
        return d.size() >= MAX;
    }
}
