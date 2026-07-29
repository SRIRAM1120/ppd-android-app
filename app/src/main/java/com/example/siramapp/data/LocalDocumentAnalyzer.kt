package com.example.siramapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

class LocalDocumentAnalyzer {
    suspend fun analyze(
        context: Context,
        document: SelectedDocument,
        onProgress: (Int) -> Unit
    ): LocalAnalysisResult = withContext(Dispatchers.IO) {
        validateDocument(document)
        onProgress(8)

        val text = LocalTextExtractor.extract(context, document) { step ->
            onProgress(step.coerceIn(10, 58))
        }.trim()

        require(text.isNotBlank()) {
            "No readable text was found. Try a clearer scan or a text-based document."
        }
        onProgress(64)

        val metrics = LabMetricExtractor.extract(text)
        onProgress(78)

        val report = LabRuleEngine.analyze(metrics, text)
        onProgress(92)

        LocalAnalysisResult(
            reportType = report.reportType,
            metrics = metrics,
            findings = report.findings,
            recommendations = report.recommendations,
            summary = report.summary
        )
    }

    private fun validateDocument(document: SelectedDocument) {
        val extension = document.fileName.substringAfterLast('.', "").lowercase()
        require(extension in DocumentInputPolicy.supportedExtensions) {
            "Unsupported file type. Use PDF, image, text, CSV, Excel, or Word documents."
        }
        require(document.contentType == DocumentInputPolicy.contentTypeFor(document.fileName)) {
            "The selected file type does not match its extension."
        }
        require(document.sizeBytes in 1 until DocumentInputPolicy.MAX_BYTES) {
            "The document must be larger than 0 bytes and smaller than " +
                "${DocumentInputPolicy.MAX_MEGABYTES} MB."
        }
    }
}

data class LocalAnalysisResult(
    val reportType: String,
    val metrics: List<ExtractedMetric>,
    val findings: List<String>,
    val recommendations: List<String>,
    val summary: String
)

