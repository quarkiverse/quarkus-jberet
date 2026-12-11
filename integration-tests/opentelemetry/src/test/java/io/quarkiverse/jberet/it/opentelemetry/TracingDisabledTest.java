package io.quarkiverse.jberet.it.opentelemetry;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Properties;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.BatchRuntime;
import jakarta.batch.runtime.BatchStatus;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

@QuarkusTest
@TestProfile(TracingDisabledTest.TracingDisabledProfile.class)
class TracingDisabledTest {
    @Inject
    InMemorySpanExporter exporter;
    @Inject
    OpenTelemetry openTelemetry;

    @Test
    void disabled() throws Exception {
        exporter.reset();
        JobOperator jobOperator = BatchRuntime.getJobOperator();
        long executionId = jobOperator.start("chunk", new Properties());
        await().atMost(5, SECONDS)
                .until(() -> jobOperator.getJobExecution(executionId).getBatchStatus() == BatchStatus.COMPLETED);

        // Give the span processor a chance to export
        Thread.sleep(200);
        assertTrue(exporter.getFinishedSpanItems().stream().noneMatch(span -> span.getName().startsWith("BatchJob")));
    }

    /**
     * Disabling the traces only removes the Job, Step and Chunk spans. The Job still executes with the OpenTelemetry
     * context of the caller.
     */
    @Test
    void contextPropagation() {
        exporter.reset();
        JobOperator jobOperator = BatchRuntime.getJobOperator();
        Span parent = openTelemetry.getTracer("test").spanBuilder("parent").startSpan();
        long executionId;
        try (Scope ignored = parent.makeCurrent()) {
            executionId = jobOperator.start("batchlet", new Properties());
        } finally {
            parent.end();
        }
        await().atMost(5, SECONDS)
                .until(() -> jobOperator.getJobExecution(executionId).getBatchStatus() == BatchStatus.COMPLETED);

        assertEquals(parent.getSpanContext().getTraceId(), jobOperator.getJobExecution(executionId).getExitStatus());
        assertTrue(exporter.getFinishedSpanItems().stream().noneMatch(span -> span.getName().startsWith("BatchJob")));
    }

    public static class TracingDisabledProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.jberet.telemetry.traces.enabled", "false");
        }
    }
}
