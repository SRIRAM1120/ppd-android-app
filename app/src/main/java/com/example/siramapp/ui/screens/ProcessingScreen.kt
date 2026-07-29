package com.example.siramapp.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.ExtractedMetric
import com.example.siramapp.data.FirebaseService
import com.example.siramapp.data.SelectedDocument
import com.example.siramapp.report.VeraLabPdfReport
import kotlinx.coroutines.delay

private val VeraBackground = Color(0xFFF8FAFC)
private val VeraSurface = Color.White
private val VeraInk = Color(0xFF0F172A)
private val VeraMuted = Color(0xFF64748B)
private val VeraBorder = Color(0xFFE2E8F0)
private val VeraGreen = Color(0xFF059669)
private val VeraRed = Color(0xFFDC2626)
private val VeraCobalt = Color(0xFF1D4ED8)
private val VeraAmber = Color(0xFFFFFBEB)

@Composable
fun ProcessingScreen(
    document: SelectedDocument,
    analyteName: String,
    organization: String,
    onAnalysisReady: (AnalyticsRun) -> Unit,
    onFailure: (Throwable) -> Unit,
    onScanAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val firebaseService = remember { FirebaseService() }
    var analysisProgress by remember { mutableIntStateOf(0) }
    var statusText by remember {
        mutableStateOf("Reading the selected document locally on this device...")
    }
    var result by remember { mutableStateOf<AnalyticsRun?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val current = result
        if (uri != null && current != null) {
            runCatching { VeraLabPdfReport.write(context, uri, current) }
                .onSuccess {
                    Toast.makeText(
                        context,
                        "BiasLab_Analysis_Report.pdf saved",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .onFailure {
                    Toast.makeText(
                        context,
                        "Could not create PDF: ${it.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    BackHandler(enabled = result == null) {
        // Keep the local analysis task active until it resolves.
    }

    LaunchedEffect(document.uri) {
        val startedAt = System.currentTimeMillis()
        firebaseService.analyzeDocument(
            context = context,
            document = document,
            analyte = analyteName,
            organization = organization,
            onProgress = { progress ->
                analysisProgress = progress
                statusText = when {
                    progress < 30 ->
                        "Reading the selected document locally on this device..."
                    progress < 65 ->
                        "Extracting text with local parsers and on-device OCR..."
                    progress < 90 ->
                        "Applying local reference ranges and rule checks..."
                    else ->
                        "Saving only the privacy-safe analysis to Firestore..."
                }
            }
        ).onSuccess { analysis ->
            val remaining = 2_000L - (System.currentTimeMillis() - startedAt)
            if (remaining > 0) delay(remaining)
            result = analysis
            onAnalysisReady(analysis)
        }.onFailure(onFailure)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VeraBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val analysis = result
        if (analysis == null) {
            ScanningState(
                progress = analysisProgress,
                statusText = statusText
            )
        } else {
            ResultsState(
                run = analysis,
                sourceLabel = "Processed locally; analysis saved and verified in Firestore",
                onDownloadPdf = {
                    pdfLauncher.launch("BiasLab_Analysis_Report.pdf")
                },
                onSharePdf = {
                    runCatching { VeraLabPdfReport.share(context, analysis) }
                        .onFailure {
                            Toast.makeText(
                                context,
                                "Could not share PDF: ${it.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                },
                onPrintPdf = {
                    runCatching { VeraLabPdfReport.print(context, analysis) }
                        .onFailure {
                            Toast.makeText(
                                context,
                                "Could not print PDF: ${it.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                },
                onScanAnother = onScanAnother
            )
        }
    }
}

@Composable
private fun ScanningState(progress: Int, statusText: String) {
    val transition = rememberInfiniteTransition(label = "veralab_scan")
    val scannerPosition by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_250),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanner_position"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Bias Lab Local Analysis",
            color = VeraInk,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Original files and filenames are not saved.",
            color = VeraMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(modifier = Modifier.height(36.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(VeraSurface)
                .border(1.dp, VeraBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = VeraCobalt, strokeWidth = 4.dp)
                Text(
                    text = "$progress% complete",
                    color = VeraMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(y = (scannerPosition * 166f).dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(VeraCobalt.copy(alpha = 0.85f))
            )
        }
        Text(
            text = statusText,
            color = VeraCobalt,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 24.dp)
        )
    }
}

@Composable
private fun ResultsState(
    run: AnalyticsRun,
    sourceLabel: String,
    onDownloadPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onScanAnother: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                text = "Bias Lab Analysis",
                    color = VeraInk,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = sourceLabel,
                    color = VeraMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                text = "ANALYZED",
                color = VeraGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(Color(0xFFECFDF5), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 700.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ExtractedDataCard(run, Modifier.weight(1f))
                    AiInsightCard(run, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ExtractedDataCard(run, Modifier.fillMaxWidth())
                    AiInsightCard(run, Modifier.fillMaxWidth())
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onDownloadPdf,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1E293B),
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = "Download PDF Report",
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSharePdf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Share", color = VeraCobalt)
            }
            OutlinedButton(
                onClick = onPrintPdf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Print", color = VeraCobalt)
            }
        }
        OutlinedButton(
            onClick = onScanAnother,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Scan another document", color = VeraCobalt)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ExtractedDataCard(run: AnalyticsRun, modifier: Modifier) {
    val metrics = run.extractedMetrics
    val normalCount = metrics.count { it.displayAnalysis == "Normal" }
    val goodCount = metrics.count { it.displayAnalysis == "Good" }
    val anomalyCount = metrics.count { it.displayAnalysis == "Anomaly" }
    Column(
        modifier = modifier
            .background(VeraSurface, RoundedCornerShape(16.dp))
            .border(1.dp, VeraBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = "Lab Result Analysis",
            color = VeraInk,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Normal: $normalCount  |  Good: $goodCount  |  Anomaly: $anomalyCount",
            color = VeraMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            MetricRow(
                ExtractedMetric(
                    attribute = "Lab test",
                    value = "Result",
                    referenceRange = "Reference range",
                    status = "Analysis",
                    classification = "Status"
                ),
                header = true
            )
            if (metrics.isEmpty()) {
                Text(
                    text = "No structured metrics were visible in the selected document.",
                    color = VeraMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            } else {
                metrics.forEach { MetricRow(it) }
            }
        }
        Text(
            text = "Analysis uses the extracted numeric value: below 80 is Normal, 80 to below " +
                "100 is Good, and 100 or above is Anomaly.",
            color = VeraMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun MetricRow(metric: ExtractedMetric, header: Boolean = false) {
    Row(
        modifier = Modifier
            .width(900.dp)
            .background(if (header) Color(0xFFF1F5F9) else Color.Transparent)
            .padding(vertical = 12.dp, horizontal = 10.dp)
    ) {
        Text(
            text = metric.attribute,
            color = VeraInk,
            fontSize = 12.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.width(180.dp)
        )
        Text(
            text = listOf(metric.value, metric.unit).filter { it.isNotBlank() }.joinToString(" "),
            color = if (metric.displayAnalysis == "Anomaly") VeraRed else VeraInk,
            fontSize = 12.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.width(170.dp)
        )
        Text(
            text = metric.referenceRange,
            color = if (metric.displayAnalysis == "Anomaly") VeraRed else VeraMuted,
            fontSize = 12.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.width(230.dp)
        )
        Text(
            text = if (header) metric.classification else metric.displayStatus,
            color = if (header) VeraInk else VeraGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(110.dp)
        )
        Text(
            text = if (header) metric.status else metric.displayAnalysis,
            color = if (header) VeraInk else analysisColor(metric.displayAnalysis),
            fontSize = 12.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.width(190.dp)
        )
    }
}

private fun analysisColor(analysis: String): Color = when (analysis) {
    "Normal" -> VeraGreen
    "Good" -> Color(0xFFD97706)
    else -> VeraRed
}

@Composable
private fun AiInsightCard(run: AnalyticsRun, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(VeraAmber, RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(16.dp))
            .padding(18.dp)
    ) {
        Text(
            text = "Local Rule Findings",
            color = Color(0xFF92400E),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = run.analysisSummary.ifBlank { "No local summary was generated." },
            color = VeraInk,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            modifier = Modifier.padding(top = 14.dp)
        )
        run.findings.forEach { finding ->
            Text(
                text = "- $finding",
                color = VeraMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (run.recommendations.isNotEmpty()) {
            Text(
                text = "Recommendations",
                color = Color(0xFF92400E),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp)
            )
            run.recommendations.forEach { recommendation ->
                Text(
                    text = "- $recommendation",
                    color = VeraMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
