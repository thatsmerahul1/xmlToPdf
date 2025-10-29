package com.yourcompany.pdfconverter.controller

import com.yourcompany.pdfconverter.model.*
import com.yourcompany.pdfconverter.service.ConversionService
import mu.KotlinLogging
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.util.*

private val logger = KotlinLogging.logger {}

/**
 * Maximum file size allowed for uploads (50MB)
 */
private const val MAX_FILE_SIZE_BYTES = 50L * 1024 * 1024

/**
 * REST API controller for PDF conversion operations
 */
@RestController
@RequestMapping("/api/convert")
class ConversionController(
    private val conversionService: ConversionService
) {

    /**
     * Convert uploaded file to PDF
     */
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun convertFile(
        @RequestParam("file") file: MultipartFile,
        @RequestParam("compress", required = false, defaultValue = "false") compress: Boolean,
        @RequestParam("async", required = false, defaultValue = "false") async: Boolean
    ): ResponseEntity<Any> {
        var tempDir: java.nio.file.Path? = null

        return try {
            logger.info { "Received conversion request: ${file.originalFilename}" }

            // Validate file size
            if (file.size > MAX_FILE_SIZE_BYTES) {
                val error = ApiError.from(
                    ErrorCode.FILE_TOO_LARGE,
                    details = mapOf(
                        "fileSize" to file.size,
                        "maxSize" to MAX_FILE_SIZE_BYTES,
                        "fileName" to (file.originalFilename ?: "unknown")
                    )
                )
                return ResponseEntity.status(ErrorCode.FILE_TOO_LARGE.httpStatus).body(error)
            }

            // Validate empty file
            if (file.size == 0L) {
                val error = ApiError.from(ErrorCode.EMPTY_FILE)
                return ResponseEntity.status(ErrorCode.EMPTY_FILE.httpStatus).body(error)
            }

            // Validate file type
            val originalFilename = file.originalFilename ?: "input"
            val allowedExtensions = listOf("xml", "txt", "text", "tiff", "tif", "log", "md")
            val fileExtension = originalFilename.substringAfterLast(".", "").lowercase()

            if (fileExtension !in allowedExtensions) {
                val error = ApiError.from(
                    ErrorCode.INVALID_FILE_TYPE,
                    details = mapOf(
                        "extension" to fileExtension,
                        "allowedExtensions" to allowedExtensions,
                        "fileName" to originalFilename
                    )
                )
                return ResponseEntity.status(ErrorCode.INVALID_FILE_TYPE.httpStatus).body(error)
            }

            // Sanitize filename to prevent path traversal
            val safeFilename = originalFilename
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(255) // Limit filename length

            // Save uploaded file temporarily
            tempDir = Files.createTempDirectory("pdf-converter")
            val inputPath = tempDir.resolve(safeFilename)
            file.transferTo(inputPath.toFile())

            val options = ConversionOptions(compress = compress)
            val request = ConversionRequest(
                inputPath = inputPath,
                options = options
            )

            if (async) {
                // Asynchronous processing
                val jobId = conversionService.convertToPdfAsync(request)

                ResponseEntity.accepted().body(
                    mapOf(
                        "jobId" to jobId.toString(),
                        "status" to "QUEUED",
                        "message" to "Conversion job queued successfully"
                    )
                )
            } else {
                // Synchronous processing
                when (val result = conversionService.convertToPdf(request)) {
                    is ConversionResult.Success -> {
                        val pdfBytes = Files.readAllBytes(result.outputPath)

                        ResponseEntity.ok()
                            .header(
                                HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"${file.originalFilename?.replace(Regex("\\.[^.]+$"), ".pdf")}\""
                            )
                            .contentType(MediaType.APPLICATION_PDF)
                            .body(pdfBytes)
                    }

                    is ConversionResult.Error -> {
                        ResponseEntity.badRequest().body(
                            mapOf(
                                "error" to result.message,
                                "jobId" to result.jobId.toString()
                            )
                        )
                    }

                    else -> {
                        ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                            mapOf("error" to "Unexpected result type")
                        )
                    }
                }
            }

        } catch (e: Exception) {
            logger.error(e) { "Conversion request failed: ${e.message}" }
            val errorCode = ErrorCode.fromException(e)
            val error = ApiError.from(errorCode, e.message ?: "Unknown error")
            ResponseEntity.status(errorCode.httpStatus).body(error)
        } finally {
            // CRITICAL: Always cleanup temp directory, even on failure
            tempDir?.let { dir ->
                try {
                    dir.toFile().deleteRecursively()
                    logger.debug { "Cleaned up temp directory: $dir" }
                } catch (e: Exception) {
                    logger.warn(e) { "Failed to cleanup temp directory: $dir" }
                }
            }
        }
    }

    /**
     * Get status of a conversion job
     */
    @GetMapping("/{jobId}/status")
    fun getJobStatus(@PathVariable jobId: String): ResponseEntity<Any> {
        return try {
            val uuid = UUID.fromString(jobId)
            val job = conversionService.getJobStatus(uuid)

            if (job == null) {
                ResponseEntity.notFound().build()
            } else {
                val response = mutableMapOf<String, Any>(
                    "jobId" to job.jobId.toString(),
                    "status" to job.status.name,
                    "progress" to job.progress,
                    "createdAt" to job.createdAt.toString()
                )

                job.startedAt?.let { response["startedAt"] = it.toString() }
                job.completedAt?.let { response["completedAt"] = it.toString() }

                when (val result = job.result) {
                    is ConversionResult.Success -> {
                        response["outputFile"] = "/api/convert/$jobId/download"
                        response["metrics"] = result.metrics.toMap()
                    }

                    is ConversionResult.Error -> {
                        response["error"] = result.message
                    }

                    else -> {}
                }

                ResponseEntity.ok(response)
            }

        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().body(mapOf("error" to "Invalid job ID format"))
        }
    }

    /**
     * Download converted PDF
     */
    @GetMapping("/{jobId}/download")
    fun downloadPdf(@PathVariable jobId: String): ResponseEntity<Resource> {
        return try {
            val uuid = UUID.fromString(jobId)
            val job = conversionService.getJobStatus(uuid)

            if (job == null) {
                ResponseEntity.notFound().build()
            } else {
                when (val result = job.result) {
                    is ConversionResult.Success -> {
                        val resource = FileSystemResource(result.outputPath.toFile())

                        ResponseEntity.ok()
                            .header(
                                HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"${result.outputPath.fileName}\""
                            )
                            .contentType(MediaType.APPLICATION_PDF)
                            .body(resource)
                    }

                    else -> {
                        ResponseEntity.status(HttpStatus.NOT_FOUND).build()
                    }
                }
            }

        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        }
    }

    /**
     * Health check endpoint with detailed status
     */
    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, Any>> {
        // Get queue statistics from service
        val queueSize = conversionService.getQueueSize()
        val isHealthy = queueSize < 900  // Warning threshold at 90% capacity

        val healthStatus = mapOf<String, Any>(
            "status" to if (isHealthy) "UP" else "DEGRADED",
            "service" to "PDF Converter",
            "version" to "1.0.0-PRODUCTION",
            "queueSize" to queueSize,
            "queueCapacity" to 1000,
            "queueUsagePercent" to (queueSize * 100 / 1000),
            "timestamp" to System.currentTimeMillis()
        )

        return if (isHealthy) {
            ResponseEntity.ok(healthStatus)
        } else {
            ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(healthStatus)
        }
    }
}
