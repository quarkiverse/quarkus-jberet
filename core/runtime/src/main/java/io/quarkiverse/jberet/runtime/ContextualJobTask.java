package io.quarkiverse.jberet.runtime;

import org.eclipse.microprofile.context.ThreadContext;
import org.jberet.spi.JobTask;

/**
 * A {@link JobTask} that runs with the context captured when it was submitted.
 * <p>
 * JBeret submits Jobs, Split Flows and Partitions as tasks executed by other threads. Each task:
 * <ul>
 * <li>runs in its own CDI request context: the {@link ThreadContext} clears the CDI context, which in ArC activates a
 * new request context when the task starts and destroys it when the task ends. A task never shares the request
 * context of the thread that submitted it (for instance, an HTTP request that started a Job), so it does not depend on
 * its lifecycle</li>
 * <li>does not join the transaction of the submitting thread</li>
 * <li>propagates the other contexts of the submitting thread, for instance the OpenTelemetry context, so the spans of
 * the task are children of the span that submitted it</li>
 * <li>with Quarkus Security, runs with the {@code SecurityIdentity} of the submitting thread, see
 * {@link io.quarkiverse.jberet.runtime.security.SecurityIdentityPropagation}</li>
 * </ul>
 * The context must be captured on submission, and not when the task is handed to the executor, because
 * {@link org.jberet.spi.JobExecutor} may queue the task and execute it later from another thread.
 */
class ContextualJobTask implements JobTask {
    private final JobTask delegate;
    private final Runnable contextual;

    /**
     * @param delegate the task submitted by JBeret
     * @param contextual runs the task with the captured context
     */
    ContextualJobTask(final JobTask delegate, final Runnable contextual) {
        this.delegate = delegate;
        this.contextual = contextual;
    }

    @Override
    public int getRequiredRemainingPermits() {
        return delegate.getRequiredRemainingPermits();
    }

    @Override
    public void run() {
        contextual.run();
    }
}
