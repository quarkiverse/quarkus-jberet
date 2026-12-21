package io.quarkiverse.jberet.it.mongo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.batch.api.BatchProperty;
import jakarta.batch.api.chunk.ItemProcessor;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Fails the fifth item of each execution, for the first {@code failures} executions of the Job. With chunks of three
 * items, each failed execution commits one chunk and fails in the second one.
 */
@Named
@Dependent
public class FailingItemProcessor implements ItemProcessor {
    private static final Map<String, AtomicInteger> FAILURES = new ConcurrentHashMap<>();

    @Inject
    JobContext jobContext;
    @Inject
    @BatchProperty
    Integer failures;

    private int count;

    @Override
    public Object processItem(Object item) {
        if (++count == 5) {
            AtomicInteger failed = FAILURES.computeIfAbsent(jobContext.getJobName(), job -> new AtomicInteger());
            if (failed.get() < failures) {
                failed.incrementAndGet();
                throw new IllegalStateException("Failing item " + count);
            }
        }
        return item;
    }
}
