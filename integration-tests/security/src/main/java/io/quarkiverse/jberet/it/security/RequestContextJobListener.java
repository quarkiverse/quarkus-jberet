package io.quarkiverse.jberet.it.security;

import jakarta.batch.api.listener.AbstractJobListener;
import jakarta.enterprise.context.control.RequestContextController;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;

/**
 * The workaround from <a href="https://github.com/quarkusio/quarkus/discussions/58980">quarkus#58980</a>, used by
 * applications before a job had its own request context: activates a request context when the job starts, to set the
 * user {@code batch}, and deactivates it when the job ends.
 */
@Named
public class RequestContextJobListener extends AbstractJobListener {
    @Inject
    RequestContextController requestContextController;
    @Inject
    CurrentIdentityAssociation identityAssociation;

    @Override
    public void beforeJob() {
        requestContextController.activate();
        identityAssociation.setIdentity(QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("batch"))
                .build());
    }

    @Override
    public void afterJob() {
        requestContextController.deactivate();
    }
}
