package com.yourcompany.pdfconverter.model

/**
 * Represents a parsed CDA (Clinical Document Architecture) document
 */
data class CdaDocument(
    val title: String,
    val effectiveTime: String,
    val patient: PatientInfo,
    val author: AuthorInfo,
    val organization: OrganizationInfo,
    val sections: List<CdaSection>
)

/**
 * Patient demographic information
 */
data class PatientInfo(
    val name: String,
    val mrn: String,
    val birthDate: String,
    val gender: String,
    val address: String,
    val phone: String? = null,
    val email: String? = null
)

/**
 * Document author information
 */
data class AuthorInfo(
    val name: String?,
    val organization: String,
    val time: String
)

/**
 * Organization information
 */
data class OrganizationInfo(
    val name: String,
    val address: String,
    val phone: String
)

/**
 * Represents a section within a CDA document
 */
data class CdaSection(
    val title: String,
    val code: String,
    val displayName: String,
    val content: String,
    val entries: List<Map<String, Any>> = emptyList()
)
