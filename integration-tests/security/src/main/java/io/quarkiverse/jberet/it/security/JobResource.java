package io.quarkiverse.jberet.it.security;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.JobExecution;
import jakarta.batch.runtime.JobInstance;
import jakarta.batch.runtime.StepExecution;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;

import org.jberet.schedule.JobScheduleConfigBuilder;
import org.jberet.schedule.JobScheduler;

@Path("/jobs")
public class JobResource {
    @Inject
    JobOperator jobOperator;
    @Inject
    RequestData requestData;
    @Inject
    JobScheduler jobScheduler;

    @POST
    @Path("/{jobName}")
    public long start(@PathParam("jobName") String jobName, @QueryParam("fail") boolean fail) {
        requestData.setValue("caller");
        Properties parameters = new Properties();
        parameters.setProperty("fail", String.valueOf(fail));
        return jobOperator.start(jobName, parameters);
    }

    /**
     * Starts the job from a thread without a request context, like a thread created by the application.
     */
    @POST
    @Path("/{jobName}/thread")
    public long startFromThread(@PathParam("jobName") String jobName) throws Exception {
        CompletableFuture<Long> executionId = new CompletableFuture<>();
        new Thread(() -> {
            try {
                executionId.complete(jobOperator.start(jobName, new Properties()));
            } catch (Throwable e) {
                executionId.completeExceptionally(e);
            }
        }).start();
        return executionId.get(10, TimeUnit.SECONDS);
    }

    @POST
    @Path("/{executionId}/restart")
    public long restart(@PathParam("executionId") long executionId) {
        Properties parameters = new Properties();
        parameters.setProperty("fail", "false");
        return jobOperator.restart(executionId, parameters);
    }

    /**
     * Schedules a single execution of the job with the {@link JobScheduler}.
     */
    @POST
    @Path("/{jobName}/schedule")
    public void schedule(@PathParam("jobName") String jobName) {
        jobScheduler.schedule(JobScheduleConfigBuilder.newInstance()
                .jobName(jobName)
                .initialDelay(0)
                .build());
    }

    @GET
    @Path("/{executionId}")
    public Execution execution(@PathParam("executionId") long executionId) {
        return execution(jobOperator.getJobExecution(executionId));
    }

    /**
     * If the request context of the {@code request-data} job execution was destroyed.
     */
    @GET
    @Path("/{executionId}/request-destroyed")
    public boolean requestDestroyed(@PathParam("executionId") long executionId) {
        return RequestData.DESTROYED.contains("job-" + executionId);
    }

    /**
     * The last execution of a job that is not started by the caller, for instance a scheduled job. Not found until the
     * job starts.
     */
    @GET
    @Path("/{jobName}/last")
    public Execution lastExecution(@PathParam("jobName") String jobName) {
        List<JobInstance> jobInstances = jobOperator.getJobInstances(jobName, 0, 1);
        if (jobInstances.isEmpty()) {
            throw new NotFoundException();
        }
        List<JobExecution> jobExecutions = jobOperator.getJobExecutions(jobInstances.get(0));
        return execution(jobExecutions.get(jobExecutions.size() - 1));
    }

    private Execution execution(JobExecution jobExecution) {
        Map<String, String> steps = new TreeMap<>();
        for (StepExecution stepExecution : jobOperator.getStepExecutions(jobExecution.getExecutionId())) {
            steps.put(stepExecution.getStepName(), stepExecution.getExitStatus());
        }
        return new Execution(jobExecution.getBatchStatus().name(), jobExecution.getExitStatus(), steps);
    }

    /**
     * @param steps the exit status of each step, by step name
     */
    public record Execution(String batchStatus, String exitStatus, Map<String, String> steps) {
    }
}
