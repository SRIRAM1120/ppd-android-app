package com.example.siramapp.data

import android.net.Uri
import java.util.UUID

object DocumentInputPolicy {
    const val MAX_MEGABYTES = 25
    const val MAX_BYTES = MAX_MEGABYTES * 1024L * 1024L
    const val MAX_ARCHIVE_ENTRY_BYTES = 8L * 1024L * 1024L
    const val MAX_ARCHIVE_TOTAL_BYTES = 16L * 1024L * 1024L
    val supportedExtensions = setOf(
        "pdf",
        "jpg",
        "jpeg",
        "png",
        "webp",
        "txt",
        "csv",
        "xls",
        "xlsx",
        "doc",
        "docx"
    )

    fun contentTypeFor(fileName: String): String? =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            else -> null
        }
}

data class AnalysisFailureDetails(
    val userMessage: String,
    val technicalDetails: String
)

class DocumentAnalysisException(
    val details: AnalysisFailureDetails,
    cause: Throwable
) : Exception(details.userMessage, cause)

data class ExtractedMetric(
    val attribute: String = "",
    val value: String = "",
    val unit: String = "",
    val referenceRange: String = "",
    val status: String = "",
    val classification: String = "",
    val savedStatus: String = "",
    val savedAnalysis: String = ""
) {
    val resultAssessment: String
        get() = classification.ifBlank { assessmentForStatus(status) }

    val displayStatus: String
        get() = savedStatus.ifBlank {
            if (value.toNumericValue() != null) "Correct" else "Unknown"
        }

    val displayAnalysis: String
        get() = savedAnalysis.ifBlank {
            when (val numericValue = value.toNumericValue()) {
                null -> "Normal"
                in 100.0..Double.MAX_VALUE -> "Anomaly"
                in 80.0..<100.0 -> "Good"
                else -> "Normal"
            }
        }
}

data class AnalyticsRun(
    val id: String = "",
    val userId: String = "",
    val reportType: String = "Laboratory Analysis",
    val date: String = "",
    val createdAt: Long = 0L,
    val metrics: List<ExtractedMetric> = emptyList(),
    val findings: List<String> = emptyList(),
    val recommendations: List<String> = emptyList(),
    val analysisSummary: String = "",
    val analysisError: String = "",
    val updatedAt: Long = createdAt,
    val sourcePlatform: String = "android",
    val syncStatus: String = "synced",
    val fileName: String = ""
) {
    val analyte: String
        get() = reportType

    val timestamp: Long
        get() = createdAt

    val analysisStatus: String
        get() = if (analysisError.isBlank()) "Completed" else "Failed"

    val extractedMetrics: List<ExtractedMetric>
        get() = metrics

    val aiSummary: String
        get() = analysisSummary

    val aiFindings: List<String>
        get() = findings
}

internal fun AnalyticsRun.toFirestoreAnalysisMap(): Map<String, Any> {
    val webMetrics = metrics.map(ExtractedMetric::toSharedMap)
    return mapOf(
        "userId" to userId,
        "reportType" to reportType,
        "metrics" to webMetrics.associate { metric ->
            (metric["attribute"] as String).firestoreKey() to metric
        },
        "findings" to findings,
        "recommendations" to recommendations,
        "analysisSummary" to analysisSummary,
        "fileName" to fileName,
        "createdAt" to createdAt,

        // Web-client compatibility fields. Keep these aliases until both clients
        // have migrated to the same schema.
        "analyte" to reportType,
        "extractedMetrics" to webMetrics,
        "aiSummary" to analysisSummary,
        "aiFindings" to findings,
        "timestamp" to createdAt,
        "analysisStatus" to analysisStatus
    )
}

/**
 * Schema consumed by the web app at users/{uid}/analyses/{analysisId}.
 * This intentionally keeps metrics as an array and uses summary/analysisDate.
 */
internal fun AnalyticsRun.toWebAnalysisMap(): Map<String, Any> = mapOf(
    "userId" to userId,
    "fileName" to fileName,
    "reportType" to reportType,
    "metrics" to metrics.map(ExtractedMetric::toWebMap),
    "summary" to analysisSummary,
    "findings" to findings,
    "recommendations" to recommendations,
    "status" to "Completed",
    "analysisDate" to createdAt
)

private fun ExtractedMetric.toSharedMap(): Map<String, String> = mapOf(
    "attribute" to attribute,
    "name" to attribute,
    "value" to value,
    "unit" to unit,
    "referenceRange" to referenceRange,
    "status" to displayStatus,
    "analysis" to displayAnalysis,
    "sourceStatus" to status,
    "classification" to resultAssessment
)

private fun ExtractedMetric.toWebMap(): Map<String, Any> = mapOf(
    "attribute" to attribute,
    "value" to value.firestoreNumberOrText(),
    "unit" to unit,
    "referenceRange" to referenceRange,
    "sourceStatus" to status,
    "classification" to resultAssessment,
    "finalStatus" to displayStatus
)

private fun String.firestoreNumberOrText(): Any {
    val normalized = replace(",", "").replace(Regex("[<>]"), "").trim()
    return normalized.toLongOrNull() ?: normalized.toDoubleOrNull() ?: this
}

internal fun extractedMetricFromFirestoreMap(value: Map<*, *>): ExtractedMetric? {
    val savedAnalysis = value["analysis"] as? String ?: ""
    return ExtractedMetric(
        attribute = value["name"] as? String
            ?: value["attribute"] as? String
            ?: return null,
        value = when (val storedValue = value["value"]) {
            is Number -> storedValue.toString()
            is String -> storedValue
            else -> ""
        },
        unit = value["unit"] as? String ?: "",
        referenceRange = value["referenceRange"] as? String ?: "",
        status = value["sourceStatus"] as? String
            ?: value["status"] as? String
            ?: value["finalStatus"] as? String
            ?: "",
        classification = value["classification"] as? String ?: "",
        savedStatus = if (savedAnalysis.isNotBlank()) {
            value["status"] as? String ?: ""
        } else {
            ""
        },
        savedAnalysis = savedAnalysis
    )
}

private fun String.firestoreKey(): String =
    lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifBlank { "metric" }

private fun String.toNumericValue(): Double? =
    replace(",", "")
        .replace(Regex("[<>]"), "")
        .trim()
        .toDoubleOrNull()

internal fun assessmentForStatus(status: String): String {
    val normalized = status.lowercase()
    return when {
        normalized.contains("fair") ||
            normalized.contains("borderline") ||
            normalized.contains("prediabetes") -> "Fair"

        normalized == "normal" -> "Correct"
        else -> "Anomaly"
    }
}

data class SelectedDocument(
    val uri: Uri,
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long,
    val syncId: String = UUID.randomUUID().toString()
)

data class UserProfile(
    val fullName: String = "",
    val role: String = "",
    val organization: String = "",
    val country: String = "",
    val email: String = "",
    val emailAlerts: Boolean = true
)

data class SyncedDataset(
    val id: String = "",
    val fileName: String = "",
    val contentType: String = "",
    val storagePath: String = "",
    val status: String = "",
    val updatedAt: Long = 0L
)

data class SyncedReport(
    val id: String = "",
    val analysisId: String = "",
    val reportType: String = "",
    val fileName: String = "",
    val storagePath: String = "",
    val status: String = "",
    val sourcePlatform: String = "",
    val updatedAt: Long = 0L
)

data class UsageRecord(
    val id: String = "",
    val action: String = "",
    val targetId: String = "",
    val updatedAt: Long = 0L
)
