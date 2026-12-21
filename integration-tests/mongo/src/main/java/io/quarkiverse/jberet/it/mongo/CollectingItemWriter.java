package io.quarkiverse.jberet.it.mongo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.batch.api.chunk.AbstractItemWriter;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Collects the ids of the auctions written by each Job, across all its executions.
 */
@Named
@Dependent
public class CollectingItemWriter extends AbstractItemWriter {
    private static final Map<String, List<Long>> ITEMS = new ConcurrentHashMap<>();

    @Inject
    JobContext jobContext;

    @Override
    public void writeItems(List<Object> items) {
        List<Long> ids = ITEMS.computeIfAbsent(jobContext.getJobName(), job -> new CopyOnWriteArrayList<>());
        for (Object item : items) {
            ids.add(((Auction) item).getId());
        }
    }

    public static List<Long> getItems(String job) {
        return ITEMS.getOrDefault(job, List.of());
    }
}
