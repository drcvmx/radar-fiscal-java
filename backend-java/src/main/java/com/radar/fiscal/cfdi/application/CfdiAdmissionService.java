package com.radar.fiscal.cfdi.application;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class CfdiAdmissionService {
    private final Semaphore global;
    private final int userConcurrency;
    private final int requestsPerWindow;
    private final Duration rateWindow;
    private final Duration requestBudget;
    private final HttpServletRequest request;
    private final Map<String, Semaphore> userSemaphores = new ConcurrentHashMap<>();
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public CfdiAdmissionService(
            @Value("${radar.cfdi.global-concurrency:4}") int globalConcurrency,
            @Value("${radar.cfdi.user-concurrency:1}") int userConcurrency,
            @Value("${radar.cfdi.requests-per-window:10}") int requestsPerWindow,
            @Value("${radar.cfdi.rate-window:PT1M}") Duration rateWindow,
            @Value("${radar.cfdi.request-budget:PT60S}") Duration requestBudget,
            HttpServletRequest request) {
        this.global = new Semaphore(Math.max(1, globalConcurrency));
        this.userConcurrency = Math.max(1, userConcurrency);
        this.requestsPerWindow = Math.max(1, requestsPerWindow);
        this.rateWindow = rateWindow.isNegative() ? Duration.ofMinutes(1) : rateWindow;
        this.requestBudget = requestBudget.isNegative() ? Duration.ofSeconds(60) : requestBudget;
        this.request = request;
    }

    public Permit acquire() {
        String identity = identity();
        WindowCounter counter = counters.computeIfAbsent(identity, ignored -> new WindowCounter(Instant.now()));
        synchronized (counter) {
            Instant now = Instant.now();
            if (Duration.between(counter.startedAt, now).compareTo(rateWindow) >= 0) {
                counter.startedAt = now;
                counter.count.set(0);
            }
            if (counter.count.incrementAndGet() > requestsPerWindow) {
                throw new CfdiAdmissionRejectedException("Se excedió el límite de solicitudes CFDI", 429);
            }
        }

        Semaphore user = userSemaphores.computeIfAbsent(identity,
            ignored -> new Semaphore(userConcurrency));
        if (!global.tryAcquire()) {
            throw new CfdiAdmissionRejectedException("El servicio SAT está saturado; intente nuevamente", 503);
        }
        if (!user.tryAcquire()) {
            global.release();
            throw new CfdiAdmissionRejectedException("Ya existe una auditoría CFDI en curso", 429);
        }
        long deadline = System.nanoTime() + requestBudget.toNanos();
        return new Permit(identity, global, user, deadline);
    }

    private String identity() {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",", 2)[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) return realIp.trim();
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "unknown" : remote;
    }

    public static final class Permit {
        private final String identity;
        private final Semaphore global;
        private final Semaphore user;
        private final long deadline;
        private boolean released;

        private Permit(String identity, Semaphore global, Semaphore user, long deadline) {
            this.identity = identity;
            this.global = global;
            this.user = user;
            this.deadline = deadline;
        }

        public boolean withinBudget() {
            return System.nanoTime() < deadline;
        }

        public synchronized void release() {
            if (!released) {
                released = true;
                user.release();
                global.release();
            }
        }

        public String identity() { return identity; }
    }

    private static final class WindowCounter {
        private Instant startedAt;
        private final AtomicInteger count = new AtomicInteger();
        private WindowCounter(Instant startedAt) { this.startedAt = startedAt; }
    }

    public static class CfdiAdmissionRejectedException extends RuntimeException {
        private final int status;

        public CfdiAdmissionRejectedException(String message, int status) {
            super(message);
            this.status = status;
        }

        public int getStatus() { return status; }
    }
}
