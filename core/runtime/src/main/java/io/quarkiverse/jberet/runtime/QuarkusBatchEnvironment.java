package io.quarkiverse.jberet.runtime;

import java.util.Properties;

import jakarta.enterprise.inject.spi.Bean;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.transaction.TransactionManager;

import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.context.ThreadContext;
import org.jberet.creation.AbstractArtifactFactory;
import org.jberet.repository.JobRepository;
import org.jberet.runtime.runner.JobExecutionRunner;
import org.jberet.spi.ArtifactFactory;
import org.jberet.spi.BatchEnvironment;
import org.jberet.spi.JobExecutor;
import org.jberet.spi.JobTask;
import org.jberet.spi.JobXmlResolver;

import io.quarkiverse.jberet.runtime.security.SecurityIdentityPropagation;
import io.quarkus.arc.Arc;
import io.quarkus.arc.InjectableBean;

class QuarkusBatchEnvironment implements BatchEnvironment {
    private final ArtifactFactory artifactFactory;
    private final JobExecutor jobExecutor;
    private final JobRepository jobRepository;
    private final TransactionManager transactionManager;
    private final ThreadContext threadContext;
    private final boolean security;

    private static final Properties PROPS = new Properties();

    public QuarkusBatchEnvironment(
            final JobRepository jobRepository,
            final JobExecutor jobExecutor,
            final TransactionManager transactionManager,
            final boolean security) {

        this.artifactFactory = new QuarkusArtifactFactory();
        this.jobExecutor = jobExecutor;
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        // Each task runs in its own CDI request context, see ContextualJobTask. Tasks never join the transaction of
        // the submitting thread, like with the MicroProfile Context Propagation defaults. JBeret already suspends the
        // caller transaction when it starts or restarts a Job, and submits Split Flows and Partitions without one. The
        // other contexts are propagated, like the OpenTelemetry context, so the spans of a task are children of the span
        // that submitted it.
        this.threadContext = ThreadContext.builder()
                .propagated(ThreadContext.ALL_REMAINING)
                .cleared(ThreadContext.CDI, ThreadContext.TRANSACTION)
                .unchanged()
                .build();
        this.security = security;
    }

    @Override
    public ClassLoader getClassLoader() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = QuarkusBatchEnvironment.class.getClassLoader();
        }
        return cl;
    }

    @Override
    public ArtifactFactory getArtifactFactory() {
        return artifactFactory;
    }

    @Override
    public void submitTask(JobTask jobTask) {
        // the identity is set in the new request context of the task, so it runs inside the ThreadContext. The
        // expiration of the identity is only checked when a Job starts, Split Flows and Partitions always inherit the
        // identity of the Job. The warning for an unsupported CurrentIdentityAssociation is also only logged for the Job
        Runnable task = security
                ? SecurityIdentityPropagation.propagate(jobTask, jobTask instanceof JobExecutionRunner)
                : jobTask;
        jobExecutor.execute(new ContextualJobTask(jobTask, threadContext.contextualRunnable(task)));
    }

    @Override
    public TransactionManager getTransactionManager() {
        return transactionManager;
    }

    @Override
    public JobRepository getJobRepository() {
        return jobRepository;
    }

    @Override
    public JobXmlResolver getJobXmlResolver() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Properties getBatchConfigurationProperties() {
        return PROPS;
    }

    @Override
    public String getApplicationName() {
        return ConfigProvider.getConfig().getConfigValue("quarkus.application.name").getValue();
    }

    static class QuarkusArtifactFactory extends AbstractArtifactFactory {
        @Override
        public Object create(String ref, Class<?> cls, ClassLoader classLoader) {
            BeanManager bm = Arc.container().beanManager();
            Bean<?> bean = bm.resolve(bm.getBeans(ref));
            return bean == null ? null : bm.getReference(bean, Object.class, bm.createCreationalContext(bean));
        }

        @Override
        public Class<?> getArtifactClass(String ref, ClassLoader classLoader) {
            BeanManager bm = Arc.container().beanManager();
            Bean<?> bean = bm.resolve(bm.getBeans(ref));
            return bean == null ? null : ((InjectableBean<?>) bean).getImplementationClass();
        }
    }
}
