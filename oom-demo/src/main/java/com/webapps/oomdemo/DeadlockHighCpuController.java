package com.webapps.oomdemo;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/concurrency/deadlock-high-cpu")
public class DeadlockHighCpuController {
    private final Object firstLock = new Object();
    private final Object secondLock = new Object();
    private final AtomicBoolean started = new AtomicBoolean();
    private volatile long cpuSink;

    @GetMapping
    public Map<String, Object> startFailureLab() {
        if (!started.compareAndSet(false, true)) {
            return Map.of("status", "already running; restart the application to reset the deadlock");
        }

        CountDownLatch locksHeld = new CountDownLatch(2);
        new Thread(() -> deadlock(firstLock, secondLock, locksHeld), "deadlock-first-then-second").start();
        new Thread(() -> deadlock(secondLock, firstLock, locksHeld), "deadlock-second-then-first").start();
        new Thread(this::spin, "cpu-spinner-1").start();
        new Thread(this::spin, "cpu-spinner-2").start();

        return Map.of(
                "status", "started",
                "deadlockedThreads", 2,
                "cpuSpinnerThreads", 2,
                "deadlockThreads", "deadlock-first-then-second, deadlock-second-then-first",
                "cpuThreads", "cpu-spinner-1, cpu-spinner-2",
                "reset", "restart the application");

        ClassLoader
    }

    private void deadlock(Object heldLock, Object requestedLock, CountDownLatch locksHeld) {
        synchronized (heldLock) {
            locksHeld.countDown();
            try {
                locksHeld.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            synchronized (requestedLock) {
                // This line is never reached because both threads hold the opposite lock.
            }
        }
    }

    private void spin() {
        long value = 1;
        while (true) {
            value = value * 1_103_515_245L + 12_345L;
            cpuSink = value;
        }
    }
}
