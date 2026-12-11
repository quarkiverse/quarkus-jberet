package io.quarkiverse.jberet.it.security;

import java.util.Properties;

import jakarta.batch.operations.JobOperator;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkus.scheduler.Scheduled;
import io.quarkus.security.identity.RunAsUser;

/**
 * Starts the {@code identity-run-as} job every 2 seconds, as the user {@code scheduler}.
 */
@ApplicationScoped
public class ScheduledJobStarter {
    @Inject
    JobOperator jobOperator;

    @Scheduled(every = "2s")
    @RunAsUser(user = "scheduler")
    void start() {
        jobOperator.start("identity-run-as", new Properties());
    }
}
