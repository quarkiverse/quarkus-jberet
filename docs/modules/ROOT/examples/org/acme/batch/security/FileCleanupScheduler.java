package org.acme.batch.security;

import java.util.Properties;

import jakarta.batch.operations.JobOperator;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkus.scheduler.Scheduled;
import io.quarkus.security.identity.RunAsUser;

@ApplicationScoped
public class FileCleanupScheduler {
    @Inject
    JobOperator jobOperator;

    @Scheduled(cron = "0 0 23 ? * * *")
    @RunAsUser(user = "batch", roles = "admin") // <1>
    void cleanup() {
        jobOperator.start("fileCleanupJob", new Properties()); // <2>
    }
}
