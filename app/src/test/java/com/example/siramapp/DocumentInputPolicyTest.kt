package com.example.siramapp

import com.example.siramapp.data.DocumentInputPolicy
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.extractedMetricFromFirestoreMap
import com.example.siramapp.data.toFirestoreAnalysisMap
import com.example.siramapp.data.toWebAnalysisMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentInputPolicyTest {
    @Test
    fun supportedExtensionsMatchLocalInputs() {
        assertEquals("application/pdf", DocumentInputPolicy.contentTypeFor("report.PDF"))
        assertEquals("image/jpeg", DocumentInputPolicy.contentTypeFor("instrument.jpg"))
        assertEquals("image/jpeg", DocumentInputPolicy.contentTypeFor("instrument.JPEG"))
        assertEquals("image/png", DocumentInputPolicy.contentTypeFor("instrument.png"))
        assertEquals("image/webp", DocumentInputPolicy.contentTypeFor("instrument.webp"))
        assertEquals("text/plain", DocumentInputPolicy.contentTypeFor("notes.txt"))
        assertEquals("text/csv", DocumentInputPolicy.contentTypeFor("results.csv"))
        assertEquals("application/vnd.ms-excel", DocumentInputPolicy.contentTypeFor("results.xls"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            DocumentInputPolicy.contentTypeFor("results.xlsx")
        )
        assertEquals("application/msword", DocumentInputPolicy.contentTypeFor("report.doc"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            DocumentInputPolicy.contentTypeFor("report.docx")
        )
        assertNull(DocumentInputPolicy.contentTypeFor("archive.zip"))
    }

    @Test
    fun maximumSizeKeepsLocalProcessingBounded() {
        assertEquals(25L * 1024L * 1024L, DocumentInputPolicy.MAX_BYTES)
        assertTrue(DocumentInputPolicy.MAX_BYTES - 1 < DocumentInputPolicy.MAX_BYTES)
    }

    @Test
    fun firestoreRecordContainsAnalysisAndDisplayFileNameOnly() {
        val payload = AnalyticsRun(
            id = "local-id",
            userId = "user-1",
            reportType = "Complete Blood Count",
            metrics = listOf(
                com.example.siramapp.data.ExtractedMetric(
                    attribute = "WBC",
                    value = "7000",
                    unit = "cells/uL",
                    referenceRange = "4000-11000 cells/uL",
                    status = "Normal"
                )
            ),
            analysisSummary = "Observed values extracted from the source.",
            createdAt = 1L,
            fileName = "blood-report.pdf"
        ).toFirestoreAnalysisMap()
        val fields = payload.keys

        assertEquals(
            setOf(
                "userId",
                "reportType",
                "metrics",
                "findings",
                "recommendations",
                "analysisSummary",
                "fileName",
                "createdAt",
                "analyte",
                "extractedMetrics",
                "aiSummary",
                "aiFindings",
                "timestamp",
                "analysisStatus"
            ),
            fields
        )
        assertEquals("blood-report.pdf", payload["fileName"])
        assertEquals("Complete Blood Count", payload["analyte"])
        assertEquals("Observed values extracted from the source.", payload["aiSummary"])
        assertEquals("Completed", payload["analysisStatus"])
        assertTrue("contentType" !in fields)
        assertTrue("sizeBytes" !in fields)
        assertTrue("storagePath" !in fields)
        assertTrue("documentBytes" !in fields)
        assertTrue("documentUrl" !in fields)
        assertTrue("filePath" !in fields)
        val metrics = payload.getValue("metrics") as Map<*, *>
        val wbc = metrics["wbc"] as Map<*, *>
        assertEquals("Correct", wbc["status"])
        assertEquals("Anomaly", wbc["analysis"])
        assertEquals("Normal", wbc["sourceStatus"])
        assertEquals("Correct", wbc["classification"])
    }

    @Test
    fun firestoreMetricRoundTripPreservesVisibleAnalysis() {
        val metric = extractedMetricFromFirestoreMap(
            mapOf(
                "name" to "Glucose",
                "value" to "92",
                "unit" to "mg/dL",
                "referenceRange" to "70-99",
                "status" to "Correct",
                "analysis" to "Good",
                "sourceStatus" to "Normal",
                "classification" to "Correct"
            )
        )!!

        assertEquals("Normal", metric.status)
        assertEquals("Correct", metric.displayStatus)
        assertEquals("Good", metric.displayAnalysis)
    }

    @Test
    fun webAnalysisRecordUsesLiveNestedCollectionSchema() {
        val payload = AnalyticsRun(
            userId = "user-1",
            reportType = "Complete Blood Count",
            analysisSummary = "Summary",
            createdAt = 123L,
            fileName = "report.pdf",
            metrics = listOf(
                com.example.siramapp.data.ExtractedMetric(
                    attribute = "WBC",
                    value = "7000",
                    unit = "cells/uL"
                )
            )
        ).toWebAnalysisMap()

        assertEquals("report.pdf", payload["fileName"])
        assertEquals("Summary", payload["summary"])
        assertEquals(123L, payload["analysisDate"])
        assertTrue(payload["metrics"] is List<*>)
        assertTrue("analysisSummary" !in payload)
        assertEquals("Completed", payload["status"])
        val metric = (payload["metrics"] as List<*>).first() as Map<*, *>
        assertEquals(7000L, metric["value"])
        assertEquals(
            setOf(
                "attribute",
                "value",
                "unit",
                "referenceRange",
                "sourceStatus",
                "classification",
                "finalStatus"
            ),
            metric.keys
        )
    }

    @Test
    fun legacyFirestoreMetricStillLoads() {
        val metric = extractedMetricFromFirestoreMap(
            mapOf(
                "attribute" to "Glucose",
                "value" to "92",
                "status" to "Normal",
                "classification" to "Correct"
            )
        )!!

        assertEquals("Normal", metric.status)
        assertEquals("Correct", metric.displayStatus)
        assertEquals("Good", metric.displayAnalysis)
    }
}
