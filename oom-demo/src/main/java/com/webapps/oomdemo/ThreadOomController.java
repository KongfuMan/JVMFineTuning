package com.webapps.oomdemo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/oom/threads")
public class ThreadOomController {
    private static final Logger log = LoggerFactory.getLogger(ThreadOomController.class);
    private final List<Thread> retainedThreads = new ArrayList<>();

    @GetMapping
    public void exhaustNativeThreads() {
        while (true) {
            int threadCount;
            synchronized (retainedThreads) {
                Thread thread = new Thread(LockSupport::park, "oom-demo-thread-" + (retainedThreads.size() + 1));
                thread.start();
                retainedThreads.add(thread);
                threadCount = retainedThreads.size();
            }
            if (threadCount % 100 == 0 || threadCount > 8100) {
                log.info("Retained {} parked platform threads", threadCount);
            }
        }
    }

    @DeleteMapping
    public Map<String, Integer> reset() {
        List<Thread> threads;
        synchronized (retainedThreads) {
            threads = new ArrayList<>(retainedThreads);
            retainedThreads.clear();
        }
        threads.forEach(Thread::interrupt);
        return Map.of("interruptedThreads", threads.size());
    }
}
