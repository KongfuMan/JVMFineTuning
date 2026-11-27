package com.webapps.oomdemo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/oom")
public class HeapOomController {
    private static final Logger log = LoggerFactory.getLogger(HeapOomController.class);
    private static final int BLOCK_BYTES = 1024 * 1024;
    private final List<byte[]> retainedBlocks = new ArrayList<>();

    @GetMapping
    public void exhaustHeap() {
        while (true) {
            int blockCount;
            synchronized (retainedBlocks) {
                retainedBlocks.add(new byte[BLOCK_BYTES]);
                blockCount = retainedBlocks.size();
            }
            if (blockCount % 16 == 0) {
                log.info("Retained {} MiB", blockCount);
            }
        }
    }

    @DeleteMapping
    public Map<String, Integer> reset() {
        int released;
        synchronized (retainedBlocks) {
            released = retainedBlocks.size();
            retainedBlocks.clear();
        }
        return Map.of("releasedMiB", released);
    }
}
