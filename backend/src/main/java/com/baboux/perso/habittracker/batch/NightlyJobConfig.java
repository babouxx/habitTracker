package com.baboux.perso.habittracker.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** Les habitudes d'abord, pour que le score de la veille voie leurs lignes de clôture. */
@Configuration
class NightlyJobConfig {

    @Bean
    Job nightlyMaintenanceJob(JobRepository jobRepository, Step habitClosingStep, Step dailyScoreClosingStep) {
        return new JobBuilder("nightlyMaintenanceJob", jobRepository)
                .start(habitClosingStep)
                .next(dailyScoreClosingStep)
                .build();
    }

    @Bean
    Step habitClosingStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                          NightlyMaintenance maintenance) {
        return step("habitClosingStep", jobRepository, transactionManager, maintenance::closeHabitDays);
    }

    @Bean
    Step dailyScoreClosingStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                               NightlyMaintenance maintenance) {
        return step("dailyScoreClosingStep", jobRepository, transactionManager, maintenance::closeDailyScores);
    }

    private Step step(String name, JobRepository jobRepository, PlatformTransactionManager transactionManager, Runnable work) {
        return new StepBuilder(name, jobRepository)
                .tasklet((contribution, context) -> {
                    work.run();
                    return RepeatStatus.FINISHED;
                }, transactionManager)
                .build();
    }
}
