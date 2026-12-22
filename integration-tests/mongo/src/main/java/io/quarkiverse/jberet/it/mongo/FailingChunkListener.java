package io.quarkiverse.jberet.it.mongo;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.batch.api.chunk.listener.AbstractChunkListener;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Fails the start of the second chunk, in the first execution of the Job. The first chunk is already committed, so the
 * checkpoint of the reader is kept.
 */
@Named
@Dependent
public class FailingChunkListener extends AbstractChunkListener {
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    @Inject
    JobContext jobContext;

    private int chunks;

    @Override
    public void beforeChunk() {
        if (++chunks == 2 && FAILED.add(jobContext.getJobName())) {
            throw new IllegalStateException("Failing chunk " + chunks);
        }
    }
}
