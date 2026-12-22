package io.quarkiverse.jberet.components.runtime.item.mongo;

import java.util.List;

import jakarta.batch.api.BatchProperty;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

import com.arjuna.ats.jta.utils.JTAHelper;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;

import io.quarkiverse.jberet.runtime.api.ItemWriter;
import io.quarkus.arc.Arc;

/**
 * Writes data to a MongoDB collection.
 * <p>
 * The writer operates within the transaction boundaries defined by the chunk step. The items are written in a MongoDB
 * transaction, which is committed just before the transaction of the chunk. If the chunk fails, or the MongoDB
 * transaction cannot be committed, both transactions are rolled back. The commit is not atomic: if the transaction of the
 * chunk fails to commit after the MongoDB transaction, the items remain written and may be written again on restart.
 * <p>
 * The writer requires a JTA transaction. A step that uses local transactions (<code>jberet.local-tx</code>) is not
 * supported and fails when the items are written.
 * <p>
 * The {@link MongoItemWriter} can be referenced in the Job XMl definition by the name
 * <code>mongoItemWriter</code>. It supports the following properties:
 * <ul>
 * <li>{@code mongoClient} (optional), a {@code String} reference to the CDI name of the {@link MongoClient}.
 * If not specified, the default (unnamed) MongoClient is used.</li>
 * <li>{@code database} (required), a {@code String} with the MongoDB database to use.</li>
 * <li>{@code collection} (required), a {@code String} with the MongoDB collection to use.</li>
 * <li>{@code itemType} (required), a {@code String} with the FQN of the type of the document to use.</li>
 * </ul>
 * <p>
 * It is also possible to use the {@link MongoItemWriter} programmatically via
 * {@link #MongoItemWriter(com.mongodb.client.MongoClient, String, String, Class)}.
 *
 * @param <T> the type to write
 */
@Named("mongoItemWriter")
public class MongoItemWriter<T> extends MongoItemBase<T> implements ItemWriter<T> {
    private final TransactionSynchronizationRegistry registry;

    @Inject
    MongoItemWriter(
            @BatchProperty(name = "mongoClient") String mongoClient,
            @BatchProperty(name = "database") String database,
            @BatchProperty(name = "collection") String collection,
            @BatchProperty(name = "itemType") Class<T> itemType,
            TransactionSynchronizationRegistry registry) {
        super(mongoClient, database, collection, itemType);
        this.registry = registry;
    }

    /**
     * Constructs a new {@link MongoItemWriter}.
     *
     * @param mongoClient a {@link MongoClient} to write the data
     * @param database a {@code String} with the MongoDB database to write the data
     * @param collection a {@code String} with the MongoDB collection to write the data
     * @param itemType a {@code Class} with the type of the documents to write
     */
    public MongoItemWriter(final MongoClient mongoClient, final String database, final String collection,
            final Class<T> itemType) {
        super(mongoClient, database, collection, itemType);
        this.registry = Arc.container().select(TransactionSynchronizationRegistry.class).get();
    }

    @Override
    public void write(List<T> items) {
        // All the items of the chunk may have been filtered by the ItemProcessor, and MongoDB rejects empty writes
        if (items.isEmpty()) {
            return;
        }

        int status = registry.getTransactionStatus();
        // There is no JTA transaction if the step uses local transactions (jberet.local-tx)
        if (status != Status.STATUS_ACTIVE) {
            throw new IllegalStateException("MongoItemWriter requires an active JTA transaction, status: "
                    + JTAHelper.stringForm(status) + ". Steps with jberet.local-tx=true are not supported");
        }

        ClientSession clientSession = getMongoClient().startSession();
        try {
            clientSession.startTransaction();
            registry.registerInterposedSynchronization(new MongoTransactionSynchronization(clientSession));
        } catch (RuntimeException e) {
            clientSession.close();
            throw e;
        }
        getMongoCollection().insertMany(clientSession, items);
    }

    /**
     * Commits the MongoDB transaction before the JTA transaction completes. A failure to commit the MongoDB transaction
     * rolls back the JTA transaction and fails the chunk, while exceptions in {@link #afterCompletion(int)} are only
     * logged by the transaction manager. Not called if the JTA transaction rolls back.
     */
    private record MongoTransactionSynchronization(ClientSession clientSession) implements Synchronization {
        @Override
        public void beforeCompletion() {
            clientSession.commitTransaction();
        }

        @Override
        public void afterCompletion(int status) {
            try (clientSession) {
                // not committed: the JTA transaction rolled back, or the MongoDB commit failed
                if (clientSession.hasActiveTransaction()) {
                    clientSession.abortTransaction();
                }
            }
        }
    }
}
