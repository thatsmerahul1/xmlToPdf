package com.yourcompany.pdfconverter.validator

import com.yourcompany.pdfconverter.model.ErrorCode
import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.fileSize

private val logger = KotlinLogging.logger {}

/**
 * Validates input files for PDF conversion
 * Handles edge cases like corrupted files, empty files, etc.
 */
class FileValidator {

    companion object {
        // Constants
        private const val MIN_FILE_SIZE = 1L  // At least 1 byte
        private const val MAX_FILE_SIZE = 50L * 1024 * 1024  // 50MB

        // Magic bytes for file type validation
        private val XML_SIGNATURES = listOf(
            byteArrayOf(0x3C, 0x3F, 0x78, 0x6D, 0x6C),  // <?xml
            byteArrayOf(0x3C, 0x21, 0x44, 0x4F, 0x43)   // <!DOC
        )

        private val TIFF_SIGNATURES = listOf(
            byteArrayOf(0x49, 0x49, 0x2A, 0x00),  // Little-endian TIFF
            byteArrayOf(0x4D, 0x4D, 0x00, 0x2A)   // Big-endian TIFF
        )

        /**
         * Comprehensive file validation
         * Returns ErrorCode if validation fails, null if valid
         */
        fun validate(filePath: Path): ErrorCode? {
            // Check if file exists
            if (!Files.exists(filePath)) {
                return ErrorCode.FILE_NOT_FOUND
            }

            // Check file size
            val fileSize = try {
                filePath.fileSize()
            } catch (e: Exception) {
                logger.error(e) { "Failed to get file size: ${e.message}" }
                return ErrorCode.INVALID_FILE_FORMAT
            }

            if (fileSize < MIN_FILE_SIZE) {
                return ErrorCode.EMPTY_FILE
            }

            if (fileSize > MAX_FILE_SIZE) {
                return ErrorCode.FILE_TOO_LARGE
            }

            // Validate file format based on extension
            val extension = filePath.extension.lowercase()
            return when (extension) {
                "xml" -> validateXml(filePath)
                "tiff", "tif" -> validateTiff(filePath)
                "txt", "text", "log", "md" -> validateText(filePath)
                else -> ErrorCode.INVALID_FILE_TYPE
            }
        }

        /**
         * Validate XML file structure
         */
        private fun validateXml(filePath: Path): ErrorCode? {
            return try {
                val header = readFileHeader(filePath, 512)

                // Check for XML magic bytes
                val hasXmlSignature = XML_SIGNATURES.any { signature ->
                    header.take(signature.size).toByteArray().contentEquals(signature)
                }

                if (!hasXmlSignature) {
                    logger.warn { "File does not start with XML signature: $filePath" }
                    return ErrorCode.INVALID_XML_STRUCTURE
                }

                null  // Valid
            } catch (e: Exception) {
                logger.error(e) { "XML validation failed: ${e.message}" }
                ErrorCode.INVALID_XML_STRUCTURE
            }
        }

        /**
         * Validate TIFF file structure
         */
        private fun validateTiff(filePath: Path): ErrorCode? {
            return try {
                val header = readFileHeader(filePath, 4)

                // Check for TIFF magic bytes
                val hasTiffSignature = TIFF_SIGNATURES.any { signature ->
                    header.toByteArray().contentEquals(signature)
                }

                if (!hasTiffSignature) {
                    logger.warn { "File does not have valid TIFF header: $filePath" }
                    return ErrorCode.INVALID_TIFF_FORMAT
                }

                null  // Valid
            } catch (e: Exception) {
                logger.error(e) { "TIFF validation failed: ${e.message}" }
                ErrorCode.INVALID_TIFF_FORMAT
            }
        }

        /**
         * Validate text file encoding
         */
        private fun validateText(filePath: Path): ErrorCode? {
            return try {
                // Try to read first few bytes to check encoding
                val bytes = readFileHeader(filePath, 512)

                // Check for UTF-8 BOM (optional)
                val hasUtf8Bom = bytes.size >= 3 &&
                    bytes[0] == 0xEF.toByte() &&
                    bytes[1] == 0xBB.toByte() &&
                    bytes[2] == 0xBF.toByte()

                // Try to decode as UTF-8
                try {
                    String(bytes.toByteArray(), Charsets.UTF_8)
                } catch (e: Exception) {
                    logger.warn { "Text file may not be UTF-8 encoded: $filePath" }
                    return ErrorCode.TEXT_ENCODING_ERROR
                }

                null  // Valid
            } catch (e: Exception) {
                logger.error(e) { "Text validation failed: ${e.message}" }
                ErrorCode.TEXT_ENCODING_ERROR
            }
        }

        /**
         * Read file header bytes
         */
        private fun readFileHeader(filePath: Path, maxBytes: Int): List<Byte> {
            return Files.newInputStream(filePath).use { input ->
                val buffer = ByteArray(maxBytes)
                val bytesRead = input.read(buffer)
                if (bytesRead > 0) {
                    buffer.take(bytesRead)
                } else {
                    emptyList()
                }
            }
        }

        /**
         * Check if file is likely corrupted
         */
        fun isCorrupted(filePath: Path): Boolean {
            return validate(filePath) != null
        }
    }
}
