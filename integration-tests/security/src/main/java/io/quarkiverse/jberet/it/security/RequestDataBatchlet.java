package io.quarkiverse.jberet.it.security;

import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Sets the exit status of the job to the {@link RequestData} value the job sees, and then sets the value to
 * {@code job-<executionId>}.
 */
@Named
public class RequestDataBatchlet extends AbstractBatchlet {
    @Inject
    RequestData requestData;
    @Inject
    JobContext jobContext;

    @Override
    public String process() {
        jobContext.setExitStatus(requestData.getValue());
        requestData.setValue("job-" + jobContext.getExecutionId());
        return BatchStatus.COMPLETED.toString();
    }
}
