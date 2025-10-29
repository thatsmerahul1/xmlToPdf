package com.yourcompany.pdfconverter.model

import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Result of a PDF conversion operation
 */
sealed class ConversionResult {
    data class Success(
        val jobId: UUID,
        val outputPath: Path,
        val metrics: ConversionMetrics
    ) : ConversionResult()

    data class Error(
        val jobId: UUID,
        val message: String,
        val cause: Throwable? = null
    ) : ConversionResult()

    data class InProgress(
        val jobId: UUID,
        val progress: Int,  // 0-100
        val status: String
    ) : ConversionResult()
}

/**
 * Metrics collected during conversion
 */
data class ConversionMetrics(
    val startTime: Instant,
    val endTime: Instant,
    val processingTime: Duration,
    val inputSize: Long,  // bytes
    val outputSize: Long,  // bytes
    val pageCount: Int,
    val firstPageTime: Duration? = null,
    val compressionRatio: Float? = null
) {
    fun toMap(): Map<String, Any> = mapOf(
        "startTime" to startTime.toString(),
        "endTime" to endTime.toString(),
        "processingTimeSeconds" to processingTime.seconds,
        "inputSizeMB" to String.format("%.2f", inputSize / 1024.0 / 1024.0),
        "outputSizeMB" to String.format("%.2f", outputSize / 1024.0 / 1024.0),
        "pageCount" to pageCount,
        "firstPageTimeMs" to (firstPageTime?.toMillis() ?: 0),
        "compressionRatio" to (compressionRatio ?: 1.0f)
    )
}

/**
 * Status of a conversion job
 */
enum class JobStatus {
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED
}

/**
 * Represents a conversion job
 */
data class ConversionJob(
    val jobId: UUID = UUID.randomUUID(),
    val request: ConversionRequest,
    var status: JobStatus = JobStatus.QUEUED,
    var progress: Int = 0,
    var result: ConversionResult? = null,
    val createdAt: Instant = Instant.now(),
    var startedAt: Instant? = null,
    var completedAt: Instant? = null
)
