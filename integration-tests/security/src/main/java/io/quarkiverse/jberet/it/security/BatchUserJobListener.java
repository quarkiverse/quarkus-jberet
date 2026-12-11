package io.quarkiverse.jberet.it.security;

import java.time.Duration;
import java.time.Instant;

import jakarta.batch.api.listener.AbstractJobListener;
import jakarta.batch.runtime.context.JobContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;

/**
 * Runs the job as the user {@code batch}, regardless of the caller.
 */
@Named
public class BatchUserJobListener extends AbstractJobListener {
    @Inject
    CurrentIdentityAssociation identityAssociation;
    @Inject
    JobContext jobContext;

    @Override
    public void beforeJob() {
        QuarkusSecurityIdentity.Builder identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("batch"));
        // the "expired" job property sets an identity that expired a minute ago, like the identity of a job that runs
        // longer than its identity
        if (Boolean.parseBoolean(jobContext.getProperties().getProperty("expired"))) {
            identity.addAttribute("quarkus.identity.expire-time",
                    Instant.now().minus(Duration.ofMinutes(1)).getEpochSecond());
        }
        identityAssociation.setIdentity(identity.build());
    }
}
