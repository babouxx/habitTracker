package com.baboux.perso.habittracker.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
class NightlyJobScheduler {

    private final JobOperator jobOperator;
    private final Job nightlyMaintenanceJob;
    private final Clock clock;

    NightlyJobScheduler(JobOperator jobOperator, Job nightlyMaintenanceJob, Clock clock) {
        this.jobOperator = jobOperator;
        this.nightlyMaintenanceJob = nightlyMaintenanceJob;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "Europe/Paris")
    void run() throws Exception {
        jobOperator.start(nightlyMaintenanceJob,
                new JobParametersBuilder().addLong("run.id", clock.millis()).toJobParameters());
    }
}
