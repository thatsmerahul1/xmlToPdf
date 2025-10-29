package com.yourcompany.pdfconverter.model

/**
 * Standardized error codes for API responses
 * Provides structured error handling and client retry logic
 */
enum class ErrorCode(
    val code: String,
    val httpStatus: Int,
    val retryable: Boolean,
    val userMessage: String
) {
    // File-related errors (4xx - Client errors)
    FILE_NOT_FOUND("FILE_NOT_FOUND", 404, false, "The requested file was not found"),
    FILE_TOO_LARGE("FILE_TOO_LARGE", 413, false, "File size exceeds the maximum allowed limit"),
    INVALID_FILE_TYPE("INVALID_FILE_TYPE", 400, false, "File type is not supported for conversion"),
    INVALID_FILE_FORMAT("INVALID_FILE_FORMAT", 400, false, "File format is corrupted or invalid"),
    EMPTY_FILE("EMPTY_FILE", 400, false, "File is empty or has zero bytes"),

    // Conversion errors (4xx - Client errors)
    CONVERSION_FAILED("CONVERSION_FAILED", 422, false, "Failed to convert file to PDF"),
    INVALID_XML_STRUCTURE("INVALID_XML_STRUCTURE", 422, false, "XML structure is invalid"),
    INVALID_TIFF_FORMAT("INVALID_TIFF_FORMAT", 422, false, "TIFF image format is invalid or corrupted"),
    TEXT_ENCODING_ERROR("TEXT_ENCODING_ERROR", 422, false, "Text file encoding is not supported"),

    // Resource/Capacity errors (5xx - Server errors, retryable)
    QUEUE_FULL("QUEUE_FULL", 503, true, "Conversion queue is full, please try again later"),
    RESOURCE_EXHAUSTED("RESOURCE_EXHAUSTED", 503, true, "Server resources temporarily unavailable"),
    TIMEOUT("TIMEOUT", 504, true, "Conversion operation timed out"),

    // Security errors (4xx - Client errors)
    RATE_LIMIT_EXCEEDED("RATE_LIMIT_EXCEEDED", 429, true, "Too many requests, please slow down"),
    XXE_ATTACK_DETECTED("XXE_ATTACK_DETECTED", 403, false, "Potential XXE attack detected in XML"),

    // System errors (5xx - Server errors, not retryable)
    INTERNAL_ERROR("INTERNAL_ERROR", 500, false, "An internal server error occurred"),
    SERVICE_UNAVAILABLE("SERVICE_UNAVAILABLE", 503, true, "Service is temporarily unavailable");

    companion object {
        fun fromException(e: Exception): ErrorCode {
            return when {
                e is java.nio.file.NoSuchFileException -> FILE_NOT_FOUND
                e is java.io.IOException && e.message?.contains("corrupted") == true -> INVALID_FILE_FORMAT
                e is javax.xml.transform.TransformerException -> INVALID_XML_STRUCTURE
                e.message?.contains("timeout", ignoreCase = true) == true -> TIMEOUT
                else -> INTERNAL_ERROR
            }
        }
    }
}

/**
 * Structured API error response
 */
data class ApiError(
    val error: String,          // Error code (e.g., "FILE_TOO_LARGE")
    val message: String,         // Human-readable message
    val retryable: Boolean,      // Can client retry this request?
    val details: Map<String, Any>? = null,  // Additional context
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        fun from(errorCode: ErrorCode, details: Map<String, Any>? = null): ApiError {
            return ApiError(
                error = errorCode.code,
                message = errorCode.userMessage,
                retryable = errorCode.retryable,
                details = details
            )
        }

        fun from(errorCode: ErrorCode, additionalMessage: String): ApiError {
            return ApiError(
                error = errorCode.code,
                message = "${errorCode.userMessage}: $additionalMessage",
                retryable = errorCode.retryable
            )
        }
    }
}
