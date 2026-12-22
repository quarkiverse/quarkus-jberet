package io.quarkiverse.jberet.it.opentelemetry;

import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.api.BatchProperty;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import io.opentelemetry.api.trace.Span;

@Named
public class TracingBatchlet extends AbstractBatchlet {
    @Inject
    @BatchProperty
    boolean fail;
    @Inject
    JobContext jobContext;

    @Override
    public String process() {
        if (fail) {
            throw new IllegalStateException("Batchlet failed");
        }
        // The trace the Job executes in, to check that the OpenTelemetry context of the caller is propagated
        jobContext.setExitStatus(Span.current().getSpanContext().getTraceId());
        return BatchStatus.COMPLETED.toString();
    }
}
