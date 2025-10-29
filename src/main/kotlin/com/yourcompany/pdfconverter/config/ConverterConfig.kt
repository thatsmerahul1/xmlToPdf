package com.yourcompany.pdfconverter.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Configuration properties for PDF converter
 */
@ConfigurationProperties(prefix = "pdf.converter")
data class ConverterConfig(
    var batchSize: Int = 15,
    var priorityPages: Int = 1,
    var outputDirectory: String = "./samples/output",
    var tempDirectory: String = "./samples/temp",
    var pdfaCompliance: Boolean = true,
    var pdfaVersion: String = "2b",
    var compressionEnabled: Boolean = false,
    var compressionQuality: Double = 0.85,
    var searchableText: Boolean = true,
    var maxHeapSize: Int = 2048,
    var concurrentJobs: Int = 5,
    var timeoutSeconds: Int = 300,
    var xslStylesheetPath: String = "classpath:xsl/CDA.xsl",
    var unicodeFontEnabled: Boolean = true,
    var unicodeFontPath: String = "classpath:fonts/NotoSans-Regular.ttf",
    var embedFonts: Boolean = true,
    var text: TextConfig = TextConfig(),
    var tiff: TiffConfig = TiffConfig()
)

data class TextConfig(
    var fontSize: Int = 11,
    var lineSpacing: Double = 1.5,
    var pageMargin: Int = 72,
    var fontFamily: String = "Helvetica",
    var fallbackFonts: List<String> = listOf("Helvetica", "Courier"),  // Fallback fonts if Unicode fails
    var autoFallbackEnabled: Boolean = true  // Automatically fall back on unsupported characters
)

data class TiffConfig(
    var imageQuality: Double = 0.9,
    var scaleToFit: Boolean = true,
    var preserveAspectRatio: Boolean = true
)
