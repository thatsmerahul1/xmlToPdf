package com.yourcompany.pdfconverter.config

import jakarta.annotation.PostConstruct
import mu.KotlinLogging
import org.springframework.context.annotation.Configuration
import javax.imageio.ImageIO

private val logger = KotlinLogging.logger {}

/**
 * Configuration for ImageIO plugins
 * Ensures TwelveMonkeys TIFF reader is properly registered
 */
@Configuration
class ImageIOConfiguration {

    @PostConstruct
    fun initializeImageIO() {
        logger.info { "Initializing ImageIO plugins..." }

        // Force ImageIO to scan for plugins
        ImageIO.scanForPlugins()

        // Verify TIFF reader is available
        val tiffReaders = ImageIO.getImageReadersByFormatName("TIFF")
        val hasTiffReader = tiffReaders.hasNext()

        if (hasTiffReader) {
            val readerClass = tiffReaders.next().javaClass.name
            logger.info { "TIFF reader found: $readerClass" }
        } else {
            logger.error { "No TIFF reader found! TwelveMonkeys ImageIO plugin may not be loaded correctly" }
            logger.error { "TIFF to PDF conversions will fail" }
        }

        // Log all available ImageIO readers for debugging
        val readerFormats = ImageIO.getReaderFormatNames()
        logger.debug { "Available ImageIO formats: ${readerFormats.joinToString(", ")}" }

        // Verify other formats
        val jpegReaders = ImageIO.getImageReadersByFormatName("JPEG")
        if (jpegReaders.hasNext()) {
            logger.debug { "JPEG reader available" }
        }

        val pngReaders = ImageIO.getImageReadersByFormatName("PNG")
        if (pngReaders.hasNext()) {
            logger.debug { "PNG reader available" }
        }
    }
}
