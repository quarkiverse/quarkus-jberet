package io.quarkiverse.jberet.it.security;

import java.util.ArrayList;
import java.util.List;

import jakarta.batch.api.partition.AbstractPartitionAnalyzer;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Sets the exit status of the job to the names of the users the partitions run as, separated by commas.
 */
@Named
public class IdentityPartitionAnalyzer extends AbstractPartitionAnalyzer {
    @Inject
    JobContext jobContext;

    private final List<String> users = new ArrayList<>();

    @Override
    public void analyzeStatus(BatchStatus batchStatus, String exitStatus) {
        users.add(exitStatus);
        jobContext.setExitStatus(String.join(",", users));
    }
}
