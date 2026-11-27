# OOM Demo

This application intentionally exhausts the Java heap for profiler and root-cause-analysis practice. Do not deploy it outside an isolated local environment.

## Run

Run with the IntelliJ-equivalent small heap, heap dump, and GC log configuration:

```bash
mkdir -p heap log
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Xms30m -Xmx30m -XX:MetaspaceSize=64m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=heap/heapdump.hprof -Xlog:gc*:file=log/gc-oomHeap.log:time,uptime,level,tags"
```

Trigger a real `OutOfMemoryError: Java heap space`:

```bash
curl -v http://localhost:8090/api/oom
```

The request does not complete successfully. The controller retains 1 MiB byte arrays until the JVM cannot allocate another array. Spring logs the failure, and the JVM writes a heap dump when started with the recommended options.

## Postman Collection

Import `src/main/resources/jvm_fine_tuning.postman_collection.json` into Postman to run the local failure-lab requests without manually entering each URL. The collection targets `http://localhost:8090` and includes heap OOM, metaspace OOM, native-thread OOM, and deadlock/high-CPU requests.

Each request deliberately destabilizes the application. Run one failure scenario at a time and restart the application before moving to the next scenario.

## Metaspace OOM

Use the IntelliJ `OomMetaspaceApplication` configuration, or run with a larger Java heap and a deliberately constrained metaspace:

```bash
mkdir -p heap log
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Xms256m -Xmx256m -XX:MetaspaceSize=32m -XX:MaxMetaspaceSize=48m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=heap/metaspace-heapdump.hprof -Xlog:gc*,metaspace:file=log/gc-metaspace.log:time,uptime,level,tags"
```

Trigger the intentional metaspace leak:

```bash
curl -v http://localhost:8090/api/oom/metaspace
```

The endpoint generates a proxy class in a new class loader on every iteration and retains each `Class` object. The classes cannot unload while their class loaders remain reachable, eventually producing `OutOfMemoryError: Metaspace`.

The production fix for this failure pattern is to release plugin/application class loaders, avoid retaining generated classes in static or singleton collections, and reuse class loaders/proxy classes where possible. `MaxMetaspaceSize` is a diagnostic or containment limit, not the root-cause fix.

## Native Thread OOM

Use the IntelliJ `OomThreadsApplication` configuration, which reserves a 1 MiB stack per platform thread:

```bash
mkdir -p heap log
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Xms128m -Xmx128m -Xss1m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=heap/thread-heapdump.hprof -Xlog:gc*:file=log/gc-threads.log:time,uptime,level,tags"
```

Trigger the intentional native-thread exhaustion:

```bash
curl -v http://localhost:8090/api/oom/threads
```

The endpoint starts and retains parked platform threads until the JVM reports `OutOfMemoryError: unable to create native thread`. This test can consume the process thread limit and should only run locally. Restart the application after the test; use `DELETE /api/oom/threads` only if the application remains responsive.

The production fix is to bound concurrency, use executor pools rather than creating unbounded platform threads, and investigate thread leaks or blocked tasks. Raising OS thread limits or reducing `-Xss` may mask the symptom but does not fix the cause.

## Deadlock and High CPU Lab

Trigger a deliberate two-thread deadlock plus two independent CPU-spinning threads:

```bash
curl http://localhost:8090/api/concurrency/deadlock-high-cpu
```

The deadlocked threads are `BLOCKED` and do not consume CPU. The `cpu-spinner-*` threads create the separate high-CPU symptom in the same process. Restart the application to clear the deadlock.

Diagnose the deadlock:

```bash
jcmd <pid> Thread.print -l
```

The output ends with a Java-level deadlock report identifying `deadlock-first-then-second` and `deadlock-second-then-first`. Use VisualVM or JFR to identify the `cpu-spinner-*` threads as the CPU consumers.

## Observe

Before triggering the endpoint, locate the PID and collect JVM diagnostics:

```bash
jps -l
jcmd <pid> GC.heap_info
jcmd <pid> JFR.start name=oom-demo filename=oom-demo.jfr settings=profile
```

Inspect `heap/heapdump.hprof` in Eclipse MAT, VisualVM, or another heap-dump analyzer. The dominant retained objects should be `byte[]` instances retained by `HeapOomController.retainedBlocks`.

## Reset

If the process survives the error, release retained arrays before another run:

```bash
curl -X DELETE http://localhost:8090/api/oom
```

Restart the application if it becomes unhealthy after the intentional failure.
