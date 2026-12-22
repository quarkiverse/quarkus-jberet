package io.quarkiverse.jberet.it.mongo;

import static io.restassured.RestAssured.given;
import static jakarta.batch.runtime.BatchStatus.COMPLETED;
import static jakarta.batch.runtime.BatchStatus.FAILED;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.batch.runtime.BatchStatus;
import jakarta.inject.Inject;

import org.jberet.rest.client.BatchClient;
import org.jberet.rest.entity.JobExecutionEntity;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.vertx.http.HttpServer;

@QuarkusTest
class MongoJobTest {
    @Inject
    HttpServer server;

    @Test
    void chunk() throws Exception {
        // TODO - Serialization error when Job not found - Not related with Mongo, but check
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));

        Auction auction = given().get("/auctions/default/{id}", 279573567L).then().statusCode(200).extract().as(Auction.class);
        assertNotNull(auction);
        assertEquals(3800000, auction.getBid());
        assertEquals(4000000, auction.getBuyout());
        assertEquals(22792, auction.getItemId());
        assertEquals(20, auction.getQuantity());
    }

    @Test
    void chunkClientNamed() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo-named", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));

        Auction auction = given().get("/auctions/aggra/{id}", 279573567L).then().statusCode(200).extract().as(Auction.class);
        assertNotNull(auction);
        assertEquals(3800000, auction.getBid());
        assertEquals(4000000, auction.getBuyout());
        assertEquals(22792, auction.getItemId());
        assertEquals(20, auction.getQuantity());
    }

    @Test
    void chunkClientNamedWithReactiveInjection() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo-named-reactive-injection", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));

        Auction auction = given().get("/auctions/horde/{id}", 279573567L).then().statusCode(200).extract().as(Auction.class);
        assertNotNull(auction);
        assertEquals(3800000, auction.getBid());
        assertEquals(4000000, auction.getBuyout());
        assertEquals(22792, auction.getItemId());
        assertEquals(20, auction.getQuantity());
    }

    @Test
    void chunkNoClientInjection() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo-no-injection", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));
    }

    @Test
    void mongoBeans() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo-beans", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));

        Auction[] auctions = given().get("/auctions/beans").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(2, auctions.length);
    }

    @Test
    void mongoSkip() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        Properties properties = new Properties();
        properties.setProperty("auctions.file", "auctions.json");
        JobExecutionEntity jobExecution = batchClient.startJob("mongo-skip", properties);

        await().atMost(5, SECONDS)
                .until(() -> COMPLETED.equals(batchClient.getJobExecution(jobExecution.getExecutionId()).getBatchStatus()));

        Auction[] auctions = given().get("/auctions/skip").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(6, auctions.length);
    }

    @Test
    void localTransaction() throws Exception {
        // the writer requires a JTA transaction, the items must not be dropped silently
        assertEquals(FAILED, runJob("mongo-local-tx"));

        Auction[] auctions = given().get("/auctions/local-tx").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(0, auctions.length);
    }

    @Test
    void commitFailure() throws Exception {
        assertEquals(FAILED, runJob("mongo-commit-failure"));

        Auction[] auctions = given().get("/auctions/commit-failure").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(0, auctions.length);
    }

    @Test
    void filteredChunk() throws Exception {
        assertEquals(COMPLETED, runJob("mongo-filtered-chunk"));

        Auction[] auctions = given().get("/auctions/filtered-chunk").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(5, auctions.length);
    }

    @Test
    void readerRestart() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        long executionId = batchClient.startJob("mongo-reader-restart", new Properties()).getExecutionId();
        assertEquals(FAILED, awaitJob(batchClient, executionId));

        // the second execution commits a chunk and fails again, the third one must continue after that chunk
        executionId = batchClient.restartJobExecution(executionId, new Properties()).getExecutionId();
        assertEquals(FAILED, awaitJob(batchClient, executionId));
        executionId = batchClient.restartJobExecution(executionId, new Properties()).getExecutionId();
        assertEquals(COMPLETED, awaitJob(batchClient, executionId));

        Long[] ids = given().get("/auctions/collected/mongo-reader-restart").then().statusCode(200).extract()
                .as(Long[].class);
        assertEquals(8, ids.length);
        assertEquals(8, Set.of(ids).size());
    }

    @Test
    void readerRestartLimit() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        long executionId = batchClient.startJob("mongo-reader-restart-limit", new Properties()).getExecutionId();
        assertEquals(FAILED, awaitJob(batchClient, executionId));

        // the limit applies to all the executions, and not to each one
        executionId = batchClient.restartJobExecution(executionId, new Properties()).getExecutionId();
        assertEquals(COMPLETED, awaitJob(batchClient, executionId));

        Long[] ids = given().get("/auctions/collected/mongo-reader-restart-limit").then().statusCode(200).extract()
                .as(Long[].class);
        assertEquals(6, ids.length);
    }

    @Test
    void readerRestartSkip() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        long executionId = batchClient.startJob("mongo-reader-restart-skip", new Properties()).getExecutionId();
        assertEquals(FAILED, awaitJob(batchClient, executionId));

        // the documents skipped by the skip property are not read on restart
        executionId = batchClient.restartJobExecution(executionId, new Properties()).getExecutionId();
        assertEquals(COMPLETED, awaitJob(batchClient, executionId));

        Auction[] auctions = given().get("/auctions/reader-skip").then().statusCode(200).extract().as(Auction[].class);
        List<Long> expected = Stream.of(auctions).map(Auction::getId).sorted().skip(2).toList();
        Long[] ids = given().get("/auctions/collected/mongo-reader-restart-skip").then().statusCode(200).extract()
                .as(Long[].class);
        assertEquals(6, ids.length);
        assertEquals(expected, List.of(ids));
    }

    @Test
    void readerRestartLimitReached() throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        long executionId = batchClient.startJob("mongo-reader-restart-limit-reached", new Properties()).getExecutionId();
        assertEquals(FAILED, awaitJob(batchClient, executionId));

        // the first execution read all the documents of the limit, there is nothing left to read
        executionId = batchClient.restartJobExecution(executionId, new Properties()).getExecutionId();
        assertEquals(COMPLETED, awaitJob(batchClient, executionId));

        Long[] ids = given().get("/auctions/collected/mongo-reader-restart-limit-reached").then().statusCode(200).extract()
                .as(Long[].class);
        assertEquals(3, ids.length);
    }

    @Test
    void upsert() throws Exception {
        // the second step writes the same auctions again, which fails with duplicate keys if inserted
        assertEquals(COMPLETED, runJob("mongo-upsert"));

        Auction[] auctions = given().get("/auctions/upsert").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(8, auctions.length);
        for (Auction auction : auctions) {
            assertEquals(QuantityItemProcessor.QUANTITY, auction.getQuantity());
        }
    }

    @Test
    void remove() throws Exception {
        // the second step removes all the auctions, except the first three that are filtered
        assertEquals(COMPLETED, runJob("mongo-remove"));

        Auction[] auctions = given().get("/auctions/remove").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(3, auctions.length);
    }

    @Test
    void upsertWithoutPrimaryKey() throws Exception {
        assertEquals(FAILED, runJob("mongo-upsert-no-key"));

        Auction[] auctions = given().get("/auctions/upsert-no-key").then().statusCode(200).extract().as(Auction[].class);
        assertEquals(0, auctions.length);
    }

    private BatchStatus runJob(final String job) throws Exception {
        BatchClient batchClient = new BatchClient(server.getLocalBaseUri().toString());
        return awaitJob(batchClient, batchClient.startJob(job, new Properties()).getExecutionId());
    }

    private static BatchStatus awaitJob(final BatchClient batchClient, final long executionId) {
        return await().atMost(10, SECONDS).until(() -> batchClient.getJobExecution(executionId).getBatchStatus(),
                status -> status == COMPLETED || status == FAILED);
    }
}
