package io.quarkiverse.jberet.deployment;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

import jakarta.annotation.Priority;
import jakarta.batch.api.Batchlet;
import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.BatchStatus;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.jboss.logmanager.formatters.PatternFormatter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.security.identity.CurrentIdentityAssociation;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.quarkus.test.QuarkusExtensionTest;
import io.smallrye.mutiny.Uni;

/**
 * The identity is not propagated with a {@link CurrentIdentityAssociation} that does not extend
 * <code>AbstractSecurityIdentityAssociation</code>, and a warning is logged for each Job,
 * but not for its Partitions.
 */
public class CustomIdentityAssociationTest {
    @RegisterExtension
    static QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar
                    .addClasses(CustomIdentityAssociation.class, IdentityBatchlet.class)
                    .addAsManifestResource("devui-identity.xml", "batch-jobs/identity.xml")
                    .addAsManifestResource("identity-partition.xml", "batch-jobs/identity-partition.xml"))
            .overrideRuntimeConfigKey("quarkus.scheduler.enabled", "false")
            .setLogRecordPredicate(record -> record.getLevel().intValue() >= Level.WARNING.intValue()
                    && "io.quarkiverse.jberet".equals(record.getLoggerName()))
            .assertLogRecords(records -> {
                // one for each Job, and none for the Partitions
                assertEquals(2, records.size());
                records.forEach(record -> {
                    String message = new PatternFormatter("%m").format(record);
                    assertTrue(message.contains("SecurityIdentity is not propagated"), message);
                    assertTrue(message.contains(CustomIdentityAssociation.class.getName()), message);
                });
            });

    @Inject
    JobOperator jobOperator;
    @Inject
    CurrentIdentityAssociation identityAssociation;

    @Test
    @ActivateRequestContext
    void identityNotPropagated() {
        identityAssociation.setIdentity(QuarkusSecurityIdentity.builder().setPrincipal(new User("naruto")).build());
        long executionId = runJob("identity");
        assertEquals("anonymous=true", jobOperator.getStepExecutions(executionId).get(0).getExitStatus());
        runJob("identity-partition");
    }

    private long runJob(String jobName) {
        long executionId = jobOperator.start(jobName, new Properties());
        await().atMost(5, TimeUnit.SECONDS)
                .until(() -> BatchStatus.COMPLETED.equals(jobOperator.getJobExecution(executionId).getBatchStatus()));
        return executionId;
    }

    record User(String name) implements Principal {
        @Override
        public String getName() {
            return name;
        }
    }

    @Alternative
    @Priority(1)
    @RequestScoped
    public static class CustomIdentityAssociation implements CurrentIdentityAssociation {
        private SecurityIdentity identity;

        @Override
        public void setIdentity(SecurityIdentity identity) {
            this.identity = identity;
        }

        @Override
        public void setIdentity(Uni<SecurityIdentity> identity) {
            this.identity = identity.await().indefinitely();
        }

        @Override
        public SecurityIdentity getIdentity() {
            return identity != null ? identity : QuarkusSecurityIdentity.builder().setAnonymous(true).build();
        }

        @Override
        public Uni<SecurityIdentity> getDeferredIdentity() {
            return Uni.createFrom().item(getIdentity());
        }
    }

    @Named("identity")
    @Dependent
    public static class IdentityBatchlet implements Batchlet {
        @Inject
        CurrentIdentityAssociation identityAssociation;

        @Override
        public String process() {
            return "anonymous=" + identityAssociation.getIdentity().isAnonymous();
        }

        @Override
        public void stop() {
        }
    }
}
