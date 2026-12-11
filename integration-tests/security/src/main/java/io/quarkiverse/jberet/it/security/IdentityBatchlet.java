package io.quarkiverse.jberet.it.security;

import java.util.Properties;

import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.context.JobContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import io.quarkus.security.identity.SecurityIdentity;

/**
 * Sets the exit status of the job, and of the step or partition, to the name of the user it runs as, or
 * {@code anonymous}.
 */
@Named
public class IdentityBatchlet extends AbstractBatchlet {
    @Inject
    SecurityIdentity identity;
    @Inject
    JobContext jobContext;
    @Inject
    JobOperator jobOperator;

    @Override
    public String process() {
        String user = identity.isAnonymous() ? "anonymous" : identity.getPrincipal().getName();
        jobContext.setExitStatus(user);
        // the "fail" job parameter fails the job after setting the exit status, to restart it
        Properties parameters = jobOperator.getParameters(jobContext.getExecutionId());
        if (Boolean.parseBoolean(parameters.getProperty("fail"))) {
            throw new IllegalStateException("Failed on purpose, to restart the job");
        }
        return user;
    }
}
