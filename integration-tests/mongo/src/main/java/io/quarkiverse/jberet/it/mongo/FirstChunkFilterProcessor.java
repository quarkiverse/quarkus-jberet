package io.quarkiverse.jberet.it.mongo;

import jakarta.batch.api.chunk.ItemProcessor;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Named;

/**
 * Filters all the items of the first chunk, so there is nothing to write.
 */
@Named
@Dependent
public class FirstChunkFilterProcessor implements ItemProcessor {
    private int count;

    @Override
    public Object processItem(Object item) {
        return ++count <= 3 ? null : item;
    }
}
