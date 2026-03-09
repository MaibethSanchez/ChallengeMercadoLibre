package com.mercadolibre.bff.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class AsyncConfig {

    /**
     * Dedicated thread pool for CompletableFuture.supplyAsync() calls in ItemAggregatorService.
     * ForkJoinPool.commonPool() is avoided because JDBC operations are blocking I/O — they would
     * starve the common pool and degrade throughput for the entire JVM.
     */
    @Bean(name = "aggregatorExecutor")
    public Executor aggregatorExecutor() {
        final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("aggregator-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
