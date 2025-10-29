package com.yourcompany.pdfconverter.service

import com.yourcompany.pdfconverter.config.ConverterConfig
import com.yourcompany.pdfconverter.converter.PdfConverter
import com.yourcompany.pdfconverter.model.ConversionRequest
import com.yourcompany.pdfconverter.model.ConversionResult
import mu.KotlinLogging
import org.springframework.stereotype.Service
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

private val logger = KotlinLogging.logger {}

/**
 * Service for batch processing PDF conversions
 * Implements priority first-page generation strategy
 */
@Service
class BatchProcessingService(
    private val converters: List<PdfConverter>,
    private val config: ConverterConfig
) {

    /**
     * Process conversion with batch strategy
     * For POC: Generate complete PDF at once, but structured for future batching
     */
    fun processBatched(request: ConversionRequest): ConversionResult {
        logger.info { "Processing batched conversion: ${request.inputPath}" }

        try {
            // Validate input
            if (!Files.exists(request.inputPath)) {
                return ConversionResult.Error(
                    java.util.UUID.randomUUID(),
                    "Input file not found: ${request.inputPath}"
                )
            }

            // Determine output path
            val outputPath = request.outputPath ?: generateOutputPath(request.inputPath)

            // Ensure output directory exists
            Files.createDirectories(outputPath.parent)

            // Select appropriate converter
            val converter = selectConverter(request.inputPath, request.fileType)
                ?: return ConversionResult.Error(
                    java.util.UUID.randomUUID(),
                    "No converter found for file type: ${request.inputPath.extension}"
                )

            // TODO: For future enhancement - implement true batch processing
            // 1. Generate first page/priority content
            // 2. Save partial PDF
            // 3. Process remaining content in batches
            // 4. Merge batches into final PDF
            // For POC: Process everything at once

            logger.debug { "Converting entire file (batch size would be: ${config.batchSize})" }

            return converter.convert(request.inputPath, outputPath, request.options)

        } catch (e: Exception) {
            logger.error(e) { "Batch processing failed: ${e.message}" }
            return ConversionResult.Error(
                java.util.UUID.randomUUID(),
                "Batch processing failed: ${e.message}",
                e
            )
        }
    }

    /**
     * Select appropriate converter based on file type
     */
    private fun selectConverter(filePath: Path, fileType: com.yourcompany.pdfconverter.model.FileType): PdfConverter? {
        return when (fileType) {
            com.yourcompany.pdfconverter.model.FileType.AUTO -> converters.firstOrNull { it.supports(filePath) }
            com.yourcompany.pdfconverter.model.FileType.XML -> converters.firstOrNull {
                it.javaClass.simpleName.contains("Xml")
            }
            com.yourcompany.pdfconverter.model.FileType.TEXT -> converters.firstOrNull {
                it.javaClass.simpleName.contains("Text")
            }
            com.yourcompany.pdfconverter.model.FileType.TIFF -> converters.firstOrNull {
                it.javaClass.simpleName.contains("Tiff")
            }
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