private object LocalTextExtractor {
    suspend fun extract(
        context: Context,
        document: SelectedDocument,
        onProgress: (Int) -> Unit
    ): String {
        val extension = document.fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "jpg", "jpeg", "png", "webp" -> extractImageText(context, document, onProgress)
            "pdf" -> extractPdfText(context, document, onProgress)
            "txt" -> readText(context, document, Charsets.UTF_8)
            "csv" -> readCsvText(context, document)
            "docx" -> extractDocxText(context, document)
            "xlsx" -> extractXlsxText(context, document)
            "doc", "xls" -> extractLegacyOfficeText(context, document)
            else -> ""
        }
    }

    private suspend fun extractImageText(
        context: Context,
        document: SelectedDocument,
        onProgress: (Int) -> Unit
    ): String {
        onProgress(18)
        val image = InputImage.fromFilePath(context, document.uri)
        onProgress(34)
        return TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .await()
            .text
            .also { onProgress(58) }
    }

    private suspend fun extractPdfText(
        context: Context,
        document: SelectedDocument,
        onProgress: (Int) -> Unit
    ): String {
        val descriptor = context.contentResolver.openFileDescriptor(document.uri, "r")
            ?: error("Android could not open the selected PDF.")
        return descriptor.use { fileDescriptor ->
            PdfRenderer(fileDescriptor).use { renderer ->
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                buildString {
                    for (pageIndex in 0 until renderer.pageCount) {
                        renderer.openPage(pageIndex).use { page ->
                            val bitmap = renderPage(page)
                            try {
                                val text = recognizer.process(InputImage.fromBitmap(bitmap, 0))
                                    .await()
                                    .text
                                appendLine(text)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        val progress = 12 + ((pageIndex + 1) * 46 / max(renderer.pageCount, 1))
                        onProgress(progress)
                    }
                }
            }
        }
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val scale = min(2.5f, 1800f / max(page.width, page.height).coerceAtLeast(1))
            .coerceAtLeast(1f)
        val width = (page.width * scale).toInt().coerceAtLeast(1)
        val height = (page.height * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private fun readText(
        context: Context,
        document: SelectedDocument,
        charset: Charset
    ): String {
        val bytes = readBytes(context, document)
        return runCatching { bytes.toString(charset) }
            .getOrElse { bytes.toString(Charsets.ISO_8859_1) }
    }

    private fun readCsvText(context: Context, document: SelectedDocument): String {
        val raw = readText(context, document, Charsets.UTF_8)
        val rows = parseCsv(raw)
        val rowText = rows.joinToString("\n") { row ->
            row.filter { it.isNotBlank() }.joinToString(" | ")
        }
        val headerValueText = csvHeaderValueLines(rows).joinToString("\n")
        return listOf(rowText, headerValueText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun extractDocxText(context: Context, document: SelectedDocument): String {
        val entries = zipEntries(context, document) { name ->
            name == "word/document.xml" ||
                name.startsWith("word/header") ||
                name.startsWith("word/footer")
        }
        return entries.values.joinToString("\n") { xml ->
            Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
                .findAll(xml)
                .joinToString(" ") { decodeXml(it.groupValues[1]) }
        }
    }

    private fun extractXlsxText(context: Context, document: SelectedDocument): String {
        val entries = zipEntries(context, document) { name ->
            name == "xl/sharedStrings.xml" || name.startsWith("xl/worksheets/sheet")
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]
            ?.let(::extractSharedStrings)
            .orEmpty()
        return entries
            .filterKeys { it.startsWith("xl/worksheets/sheet") }
            .toSortedMap()
            .values
            .joinToString("\n") { sheetXml ->
                extractSheetText(sheetXml, sharedStrings)
            }
    }

    private fun extractLegacyOfficeText(context: Context, document: SelectedDocument): String {
        val bytes = readBytes(context, document)
        val ascii = printableText(bytes.toString(Charsets.ISO_8859_1))
        val utf16 = printableText(bytes.toString(Charsets.UTF_16LE))
        return listOf(ascii, utf16)
            .filter { it.length > 20 }
            .distinct()
            .joinToString("\n")
    }

    private fun readBytes(context: Context, document: SelectedDocument): ByteArray {
        val stream = context.contentResolver.openInputStream(document.uri)
            ?: error("Android could not read the selected document.")
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total < DocumentInputPolicy.MAX_BYTES) {
                    "The document exceeds the ${DocumentInputPolicy.MAX_MEGABYTES} MB limit."
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    private fun zipEntries(
        context: Context,
        document: SelectedDocument,
        include: (String) -> Boolean
    ): Map<String, String> {
        val stream = context.contentResolver.openInputStream(document.uri)
            ?: error("Android could not read the selected document.")
        return stream.use { input ->
            ZipInputStream(input).use { zip ->
                var extractedBytes = 0L
                buildMap {
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory && include(entry.name)) {
                            val text = readZipEntryText(zip, entry.name)
                            extractedBytes += text.byteCount
                            require(extractedBytes <= DocumentInputPolicy.MAX_ARCHIVE_TOTAL_BYTES) {
                                "The Office document contains too much extracted text data."
                            }
                            put(entry.name, text.value)
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    private fun readZipEntryText(zip: ZipInputStream, entryName: String): ZipEntryText {
        val bytes = readLimitedBytes(
            input = zip,
            maxBytes = DocumentInputPolicy.MAX_ARCHIVE_ENTRY_BYTES,
            limitMessage = "The Office document entry $entryName is too large to process."
        )
        return ZipEntryText(
            value = bytes.toString(Charsets.UTF_8),
            byteCount = bytes.size.toLong()
        )
    }

    private fun readLimitedBytes(
        input: InputStream,
        maxBytes: Long,
        limitMessage: String
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { limitMessage }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun extractSharedStrings(xml: String): List<String> =
        Regex("<si[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
            .map { item ->
                Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(item.groupValues[1])
                    .joinToString("") { decodeXml(it.groupValues[1]) }
            }
            .toList()

    private fun extractSheetText(xml: String, sharedStrings: List<String>): String =
        Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
            .joinToString("\n") { row ->
                Regex("<c\\b[^>]*>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(row.groupValues[1])
                    .mapNotNull { cell ->
                        val tag = cell.value.substringBefore('>')
                        val body = cell.groupValues[1]
                        val value = Regex("<v[^>]*>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
                            .find(body)
                            ?.groupValues
                            ?.get(1)
                            ?.trim()
                        val inline = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                            .find(body)
                            ?.groupValues
                            ?.get(1)
                            ?.let(::decodeXml)
                        when {
                            inline != null -> inline
                            value == null -> null
                            tag.contains("t=\"s\"") ->
                                sharedStrings.getOrNull(value.toIntOrNull() ?: -1)
                            else -> value
                        }
                    }
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
            }

    private fun parseCsv(raw: String): List<List<String>> {
        val delimiter = detectDelimiter(raw)
        val rows = mutableListOf<MutableList<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < raw.length) {
            val char = raw[index]
            when {
                char == '"' && inQuotes && raw.getOrNull(index + 1) == '"' -> {
                    cell.append('"')
                    index++
                }

                char == '"' -> inQuotes = !inQuotes
                char == delimiter && !inQuotes -> {
                    row.add(cell.toString().trim())
                    cell.clear()
                }

                (char == '\n' || char == '\r') && !inQuotes -> {
                    if (char == '\r' && raw.getOrNull(index + 1) == '\n') index++
                    row.add(cell.toString().trim())
                    cell.clear()
                    rows.add(row)
                    row = mutableListOf()
                }

                else -> cell.append(char)
            }
            index++
        }
        row.add(cell.toString().trim())
        rows.add(row)
        return rows
    }

    private fun detectDelimiter(raw: String): Char {
        val sample = raw.lineSequence().take(10).joinToString("\n")
        val counts = linkedMapOf(
            ',' to 0,
            ';' to 0,
            '\t' to 0
        )
        var inQuotes = false
        var index = 0
        while (index < sample.length) {
            val char = sample[index]
            when {
                char == '"' && inQuotes && sample.getOrNull(index + 1) == '"' -> index++
                char == '"' -> inQuotes = !inQuotes
                !inQuotes && counts.containsKey(char) -> counts[char] = counts.getValue(char) + 1
            }
            index++
        }
        return counts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ','
    }

    private fun csvHeaderValueLines(rows: List<List<String>>): List<String> {
        val header = rows.firstOrNull()
            ?.map { it.trim() }
            ?.takeIf { it.size >= 2 && it.any(String::isNotBlank) }
            ?: return emptyList()

        return rows.drop(1).flatMap { row ->
            header.mapIndexedNotNull { index, label ->
                val value = row.getOrNull(index)?.trim().orEmpty()
                when {
                    label.isBlank() -> null
                    value.isBlank() -> null
                    !value.any(Char::isDigit) -> null
                    else -> "$label $value"
                }
            }
        }
    }

    private fun printableText(text: String): String {
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        text.forEach { char ->
            val printable = char == '\n' ||
                char == '\r' ||
                char == '\t' ||
                char in ' '..'~' ||
                (char.code > 160 && !char.isISOControl())
            if (printable) {
                current.append(char)
            } else {
                if (current.length >= 4) chunks.add(current.toString())
                current.clear()
            }
        }
        if (current.length >= 4) chunks.add(current.toString())
        return chunks.joinToString("\n")
    }

    private fun decodeXml(value: String): String =
        value.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
}

internal object LabMetricExtractor {
    private val definitions = listOf(
        MetricDefinition("Hemoglobin", listOf("hemoglobin", "haemoglobin", "\\bhb\\b", "\\bhgb\\b"), "g/dL", 12.0, 17.5, "Male 13.5-17.5; Female 12.0-15.5 g/dL"),
        MetricDefinition("WBC", listOf("\\bwbc\\b", "white blood cell", "white blood cells", "leukocyte", "leucocyte", "total leukocyte count", "total leucocyte count", "\\btlc\\b"), "cells/uL", 4000.0, 11000.0, "4000-11000 cells/uL"),
        MetricDefinition("RBC", listOf("\\brbc\\b", "red blood cell", "red blood cells", "erythrocyte"), "million/uL", 4.0, 5.9, "4.0-5.9 million/uL"),
        MetricDefinition("Platelets", listOf("platelet", "platelets", "platelet count", "thrombocyte"), "cells/uL", 150000.0, 450000.0, "150000-450000 cells/uL"),
        MetricDefinition("HbA1c", listOf("hba1c", "hb a1c", "glycated hemoglobin", "glycated haemoglobin", "glycosylated hemoglobin", "glycosylated haemoglobin", "a1c"), "%", 0.0, 5.6, "Normal <5.7%; prediabetes 5.7-6.4%; diabetes range >=6.5%"),
        MetricDefinition("Blood Sugar", listOf("blood sugar", "blood glucose", "glucose", "fasting plasma glucose", "fasting glucose", "random blood sugar", "fbs", "rbs"), "mg/dL", 70.0, 140.0, "70-140 mg/dL, context-dependent"),
        MetricDefinition("Cholesterol", listOf("total cholesterol", "\\bcholesterol\\b"), "mg/dL", 0.0, 199.0, "Desirable <200 mg/dL"),
        MetricDefinition("HDL", listOf("\\bhdl\\b", "hdl cholesterol"), "mg/dL", 40.0, 999.0, ">=40 mg/dL"),
        MetricDefinition("LDL", listOf("\\bldl\\b", "ldl cholesterol"), "mg/dL", 0.0, 99.0, "Optimal <100 mg/dL"),
        MetricDefinition("Triglycerides", listOf("triglyceride", "triglycerides", "\\btg\\b"), "mg/dL", 0.0, 149.0, "Normal <150 mg/dL"),
        MetricDefinition("TSH", listOf("\\btsh\\b", "thyroid stimulating hormone"), "uIU/mL", 0.4, 4.5, "0.4-4.5 uIU/mL"),
        MetricDefinition("T3", listOf("\\bt3\\b", "triiodothyronine"), "ng/dL", 80.0, 180.0, "80-180 ng/dL"),
        MetricDefinition("T4", listOf("\\bt4\\b", "thyroxine"), "ug/dL", 5.0, 12.0, "5.0-12.0 ug/dL"),
        MetricDefinition("Creatinine", listOf("creatinine"), "mg/dL", 0.6, 1.3, "0.6-1.3 mg/dL"),
        MetricDefinition("Uric Acid", listOf("uric acid", "urate"), "mg/dL", 3.5, 7.2, "3.5-7.2 mg/dL"),
        MetricDefinition("Vitamin D", listOf("vitamin d", "25 oh vitamin d", "25-oh vitamin d"), "ng/mL", 30.0, 100.0, "30-100 ng/mL"),
        MetricDefinition("Vitamin B12", listOf("vitamin b12", "\\bb12\\b", "cobalamin"), "pg/mL", 200.0, 900.0, "200-900 pg/mL"),
        MetricDefinition("ALT", listOf("\\balt\\b", "sgpt"), "U/L", 0.0, 45.0, "0-45 U/L"),
        MetricDefinition("AST", listOf("\\bast\\b", "sgot"), "U/L", 0.0, 40.0, "0-40 U/L"),
        MetricDefinition("ALP", listOf("\\balp\\b", "alkaline phosphatase"), "U/L", 44.0, 147.0, "44-147 U/L"),
        MetricDefinition("Bilirubin", listOf("bilirubin"), "mg/dL", 0.1, 1.2, "0.1-1.2 mg/dL"),
        MetricDefinition("Albumin", listOf("albumin"), "g/dL", 3.5, 5.5, "3.5-5.5 g/dL"),
        MetricDefinition("BUN", listOf("\\bbun\\b", "blood urea nitrogen", "\\burea\\b"), "mg/dL", 7.0, 20.0, "7-20 mg/dL"),
        MetricDefinition("eGFR", listOf("\\begfr\\b", "estimated gfr"), "mL/min/1.73m2", 60.0, 999.0, ">=60 mL/min/1.73m2")
    )

    fun extract(text: String): List<ExtractedMetric> {
        val lines = text.lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }
        val extracted = linkedMapOf<String, ExtractedMetric>()
        definitions.forEach { definition ->
            val metric = findMetric(definition, lines)
            if (metric != null) extracted[definition.name.lowercase()] = metric
        }
        return extracted.values.toList().take(60)
    }

    private fun findMetric(
        definition: MetricDefinition,
        lines: List<String>
    ): ExtractedMetric? {
        val aliasRegexes = definition.aliases.map {
            Regex("(?i)(^|[^a-z0-9])($it)([^a-z0-9]|$)")
        }
        for ((index, line) in lines.withIndex()) {
            if (shouldSkipLine(definition, line)) continue
            val match = aliasRegexes.firstNotNullOfOrNull { it.find(line) } ?: continue
            val candidate = metricCandidate(lines, index, match.range.last + 1)
                ?: continue
            val unit = extractUnit(candidate.context, definition.defaultUnit)
            val status = statusFor(definition, candidate.value)
            return ExtractedMetric(
                attribute = definition.name,
                value = formatNumber(candidate.value),
                unit = unit,
                referenceRange = definition.referenceLabel,
                status = status,
                classification = assessmentForStatus(status)
            )
        }
        return null
    }

    private fun metricCandidate(
        lines: List<String>,
        index: Int,
        valueStartIndex: Int
    ): MetricCandidate? {
        val line = lines[index]
        numberAfter(line, valueStartIndex)?.let { return MetricCandidate(it, line) }
        if (!looksLikeReferenceOnly(line)) {
            numberIn(line)?.let { return MetricCandidate(it, line) }
        }

        val nearbyLines = mutableListOf<String>()
        for (lookaheadIndex in (index + 1)..min(index + 4, lines.lastIndex)) {
            val nearby = lines[lookaheadIndex]
            if (containsMetricAlias(nearby)) break
            nearbyLines.add(nearby)
            if (looksLikeReferenceOnly(nearby)) continue
            val value = numberIn(nearby) ?: continue
            val context = buildString {
                append(line)
                append(' ')
                append(nearbyLines.joinToString(" "))
            }
            return MetricCandidate(value, context)
        }

        return null
    }

    private fun numberAfter(line: String, startIndex: Int): Double? {
        val candidate = line.substring(startIndex.coerceAtMost(line.length))
        val resultPhrase = Regex("(?i)(result|value|observed|reading)\\D{0,20}([<>]?\\s*\\d[\\d,]*(?:\\.\\d+)?)")
            .find(candidate)
            ?.groupValues
            ?.get(2)
            ?.toNumber()
        if (resultPhrase != null) return resultPhrase
        val limited = candidate.take(90)
        val firstNumber = Regex("([<>]?\\s*\\d[\\d,]*(?:\\.\\d+)?)").find(limited)
            ?: return null
        val prefix = limited.substring(0, firstNumber.range.first)
        if (mentionsReferenceCue(prefix) && !mentionsResultCue(prefix)) return null
        return firstNumber.groupValues[1].toNumber()
    }

    private fun numberIn(line: String): Double? =
        Regex("([<>]?\\s*\\d[\\d,]*(?:\\.\\d+)?)")
            .findAll(line)
            .mapNotNull { it.groupValues[1].toNumber() }
            .firstOrNull()

    private fun statusFor(definition: MetricDefinition, value: Double): String =
        when {
            definition.name == "HbA1c" && value >= 6.5 -> "High - diabetes range"
            definition.name == "HbA1c" && value >= 5.7 -> "Fair - prediabetes range"
            definition.name == "HDL" && value < definition.min -> "Low"
            definition.name == "eGFR" && value < definition.min -> "Low"
            value < definition.min -> "Low"
            value > definition.max -> "High"
            definition.min > 0.0 && value <= definition.min * 1.05 ->
                "Fair - near lower limit"

            definition.max < 900.0 && value >= definition.max * 0.95 ->
                "Fair - near upper limit"

            else -> "Normal"
        }

    private fun extractUnit(line: String, fallback: String): String {
        val unit = Regex("(?i)(mg/dl|g/dl|u/l|iu/l|ng/ml|pg/ml|uiu/ml|miu/l|ug/dl|cells/ul|/ul|%|million/ul|ml/min/1\\.73m2)")
            .find(line)
            ?.value
        return unit ?: fallback
    }

    private fun containsMetricAlias(line: String): Boolean =
        definitions.any { definition ->
            if (shouldSkipLine(definition, line)) {
                false
            } else {
                definition.aliases.any { alias ->
                    Regex("(?i)(^|[^a-z0-9])($alias)([^a-z0-9]|$)").containsMatchIn(line)
                }
            }
        }

    private fun shouldSkipLine(definition: MetricDefinition, line: String): Boolean =
        when {
            definition.name == "Hemoglobin" && mentionsHemoglobinA1c(line) -> true
            definition.name == "Cholesterol" &&
                Regex("(?i)\\b(hdl|ldl|vldl)\\b").containsMatchIn(line) -> true
            else -> false
        }

    private fun mentionsHemoglobinA1c(line: String): Boolean =
        Regex("(?i)(hba1c|hb\\s*a1c|\\ba1c\\b|glycat|glycosylat)").containsMatchIn(line)

    private fun looksLikeReferenceOnly(line: String): Boolean =
        mentionsReferenceCue(line) ||
            (Regex("\\d\\s*-\\s*\\d").containsMatchIn(line) && !mentionsResultCue(line))

    private fun mentionsReferenceCue(text: String): Boolean =
        Regex("(?i)(reference|ref\\.?\\s*range|normal\\s*range|biological\\s*range|expected)").containsMatchIn(text)

    private fun mentionsResultCue(text: String): Boolean =
        Regex("(?i)(result|value|observed|reading|measured)").containsMatchIn(text)

    private fun String.toNumber(): Double? =
        replace("<", "")
            .replace(">", "")
            .replace(",", "")
            .trim()
            .toDoubleOrNull()

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}

private object LabRuleEngine {
    fun analyze(metrics: List<ExtractedMetric>, rawText: String): RuleReport {
        val findings = mutableListOf<String>()
        val recommendations = mutableListOf<String>()

        metrics.forEach { metric ->
            val status = metric.status.lowercase()
            when {
                metric.attribute == "Hemoglobin" && status.contains("low") -> {
                    findings.add("Hemoglobin is below the local reference range; this can fit an anemia pattern.")
                    recommendations.add("Review hemoglobin with a clinician and correlate with RBC indices, iron, ferritin, B12, and folate when available.")
                }

                metric.attribute == "LDL" && status.contains("high") -> {
                    findings.add("LDL is above the local optimal range, indicating elevated bad cholesterol.")
                    recommendations.add("Discuss cardiovascular risk, diet, exercise, and lipid management with a qualified clinician.")
                }

                metric.attribute == "HbA1c" && metric.status.contains("diabetes", true) -> {
                    findings.add("HbA1c is in the diabetes range by the local rule threshold.")
                    recommendations.add("Arrange medical review for confirmation and glucose-management planning.")
                }

                metric.attribute == "HbA1c" && metric.status.contains("prediabetes", true) -> {
                    findings.add("HbA1c is in the prediabetes range by the local rule threshold.")
                    recommendations.add("Consider lifestyle counseling and follow-up glucose testing with a clinician.")
                }

                metric.attribute == "Vitamin D" && status.contains("low") -> {
                    findings.add("Vitamin D is below the local sufficiency range.")
                    recommendations.add("Review vitamin D replacement and follow-up testing with a clinician.")
                }

                metric.attribute == "Vitamin B12" && status.contains("low") -> {
                    findings.add("Vitamin B12 is below the local reference range.")
                    recommendations.add("Review dietary intake, absorption risks, and replacement options with a clinician.")
                }

                metric.attribute == "Creatinine" && status.contains("high") -> {
                    findings.add("Creatinine is above the local reference range and may require kidney-function correlation.")
                    recommendations.add("Correlate creatinine with eGFR, hydration status, medicines, and clinical history.")
                }

                metric.attribute == "eGFR" && status.contains("low") -> {
                    findings.add("eGFR is below the local kidney-function threshold.")
                    recommendations.add("Review kidney-function trend and urine studies with a clinician.")
                }

                metric.attribute == "TSH" && status.contains("high") -> {
                    findings.add("TSH is above the local thyroid reference range.")
                    recommendations.add("Correlate TSH with T3/T4 and symptoms before treatment decisions.")
                }

                metric.attribute == "TSH" && status.contains("low") -> {
                    findings.add("TSH is below the local thyroid reference range.")
                    recommendations.add("Correlate low TSH with T3/T4 and clinical symptoms.")
                }

                status.contains("low") || status.contains("high") || status.contains("elevated") -> {
                    findings.add("${metric.attribute} is marked ${metric.status.lowercase()} against the local reference range.")
                    recommendations.add("Review ${metric.attribute} in clinical context and compare with prior reports if available.")
                }

                metric.resultAssessment == "Fair" -> {
                    findings.add("${metric.attribute} is within or near the reference boundary and is classified as fair.")
                    recommendations.add("Monitor ${metric.attribute}, compare with prior results, and review the report-specific reference range.")
                }
            }
        }

        if (metrics.isEmpty()) {
            findings.add("Readable text was extracted, but no supported lab metrics were detected.")
            recommendations.add("Try a clearer report or verify that the document includes supported lab values.")
        } else if (findings.isEmpty()) {
            findings.add("No local rule-based warnings were detected among the extracted supported metrics.")
            recommendations.add("Keep comparing future reports for trends and review results with a healthcare professional.")
        }

        val reportType = detectReportType(rawText)
        val normalCount = metrics.count { it.displayAnalysis == "Normal" }
        val goodCount = metrics.count { it.displayAnalysis == "Good" }
        val anomalyCount = metrics.count { it.displayAnalysis == "Anomaly" }
        val summary = buildString {
            append("Local on-device analysis extracted ${metrics.size} supported metric")
            append(if (metrics.size == 1) "" else "s")
            append(" from this $reportType. ")
            append("$normalCount normal, $goodCount good, and ")
            append("$anomalyCount anomal")
            append(if (anomalyCount == 1) "y was" else "ies were")
            append(" identified using the extracted numeric values. ")
            append("This is decision support and not a medical diagnosis.")
        }

        return RuleReport(
            reportType = reportType,
            findings = findings.distinct().take(20),
            recommendations = recommendations.distinct().take(20),
            summary = summary
        )
    }

    private fun detectReportType(text: String): String {
        val lower = text.lowercase()
        return when {
            listOf("cholesterol", "hdl", "ldl", "triglyceride").any(lower::contains) ->
                "Lipid Profile"

            listOf("tsh", "t3", "t4", "thyroid").any(lower::contains) ->
                "Thyroid Profile"

            listOf("hemoglobin", "haemoglobin", "wbc", "rbc", "platelet").any(lower::contains) ->
                "Complete Blood Count"

            listOf("creatinine", "urea", "egfr", "uric acid").any(lower::contains) ->
                "Kidney Function Report"

            listOf("bilirubin", "sgpt", "sgot", "albumin", "alkaline phosphatase").any(lower::contains) ->
                "Liver Function Report"

            else -> "Laboratory Analysis"
        }
    }
}

private data class MetricDefinition(
    val name: String,
    val aliases: List<String>,
    val defaultUnit: String,
    val min: Double,
    val max: Double,
    val referenceLabel: String
)

private data class MetricCandidate(
    val value: Double,
    val context: String
)

private data class ZipEntryText(
    val value: String,
    val byteCount: Long
)

private data class RuleReport(
    val reportType: String,
    val findings: List<String>,
    val recommendations: List<String>,
    val summary: String
)
