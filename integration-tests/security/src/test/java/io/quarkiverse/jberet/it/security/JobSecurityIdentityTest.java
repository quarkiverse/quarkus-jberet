package io.quarkiverse.jberet.it.security;

import static io.restassured.RestAssured.given;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class JobSecurityIdentityTest {
    @Test
    void jobInheritsTheCallerIdentity() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("alice")));
    }

    @Test
    void jobStartedByAnUnauthenticatedCallerRunsAnonymous() {
        String executionId = given()
                .post("/jobs/{jobName}", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobDoesNotShareTheRequestContextOfTheCaller() {
        String executionId = given()
                .post("/jobs/{jobName}", "request-data")
                .then()
                .statusCode(200)
                .extract().asString();

        // the caller sets the request data to "caller"
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("unset")));
    }

    @Test
    void jobRunsWithTheIdentitySetByAJobListener() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-listener")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("batch")));
    }

    @Test
    void partitionsRunWithTheIdentityOfTheJob() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-partition")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job sets the user "batch", and runs 2 partitions
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("batch,batch")));
    }

    @Test
    void splitFlowsRunWithTheIdentityOfTheJob() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-split")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job sets the user "batch", and runs 2 flows in a split
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("steps.'flow1-step'", equalTo("batch"))
                .body("steps.'flow2-step'", equalTo("batch")));
    }

    @Test
    void restartedJobRunsWithTheIdentityOfTheCallerThatRestartsIt() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .queryParam("fail", true)
                .post("/jobs/{jobName}", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("FAILED"))
                .body("exitStatus", equalTo("alice")));

        String restartExecutionId = given().auth().preemptive().basic("bob", "bob")
                .post("/jobs/{executionId}/restart", executionId)
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", restartExecutionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("bob")));
    }

    @Test
    void jobScheduledWithTheJobSchedulerRunsAnonymous() {
        given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}/schedule", "identity-scheduled")
                .then()
                .statusCode(204);

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{jobName}/last", "identity-scheduled")
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobScheduledWithTheCronConfigurationRunsAnonymous() {
        // quarkus.jberet.job."identity-cron".cron starts the job every 2 seconds
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{jobName}/last", "identity-cron")
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobStartedFromAScheduledMethodRunsAsTheRunAsUser() {
        // ScheduledJobStarter starts the job every 2 seconds, as the user "scheduler"
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{jobName}/last", "identity-run-as")
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("scheduler")));
    }

    @Test
    void jobStartedOnStartupRunsAnonymous() {
        // StartupJobStarter starts the job when the application starts
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{jobName}/last", "identity-startup")
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobStartedByAJobRunsWithTheIdentityOfThatJob() {
        given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-nested")
                .then()
                .statusCode(200);

        // the job sets the user "batch", and starts the identity-nested-child job
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{jobName}/last", "identity-nested-child")
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("batch")));
    }

    @Test
    void jobDoesNotInheritAnExpiredIdentity() {
        // the identity of carol expired before the job starts
        String executionId = given().auth().preemptive().basic("carol", "carol")
                .post("/jobs/{jobName}", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobInheritsAnIdentityThatExpiresLater() {
        // the identity of dave expires in an hour
        String executionId = given().auth().preemptive().basic("dave", "dave")
                .post("/jobs/{jobName}", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("dave")));
    }

    @Test
    void partitionsRunWithTheIdentityOfTheJobAfterItExpires() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-partition-expired")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job sets the user "batch" with an expired identity, and runs 2 partitions
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("batch,batch")));
    }

    @Test
    void splitFlowsRunWithTheIdentityOfTheJobAfterItExpires() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-split-expired")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job sets the user "batch" with an expired identity, and runs 2 flows in a split
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("steps.'flow1-step'", equalTo("batch"))
                .body("steps.'flow2-step'", equalTo("batch")));
    }

    @Test
    void jobStartedFromAThreadWithoutRequestContextRunsAnonymous() {
        // the endpoint starts the job from a new thread, which does not have the identity of alice
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}/thread", "identity")
                .then()
                .statusCode(200)
                .extract().asString();

        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("anonymous")));
    }

    @Test
    void jobRequestContextIsDestroyedWhenTheJobEnds() {
        String executionId = given()
                .post("/jobs/{jobName}", "request-data")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job sets its request data, which is destroyed with the request context of the job
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}/request-destroyed", executionId)
                .then()
                .statusCode(200)
                .body(equalTo("true")));
    }

    @Test
    void jobThatActivatesARequestContextStillRunsWithItsIdentity() {
        String executionId = given().auth().preemptive().basic("alice", "alice")
                .post("/jobs/{jobName}", "identity-request-context")
                .then()
                .statusCode(200)
                .extract().asString();

        // the job activates a request context to set the user "batch", like applications did before quarkus#58980
        await().atMost(10, SECONDS).untilAsserted(() -> given()
                .get("/jobs/{executionId}", executionId)
                .then()
                .statusCode(200)
                .body("batchStatus", equalTo("COMPLETED"))
                .body("exitStatus", equalTo("batch")));
    }
}
