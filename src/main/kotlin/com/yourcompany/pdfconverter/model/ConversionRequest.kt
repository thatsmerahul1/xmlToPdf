package com.yourcompany.pdfconverter.model

import java.nio.file.Path

/**
 * Represents a request to convert a file to PDF
 */
data class ConversionRequest(
    val inputPath: Path,
    val outputPath: Path? = null,
    val fileType: FileType = FileType.AUTO,
    val options: ConversionOptions = ConversionOptions()
)

/**
 * Type of input file
 */
enum class FileType {
    AUTO,   // Auto-detect from extension
    XML,    // CDA XML document
    TEXT,   // Plain text file
    TIFF    // TIFF image file
}

/**
 * Options for PDF conversion
 */
data class ConversionOptions(
    val compress: Boolean = false,
    val compressionQuality: Float = 0.85f,
    val pdfaCompliance: Boolean = true,
    val pdfaVersion: String = "2b",
    val searchableText: Boolean = true,
    val embedFonts: Boolean = true,
    val batchSize: Int = 15,
    val priorityPages: Int = 1,
    val allowExternalEntities: Boolean = false,  // Security: Disable XXE by default
    val customFontPath: String? = null,  // Optional: Custom TrueType font path for text conversion
    val fontFallbackEnabled: Boolean = true  // Enable automatic fallback to Helvetica if Unicode font fails
)
