package com.example.siramapp

import com.example.siramapp.data.ExtractedMetric
import com.example.siramapp.data.LabMetricExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMetricExtractorTest {
    @Test
    fun extractsValuesFromCsvStyleRows() {
        val metrics = LabMetricExtractor.extract(
            """
            Test | Result | Unit | Reference
            Hemoglobin | 13.1 | g/dL | 12.0-17.5
            Total Leucocyte Count | 6800 | cells/uL | 4000-11000
            Triglycerides | 170 | mg/dL | <150
            """.trimIndent()
        ).byAttribute()

        assertEquals("13.1", metrics.getValue("Hemoglobin").value)
        assertEquals("6800", metrics.getValue("WBC").value)
        assertEquals("170", metrics.getValue("Triglycerides").value)
        assertEquals("High", metrics.getValue("Triglycerides").status)
    }

    @Test
    fun extractsValuesFromSplitOcrLines() {
        val metrics = LabMetricExtractor.extract(
            """
            Hemoglobin
            13.2
            g/dL
            WBC
            5200
            cells/uL
            LDL Cholesterol
            120
            mg/dL
            """.trimIndent()
        ).byAttribute()

        assertEquals("13.2", metrics.getValue("Hemoglobin").value)
        assertEquals("5200", metrics.getValue("WBC").value)
        assertEquals("120", metrics.getValue("LDL").value)
        assertEquals("High", metrics.getValue("LDL").status)
    }

    @Test
    fun doesNotTreatHbA1cAsHemoglobin() {
        val metrics = LabMetricExtractor.extract(
            """
            Glycated Hemoglobin
            6.1
            %
            """.trimIndent()
        ).byAttribute()

        assertTrue("HbA1c should be extracted", "HbA1c" in metrics)
        assertFalse("HbA1c text should not create a Hemoglobin metric", "Hemoglobin" in metrics)
        assertEquals("Fair - prediabetes range", metrics.getValue("HbA1c").status)
        assertEquals("Fair", metrics.getValue("HbA1c").resultAssessment)
    }

    @Test
    fun classifiesCorrectFairAndAnomalyResults() {
        val metrics = LabMetricExtractor.extract(
            """
            WBC | 7000 | cells/uL
            Hemoglobin | 12.4 | g/dL
            LDL | 140 | mg/dL
            """.trimIndent()
        ).byAttribute()

        assertEquals("Correct", metrics.getValue("WBC").resultAssessment)
        assertEquals("Fair", metrics.getValue("Hemoglobin").resultAssessment)
        assertEquals("Anomaly", metrics.getValue("LDL").resultAssessment)
    }

    @Test
    fun mapsNumericValuesToRequestedDisplayStatusAndAnalysis() {
        val normal = ExtractedMetric(value = "79.9")
        val goodStart = ExtractedMetric(value = "80")
        val goodEnd = ExtractedMetric(value = "99.9")
        val anomaly = ExtractedMetric(value = "100")

        listOf(normal, goodStart, goodEnd, anomaly).forEach {
            assertEquals("Correct", it.displayStatus)
        }
        assertEquals("Normal", normal.displayAnalysis)
        assertEquals("Good", goodStart.displayAnalysis)
        assertEquals("Good", goodEnd.displayAnalysis)
        assertEquals("Anomaly", anomaly.displayAnalysis)
    }

    private fun List<ExtractedMetric>.byAttribute(): Map<String, ExtractedMetric> =
        associateBy { it.attribute }
}
