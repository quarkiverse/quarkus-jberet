package io.quarkiverse.jberet.it.mongo;

import static io.quarkus.mongodb.runtime.MongoClientBeanUtil.mongoClient;

import java.util.List;

import jakarta.batch.api.chunk.listener.AbstractItemWriteListener;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Named;

import org.bson.Document;

/**
 * Kills the MongoDB sessions after the items are written, so the commit of the MongoDB transaction fails.
 */
@Named
@Dependent
public class KillSessionsListener extends AbstractItemWriteListener {
    @Override
    public void afterWrite(List<Object> items) {
        mongoClient("commit-failure").getDatabase("admin").runCommand(new Document("killAllSessions", List.of()));
    }
}
