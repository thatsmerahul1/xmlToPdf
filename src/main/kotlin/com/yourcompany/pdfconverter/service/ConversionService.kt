package com.yourcompany.pdfconverter.service

import com.yourcompany.pdfconverter.config.ConverterConfig
import com.yourcompany.pdfconverter.converter.PdfConverter
import com.yourcompany.pdfconverter.model.*
import com.yourcompany.pdfconverter.validator.FileValidator
import mu.KotlinLogging
import org.springframework.stereotype.Service
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.*
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

private val logger = KotlinLogging.logger {}

/**
 * Main service for coordinating PDF conversions
 */
@Service
class ConversionService(
    private val converters: List<PdfConverter>,
    private val queueService: QueueService,
    private val config: ConverterConfig
) {

    /**
     * Convert a file to PDF
     */
    fun convertToPdf(request: ConversionRequest): ConversionResult {
        logger.info { "Processing conversion request: ${request.inputPath}" }

        try {
            // Validate file existence
            if (!Files.exists(request.inputPath)) {
                return ConversionResult.Error(
                    UUID.randomUUID(),
                    "Input file not found: ${request.inputPath}"
                )
            }

            // Comprehensive file validation (magic bytes, corruption, etc.)
            val validationError = FileValidator.validate(request.inputPath)
            if (validationError != null) {
                return ConversionResult.Error(
                    UUID.randomUUID(),
                    validationError.userMessage
                )
            }

            // Determine output path
            val outputPath = request.outputPath ?: generateOutputPath(request.inputPath)

            // Ensure output directory exists
            Files.createDirectories(outputPath.parent)

            // Select appropriate converter
            val converter = selectConverter(request.inputPath, request.fileType)
                ?: return ConversionResult.Error(
                    UUID.randomUUID(),
                    "No converter found for file type: ${request.inputPath.extension}"
                )

            // Perform conversion
            return converter.convert(request.inputPath, outputPath, request.options)

        } catch (e: Exception) {
            logger.error(e) { "Conversion failed: ${e.message}" }
            return ConversionResult.Error(
                UUID.randomUUID(),
                "Conversion failed: ${e.message}",
                e
            )
        }
    }

    /**
     * Convert a file asynchronously (queued processing)
     */
    fun convertToPdfAsync(request: ConversionRequest): UUID {
        val job = ConversionJob(request = request)
        queueService.enqueue(job)
        logger.info { "Queued conversion job: ${job.jobId}" }
        return job.jobId
    }

    /**
     * Get status of a conversion job
     */
    fun getJobStatus(jobId: UUID): ConversionJob? {
        return queueService.getJobStatus(jobId)
    }

    /**
     * Get current queue size for health monitoring
     */
    fun getQueueSize(): Int {
        return queueService.getQueueSize()
    }

    /**
     * Select appropriate converter based on file type
     */
    private fun selectConverter(filePath: Path, fileType: FileType): PdfConverter? {
        return when (fileType) {
            FileType.AUTO -> converters.firstOrNull { it.supports(filePath) }
            FileType.XML -> converters.firstOrNull { it.javaClass.simpleName.contains("Xml") }
            FileType.TEXT -> converters.firstOrNull { it.javaClass.simpleName.contains("Text") }
            FileType.TIFF -> converters.firstOrNull { it.javaClass.simpleName.contains("Tiff") }
        }
    }

    /**
     * Generate output path for converted PDF
     */
    private fun generateOutputPath(inputPath: Path): Path {
        val outputDir = Paths.get(config.outputDirectory)
        val fileName = "${inputPath.nameWithoutExtension}.pdf"
        return outputDir.resolve(fileName)
    }
}
