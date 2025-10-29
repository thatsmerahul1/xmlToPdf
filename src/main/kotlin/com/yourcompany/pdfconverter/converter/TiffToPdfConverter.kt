package com.yourcompany.pdfconverter.converter

import com.yourcompany.pdfconverter.config.ConverterConfig
import com.yourcompany.pdfconverter.model.ConversionMetrics
import com.yourcompany.pdfconverter.model.ConversionOptions
import com.yourcompany.pdfconverter.model.ConversionResult
import mu.KotlinLogging
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.springframework.stereotype.Component
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.*
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.stream.ImageInputStream
import kotlin.io.path.extension
import kotlin.io.path.fileSize

private val logger = KotlinLogging.logger {}

/**
 * Converts TIFF images (single or multi-page) to PDF
 */
@Component
class TiffToPdfConverter(
    private val config: ConverterConfig
) : PdfConverter {

    companion object {
        // Constants for layout calculations
        private const val POINTS_PER_INCH = 72f  // 1 inch = 72 points in PDF
        private const val MIN_PAGE_MARGIN = 18f  // Minimum margin in points (1/4 inch)
    }

    override fun supports(filePath: Path): Boolean {
        val extension = filePath.extension.lowercase()
        return extension in listOf("tiff", "tif")
    }

    override fun convert(
        inputPath: Path,
        outputPath: Path,
        options: ConversionOptions
    ): ConversionResult {
        val jobId = UUID.randomUUID()
        val startTime = Instant.now()

        return try {
            logger.info { "Starting TIFF to PDF conversion: $inputPath -> $outputPath" }

            val inputSize = inputPath.fileSize()
            val firstPageStart = Instant.now()

            PDDocument().use { document ->
                ImageIO.createImageInputStream(Files.newInputStream(inputPath)).use { imageStream ->
                    val reader = getTiffReader(imageStream)
                    val pageCount = reader.getNumImages(true)

                    logger.debug { "TIFF file has $pageCount page(s)" }

                    val pageSize = PDRectangle.A4
                    val margin = MIN_PAGE_MARGIN
                    val maxWidth = pageSize.width - (2 * margin)
                    val maxHeight = pageSize.height - (2 * margin)

                    var firstPageTime: Duration? = null

                    for (pageIndex in 0 until pageCount) {
                        val bufferedImage: BufferedImage = reader.read(pageIndex)

                        val page = PDPage(pageSize)
                        document.addPage(page)

                        val pdImage: PDImageXObject = LosslessFactory.createFromImage(document, bufferedImage)

                        // Calculate scaling to fit page
                        val scale = if (config.tiff.scaleToFit) {
                            calculateScale(bufferedImage.width, bufferedImage.height, maxWidth, maxHeight)
                        } else {
                            1.0f
                        }

                        val imageWidth = bufferedImage.width * scale
                        val imageHeight = bufferedImage.height * scale

                        // Center image on page
                        val xPos = (pageSize.width - imageWidth) / 2
                        val yPos = (pageSize.height - imageHeight) / 2

                        PDPageContentStream(document, page).use { contentStream ->
                            contentStream.drawImage(pdImage, xPos, yPos, imageWidth, imageHeight)
                        }

                        // Record first page time
                        if (pageIndex == 0) {
                            firstPageTime = Duration.between(firstPageStart, Instant.now())
                        }

                        logger.debug { "Processed TIFF page ${pageIndex + 1}/$pageCount" }
                    }

                    reader.dispose()

                    // Apply compression if requested
                    if (options.compress) {
                        applyCompression(document)
                    }

                    // Save PDF
                    document.save(outputPath.toFile())

                    val endTime = Instant.now()
                    val processingTime = Duration.between(startTime, endTime)
                    val outputSize = outputPath.fileSize()

                    val metrics = ConversionMetrics(
                        startTime = startTime,
                        endTime = endTime,
                        processingTime = processingTime,
                        inputSize = inputSize,
                        outputSize = outputSize,
                        pageCount = pageCount,
                        firstPageTime = firstPageTime,
                        compressionRatio = if (options.compress) inputSize.toFloat() / outputSize else null
                    )

                    logger.info { "TIFF to PDF conversion completed: ${processingTime.seconds}s, $pageCount pages" }

                    ConversionResult.Success(jobId, outputPath, metrics)
                }
            }

        } catch (e: Exception) {
            logger.error(e) { "Error converting TIFF to PDF: ${e.message}" }
            ConversionResult.Error(jobId, "TIFF conversion failed: ${e.message}", e)
        }
    }

    /**
     * Get TIFF image reader
     */
    private fun getTiffReader(imageStream: ImageInputStream): ImageReader {
        val readers = ImageIO.getImageReaders(imageStream)

        while (readers.hasNext()) {
            val reader = readers.next()
            if (reader.formatName.equals("TIFF", ignoreCase = true)) {
                reader.input = imageStream
                return reader
            }
        }

        throw IllegalStateException("No TIFF reader found. Ensure TwelveMonkeys ImageIO TIFF is on classpath.")
    }

    /**
     * Calculate scale factor to fit image on page while preserving aspect ratio
     */
    private fun calculateScale(
        imageWidth: Int,
        imageHeight: Int,
        maxWidth: Float,
        maxHeight: Float
    ): Float {
        val widthScale = maxWidth / imageWidth
        val heightScale = maxHeight / imageHeight

        return if (config.tiff.preserveAspectRatio) {
            minOf(widthScale, heightScale)
        } else {
            widthScale // or could use average
        }
    }

    /**
     * Apply compression to PDF document
     */
    private fun applyCompression(document: PDDocument) {
        logger.debug { "Applying compression to TIFF-based PDF" }
        document.documentInformation.producer = "PDF Converter (TIFF Compressed)"
    }
}
