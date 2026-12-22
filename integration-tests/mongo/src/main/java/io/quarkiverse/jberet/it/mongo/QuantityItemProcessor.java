package io.quarkiverse.jberet.it.mongo;

import jakarta.batch.api.chunk.ItemProcessor;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Named;

/**
 * Changes the quantity of each auction, to tell the documents replaced by the writer from the original ones.
 */
@Named
@Dependent
public class QuantityItemProcessor implements ItemProcessor {
    public static final int QUANTITY = 1000;

    @Override
    public Object processItem(Object item) {
        ((Auction) item).setQuantity(QUANTITY);
        return item;
    }
}
