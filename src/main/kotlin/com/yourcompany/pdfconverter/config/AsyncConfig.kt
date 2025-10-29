package com.yourcompany.pdfconverter.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.Executor

/**
 * Configuration for asynchronous processing
 */
@Configuration
@EnableAsync
class AsyncConfig {

    @Bean(name = ["pdfConversionExecutor"])
    fun pdfConversionExecutor(): Executor {
        val executor = ThreadPoolTaskExecutor()
        executor.corePoolSize = 3
        executor.maxPoolSize = 10
        executor.queueCapacity = 100
        executor.setThreadNamePrefix("pdf-converter-")
        executor.initialize()
        return executor
    }

    @Bean(name = ["batchProcessorExecutor"])
    fun batchProcessorExecutor(): Executor {
        val executor = ThreadPoolTaskExecutor()
        executor.corePoolSize = 5
        executor.maxPoolSize = 15
        executor.queueCapacity = 500
        executor.setThreadNamePrefix("batch-processor-")
        executor.initialize()
        return executor
    }
}
