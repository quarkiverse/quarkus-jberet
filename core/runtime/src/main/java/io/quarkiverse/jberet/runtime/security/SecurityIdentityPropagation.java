package io.quarkiverse.jberet.runtime.security;

import java.util.concurrent.TimeUnit;

import io.quarkus.arc.Arc;
import io.quarkus.arc.ArcContainer;
import io.quarkus.arc.ClientProxy;
import io.quarkus.arc.InstanceHandle;
import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.spi.runtime.AbstractSecurityIdentityAssociation;

/**
 * Propagates the {@link SecurityIdentity} of the thread that submits a JBeret task to the task.
 * <p>
 * Each task runs in its own CDI request context (see {@code ContextualJobTask}), and the {@link SecurityIdentity} is
 * stored in a request scoped {@link CurrentIdentityAssociation}, so it must be set again in the request context of the
 * task:
 * <ul>
 * <li>a Job inherits the identity of the caller that started or restarted it (for instance, the user of an HTTP
 * request)</li>
 * <li>a Split Flow or a Partition inherits the identity of the Job (or Flow) that submitted it, including an identity
 * set by the Job itself, for instance in a {@link jakarta.batch.api.listener.JobListener}</li>
 * </ul>
 * The {@link SecurityIdentity} is captured without triggering authentication. It is only checked for expiration when a
 * Job starts: a Job does not inherit an identity that expired before the Job started. Split Flows and Partitions always
 * inherit the identity of the Job, so the whole Job execution runs with the same identity, even if the identity expires
 * during the execution.
 * <p>
 * Only used when Quarkus Security is present, because the {@link CurrentIdentityAssociation} bean is only available
 * with a Quarkus Security extension.
 */
public final class SecurityIdentityPropagation {
    private static final String IDENTITY_EXPIRE_TIME = "quarkus.identity.expire-time";

    private SecurityIdentityPropagation() {
    }

    /**
     * Captures the {@link SecurityIdentity} of the current thread.
     *
     * @param task the task to run with the captured identity
     * @param checkExpiration <code>true</code> to not set an identity that expired before the task started
     * @return a {@link Runnable} that sets the identity and runs the task. It must run in the request context of the task.
     */
    public static Runnable propagate(final Runnable task, final boolean checkExpiration) {
        SecurityIdentity identity = currentIdentity();
        if (identity == null) {
            return task;
        }
        return () -> {
            if (!checkExpiration || !isExpired(identity)) {
                Arc.requireContainer().instance(CurrentIdentityAssociation.class).get().setIdentity(identity);
            }
            task.run();
        };
    }

    private static SecurityIdentity currentIdentity() {
        ArcContainer container = Arc.requireContainer();
        // all builtin identity associations are request scoped
        if (!container.requestContext().isActive()) {
            return null;
        }
        InstanceHandle<CurrentIdentityAssociation> association = container.instance(CurrentIdentityAssociation.class);
        if (association.isAvailable()
                && ClientProxy.unwrap(association.get()) instanceof AbstractSecurityIdentityAssociation identityAssociation) {
            // does not trigger authentication, null if the identity was not resolved
            return identityAssociation.getIdentityValue();
        }
        return null;
    }

    private static boolean isExpired(final SecurityIdentity identity) {
        if (identity.getAttribute(IDENTITY_EXPIRE_TIME) instanceof Long expireAt) {
            return TimeUnit.SECONDS.toMillis(expireAt) <= System.currentTimeMillis();
        }
        return false;
    }
}
