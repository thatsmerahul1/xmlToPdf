package com.yourcompany.pdfconverter.converter

import com.yourcompany.pdfconverter.model.ConversionOptions
import com.yourcompany.pdfconverter.model.ConversionResult
import java.nio.file.Path

/**
 * Interface for converting various file formats to PDF
 */
interface PdfConverter {

    /**
     * Convert a file to PDF
     *
     * @param inputPath Path to the input file
     * @param outputPath Path where the PDF should be saved
     * @param options Conversion options
     * @return Result of the conversion
     */
    fun convert(
        inputPath: Path,
        outputPath: Path,
        options: ConversionOptions
    ): ConversionResult

    /**
     * Check if this converter supports the given file type
     *
     * @param filePath Path to the file
     * @return true if supported, false otherwise
     */
    fun supports(filePath: Path): Boolean
}
