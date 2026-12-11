package io.quarkiverse.jberet.deployment.devui;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import jakarta.batch.api.Batchlet;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.arc.Arc;
import io.quarkus.devui.tests.DevUIJsonRPCTest;
import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.test.QuarkusDevModeTest;
import tools.jackson.databind.JsonNode;

/**
 * A Job started from the Dev UI, with Quarkus Security.
 */
public class JBeretDevUISecurityTest extends DevUIJsonRPCTest {
    @RegisterExtension
    static final QuarkusDevModeTest TEST = new QuarkusDevModeTest()
            .withApplicationRoot(jar -> jar
                    .addClasses(IdentityBatchlet.class)
                    .addAsManifestResource("devui-identity.xml", "batch-jobs/identity.xml"));

    public JBeretDevUISecurityTest() {
        super("quarkus-jberet");
    }

    @Test
    void jobStartedFromDevUIRunsAnonymous() throws Exception {
        JsonNode started = executeJsonRPCMethod("startJob", Map.of("jobName", "identity", "parameters", Map.of()));
        assertTrue(started.get("success").asBoolean(), started.toString());
        long executionId = started.get("executionId").asLong();

        await().atMost(10, TimeUnit.SECONDS).until(() -> {
            JsonNode steps = executeJsonRPCMethod("getStepExecutions", Map.of("executionId", executionId));
            return steps.size() == 1 && "COMPLETED".equals(steps.get(0).get("batchStatus").asString());
        });
        JsonNode step = executeJsonRPCMethod("getStepExecutions", Map.of("executionId", executionId)).get(0);
        assertEquals("requestContextActive=true,anonymous=true", step.get("exitStatus").asString());
    }

    @Named("identity")
    @Dependent
    public static class IdentityBatchlet implements Batchlet {
        @Inject
        CurrentIdentityAssociation identityAssociation;

        @Override
        public String process() {
            return "requestContextActive=" + Arc.container().requestContext().isActive()
                    + ",anonymous=" + identityAssociation.getIdentity().isAnonymous();
        }

        @Override
        public void stop() {
        }
    }
}
