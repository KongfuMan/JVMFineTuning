package com.webapps.oomdemo;

import java.lang.reflect.Proxy;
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
@RequestMapping("/api/oom/metaspace")
public class MetaspaceOomController {
    private static final Logger log = LoggerFactory.getLogger(MetaspaceOomController.class);
    private final List<Class<?>> retainedProxyClasses = new ArrayList<>();

    @GetMapping
    public void exhaustMetaspace() {
        while (true) {
            int classCount;
            synchronized (retainedProxyClasses) {
                ClassLoader loader = new ThrowawayClassLoader();
                Object proxy = Proxy.newProxyInstance(loader, new Class<?>[] {Marker.class}, (instance, method, arguments) -> null);
                retainedProxyClasses.add(proxy.getClass());
                classCount = retainedProxyClasses.size();
            }
            if (classCount % 1_000 == 0) {
                log.info("Retained {} generated proxy classes", classCount);
            }
        }
    }

    @DeleteMapping
    public Map<String, Integer> reset() {
        int released;
        synchronized (retainedProxyClasses) {
            released = retainedProxyClasses.size();
            retainedProxyClasses.clear();
        }
        return Map.of("releasedClasses", released);
    }

    public interface Marker {
    }

    private static final class ThrowawayClassLoader extends ClassLoader {
        private ThrowawayClassLoader() {
            super(MetaspaceOomController.class.getClassLoader());
        }
    }
}
