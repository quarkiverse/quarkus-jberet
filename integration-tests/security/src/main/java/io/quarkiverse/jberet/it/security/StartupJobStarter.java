package io.quarkiverse.jberet.it.security;

import java.util.Properties;

import jakarta.batch.operations.JobOperator;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import io.quarkus.runtime.StartupEvent;

/**
 * Starts the {@code identity-startup} job when the application starts.
 */
@ApplicationScoped
public class StartupJobStarter {
    @Inject
    JobOperator jobOperator;

    void onStart(@Observes StartupEvent event) {
        jobOperator.start("identity-startup", new Properties());
    }
}
