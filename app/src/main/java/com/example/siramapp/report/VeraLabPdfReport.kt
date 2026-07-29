package com.example.siramapp.report

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.ExtractedMetric
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VeraLabPdfReport {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f

    fun write(context: Context, uri: Uri, run: AnalyticsRun) {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(createBytes(run))
        } ?: error("Could not open the selected PDF destination.")
    }

    fun share(context: Context, run: AnalyticsRun) {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(directory, "BiasLab_Analysis_${run.id.take(8)}.pdf")
        file.writeBytes(createBytes(run))
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share analysis PDF"))
    }

    fun print(context: Context, run: AnalyticsRun) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            "Bias Lab Analysis",
            PdfBytesPrintAdapter("BiasLab_Analysis_${run.id.take(8)}.pdf", createBytes(run)),
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    }

    private fun createBytes(run: AnalyticsRun): ByteArray {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = paint(22f, Color.rgb(15, 23, 42), true)
        val headingPaint = paint(12f, Color.rgb(29, 78, 216), true)
        val bodyPaint = paint(10f, Color.rgb(51, 65, 85), false)
        val mutedPaint = paint(9f, Color.rgb(100, 116, 139), false)
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        var y = MARGIN
        canvas.drawText("Bias Lab Local Analysis", MARGIN, y, headingPaint)
        y += 31f
        canvas.drawText("Analytical Laboratory Report", MARGIN, y, titlePaint)
        y += 20f
        canvas.drawText(
            "Generated ${timestamp()}  |  Analysis ID: ${run.id}",
            MARGIN,
            y,
            mutedPaint
        )
        y += 24f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 28f

        canvas.drawText("Extracted Data", MARGIN, y, headingPaint)
        y += 20f
        if (run.extractedMetrics.isEmpty()) {
            canvas.drawText("No structured metrics were extracted.", MARGIN, y, mutedPaint)
            y += 25f
        } else {
            canvas.drawText("Lab test", MARGIN, y, mutedPaint)
            canvas.drawText("Result", 225f, y, mutedPaint)
            canvas.drawText("Status", 400f, y, mutedPaint)
            canvas.drawText("Analysis", 480f, y, mutedPaint)
            y += 18f
            run.extractedMetrics.forEach { metric ->
                y = drawMetric(canvas, metric, y, bodyPaint, mutedPaint, linePaint)
            }
        }

        y += 20f
        canvas.drawText("Findings", MARGIN, y, headingPaint)
        y += 19f
        y = drawWrappedText(
            canvas = canvas,
            text = run.analysisSummary.ifBlank { "No local summary was generated." },
            x = MARGIN,
            y = y,
            maxWidth = PAGE_WIDTH - MARGIN * 2,
            paint = bodyPaint,
            lineHeight = 15f
        )

        if (run.findings.isNotEmpty()) {
            y += 12f
            canvas.drawText("Key findings", MARGIN, y, headingPaint)
            y += 18f
            run.findings.take(8).forEach { finding ->
                y = drawWrappedText(
                    canvas,
                    "- $finding",
                    MARGIN,
                    y,
                    PAGE_WIDTH - MARGIN * 2,
                    bodyPaint,
                    15f
                ) + 3f
            }
        }

        if (run.recommendations.isNotEmpty()) {
            y += 12f
            canvas.drawText("Recommendations", MARGIN, y, headingPaint)
            y += 18f
            run.recommendations.take(8).forEach { recommendation ->
                y = drawWrappedText(
                    canvas,
                    "- $recommendation",
                    MARGIN,
                    y,
                    PAGE_WIDTH - MARGIN * 2,
                    bodyPaint,
                    15f
                ) + 3f
            }
        }

        canvas.drawLine(
            MARGIN,
            PAGE_HEIGHT - 54f,
            PAGE_WIDTH - MARGIN,
            PAGE_HEIGHT - 54f,
            linePaint
        )
        canvas.drawText(
            "Bias Lab local output is decision support and requires professional review.",
            MARGIN,
            PAGE_HEIGHT - 34f,
            mutedPaint
        )

        document.finishPage(page)
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun drawMetric(
        canvas: android.graphics.Canvas,
        metric: ExtractedMetric,
        y: Float,
        bodyPaint: Paint,
        mutedPaint: Paint,
        linePaint: Paint
    ): Float {
        canvas.drawText(metric.attribute, MARGIN, y, bodyPaint)
        canvas.drawText(
            listOf(metric.value, metric.unit).filter { it.isNotBlank() }.joinToString(" "),
            225f,
            y,
            bodyPaint
        )
        canvas.drawText(metric.displayStatus, 400f, y, bodyPaint)
        canvas.drawText(metric.displayAnalysis, 480f, y, bodyPaint)
        canvas.drawText("Reference: ${metric.referenceRange}", MARGIN, y + 14f, mutedPaint)
        canvas.drawLine(MARGIN, y + 24f, PAGE_WIDTH - MARGIN, y + 24f, linePaint)
        return y + 39f
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ): Float {
        var currentY = y
        val words = text.replace("\n", " \n ").split(" ")
        var line = ""
        words.forEach { word ->
            if (word == "\n") {
                canvas.drawText(line.trim(), x, currentY, paint)
                line = ""
                currentY += lineHeight
            } else {
                val candidate = if (line.isBlank()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotBlank()) {
                    canvas.drawText(line, x, currentY, paint)
                    line = word
                    currentY += lineHeight
                } else {
                    line = candidate
                }
            }
        }
        if (line.isNotBlank()) canvas.drawText(line, x, currentY, paint)
        return currentY + lineHeight
    }

    private fun paint(size: Float, colorValue: Int, bold: Boolean) = Paint().apply {
        color = colorValue
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        isAntiAlias = true
    }

    private fun timestamp() =
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())

    private class PdfBytesPrintAdapter(
        private val fileName: String,
        private val bytes: ByteArray
    ) : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            callback.onLayoutFinished(
                PrintDocumentInfo.Builder(fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build(),
                true
            )
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor?,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            try {
                FileOutputStream(destination?.fileDescriptor).use { output ->
                    output.write(bytes)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (error: Exception) {
                callback.onWriteFailed(error.localizedMessage)
            }
        }
    }
}
