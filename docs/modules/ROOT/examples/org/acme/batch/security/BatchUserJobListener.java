package org.acme.batch.security;

import jakarta.batch.api.listener.AbstractJobListener;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;

@Named
public class BatchUserJobListener extends AbstractJobListener {
    @Inject
    CurrentIdentityAssociation identityAssociation;

    @Override
    public void beforeJob() {
        identityAssociation.setIdentity(QuarkusSecurityIdentity.builder() // <1>
                .setPrincipal(new QuarkusPrincipal("batch"))
                .addRole("admin")
                .build());
    }
}
