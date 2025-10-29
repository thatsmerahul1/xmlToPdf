package com.yourcompany.pdfconverter.service

import com.yourcompany.pdfconverter.config.ConverterConfig
import com.yourcompany.pdfconverter.model.ConversionJob
import com.yourcompany.pdfconverter.model.JobStatus
import jakarta.annotation.PreDestroy
import mu.KotlinLogging
import org.springframework.stereotype.Service
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private val logger = KotlinLogging.logger {}

/**
 * In-memory queue service for managing conversion jobs with multi-threaded processing
 * This is a POC implementation - will be replaced with Kafka in production
 */
@Service
class QueueService(
    private val batchProcessingService: BatchProcessingService,
    private val config: ConverterConfig
) {

    // Use bounded queue to prevent memory overflow under high load
    private val jobQueue = LinkedBlockingQueue<ConversionJob>(1000)
    private val jobRegistry = ConcurrentHashMap<UUID, ConversionJob>()

    // Thread pool for parallel job processing
    private val executorService: ExecutorService = Executors.newFixedThreadPool(
        config.concurrentJobs,
        { runnable ->
            Thread(runnable).apply {
                name = "pdf-converter-worker-${Thread.currentThread().id}"
                isDaemon = true
            }
        }
    )

    init {
        // Start multiple background processor threads
        startQueueProcessors()
        logger.info { "Queue service initialized with ${config.concurrentJobs} worker threads" }
    }

    /**
     * Add a job to the queue
     */
    fun enqueue(job: ConversionJob) {
        val added = jobQueue.offer(job)
        if (added) {
            jobRegistry[job.jobId] = job
            logger.info { "Job ${job.jobId} added to queue. Queue size: ${jobQueue.size}" }
        } else {
            logger.error { "Queue is full! Job ${job.jobId} rejected. Queue size: ${jobQueue.size}" }
            job.status = JobStatus.FAILED
            job.result = com.yourcompany.pdfconverter.model.ConversionResult.Error(
                job.jobId,
                "Queue is full. Please try again later."
            )
            jobRegistry[job.jobId] = job
        }
    }

    /**
     * Get job status
     */
    fun getJobStatus(jobId: UUID): ConversionJob? {
        return jobRegistry[jobId]
    }

    /**
     * Get all jobs
     */
    fun getAllJobs(): List<ConversionJob> {
        return jobRegistry.values.toList()
    }

    /**
     * Get queue size
     */
    fun getQueueSize(): Int = jobQueue.size

    /**
     * Start multiple background queue processor threads
     */
    private fun startQueueProcessors() {
        repeat(config.concurrentJobs) { workerIndex ->
            executorService.submit {
                logger.info { "Queue processor worker-$workerIndex started" }
                while (!Thread.currentThread().isInterrupted) {
                    try {
                        val job = jobQueue.take() // Blocking call
                        processJob(job)
                    } catch (e: InterruptedException) {
                        logger.info { "Queue processor worker-$workerIndex interrupted" }
                        Thread.currentThread().interrupt()
                        break
                    } catch (e: Exception) {
                        logger.error(e) { "Error processing job in worker-$workerIndex: ${e.message}" }
                    }
                }
                logger.info { "Queue processor worker-$workerIndex stopped" }
            }
        }
    }

    /**
     * Gracefully shutdown the thread pool when application stops
     */
    @PreDestroy
    fun shutdown() {
        logger.info { "Shutting down queue service..." }
        executorService.shutdown()
        try {
            if (!executorService.awaitTermination(60, TimeUnit.SECONDS)) {
                logger.warn { "Executor did not terminate in time, forcing shutdown" }
                executorService.shutdownNow()
            }
        } catch (e: InterruptedException) {
            logger.error(e) { "Shutdown interrupted" }
            executorService.shutdownNow()
            Thread.currentThread().interrupt()
        }
        logger.info { "Queue service shut down complete" }
    }

    /**
     * Process a single job
     */
    private fun processJob(job: ConversionJob) {
        try {
            logger.info { "Processing job ${job.jobId}" }

            job.status = JobStatus.PROCESSING
            job.startedAt = java.time.Instant.now()
            updateJobInRegistry(job)

            // Use batch processing service to process the job
            val result = batchProcessingService.processBatched(job.request)

            job.result = result
            job.status = when (result) {
                is com.yourcompany.pdfconverter.model.ConversionResult.Success -> JobStatus.COMPLETED
                is com.yourcompany.pdfconverter.model.ConversionResult.Error -> JobStatus.FAILED
                else -> JobStatus.PROCESSING
            }
            job.completedAt = java.time.Instant.now()
            job.progress = 100

            updateJobInRegistry(job)

            logger.info { "Job ${job.jobId} completed with status: ${job.status}" }

        } catch (e: Exception) {
            logger.error(e) { "Job ${job.jobId} failed: ${e.message}" }
            job.status = JobStatus.FAILED
            job.result = com.yourcompany.pdfconverter.model.ConversionResult.Error(
                job.jobId,
                "Job processing failed: ${e.message}",
                e
            )
            job.completedAt = java.time.Instant.now()
            updateJobInRegistry(job)
        }
    }

    /**
     * Update job in registry with atomic operation (for thread safety)
     * Uses compute() to ensure atomic read-modify-write
     */
    private fun updateJobInRegistry(job: ConversionJob) {
        jobRegistry.compute(job.jobId) { _, _ -> job.copy() }
    }
}
