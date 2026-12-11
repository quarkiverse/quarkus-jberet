package io.quarkiverse.jberet.it.security;

import java.time.Duration;
import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;

/**
 * Sets an expiration time on some identities, like OIDC does for identities created from a token:
 * <ul>
 * <li>{@code carol} expired a minute ago</li>
 * <li>{@code dave} expires in an hour</li>
 * </ul>
 */
@ApplicationScoped
public class ExpiringIdentityAugmentor implements SecurityIdentityAugmentor {
    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        return Uni.createFrom().item(switch (identity.getPrincipal().getName()) {
            case "carol" -> expiresAt(identity, Instant.now().minus(Duration.ofMinutes(1)));
            case "dave" -> expiresAt(identity, Instant.now().plus(Duration.ofHours(1)));
            default -> identity;
        });
    }

    private static SecurityIdentity expiresAt(SecurityIdentity identity, Instant expireAt) {
        return QuarkusSecurityIdentity.builder(identity)
                .addAttribute("quarkus.identity.expire-time", expireAt.getEpochSecond())
                .build();
    }
}
