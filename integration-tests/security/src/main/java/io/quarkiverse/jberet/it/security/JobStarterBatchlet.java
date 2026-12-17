package io.quarkiverse.jberet.it.security;

import java.util.Properties;

import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.BatchStatus;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Starts the {@code identity-nested-child} job from a job.
 */
@Named
public class JobStarterBatchlet extends AbstractBatchlet {
    @Inject
    JobOperator jobOperator;

    @Override
    public String process() {
        jobOperator.start("identity-nested-child", new Properties());
        return BatchStatus.COMPLETED.toString();
    }
}
