package com.example.siramapp.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.FirebaseService
import com.example.siramapp.data.SyncedReport
import com.example.siramapp.report.VeraLabPdfReport
import com.example.siramapp.ui.components.BottomNavBar
import com.example.siramapp.ui.theme.CardBorder
import com.example.siramapp.ui.theme.DarkBackground
import com.example.siramapp.ui.theme.DarkSurface
import com.example.siramapp.ui.theme.TealMuted
import com.example.siramapp.ui.theme.TealPrimary
import com.example.siramapp.ui.theme.TextPrimary
import com.example.siramapp.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ReportHubScreen(
    runs: List<AnalyticsRun>,
    reports: List<SyncedReport>,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseService = remember { FirebaseService() }
    var pendingReport by remember { mutableStateOf<AnalyticsRun?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val run = pendingReport
        if (uri != null && run != null) {
            val fileName = "BiasLab_Analysis_${run.id.take(8)}.pdf"
            runCatching { VeraLabPdfReport.write(context, uri, run) }.onSuccess {
                scope.launch {
                    firebaseService.uploadGeneratedReport(uri, run, fileName)
                        .onSuccess {
                            Toast.makeText(
                                context,
                                "Report saved and synchronized",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        .onFailure {
                            Toast.makeText(
                                context,
                                "Report saved locally; sync failed: ${it.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
            }.onFailure {
                    Toast.makeText(
                        context,
                        "Could not create report: ${it.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
            }
        }
        pendingReport = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Analysis Reports",
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Only completed analysis records are stored in Firestore. " +
                    "Original files are not retained.",
                color = TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search history") },
                singleLine = true
            )
            Spacer(modifier = Modifier.height(16.dp))

            val visibleReports = remember(reports, searchQuery) {
                reports.filter {
                    searchQuery.isBlank() ||
                        it.reportType.contains(searchQuery, ignoreCase = true) ||
                        it.fileName.contains(searchQuery, ignoreCase = true)
                }
            }
            if (visibleReports.isNotEmpty()) {
                Text(
                    text = "Synchronized report files",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                visibleReports.forEach { report ->
                    SyncedReportRow(report = report) {
                        if (report.storagePath.isBlank()) {
                            Toast.makeText(
                                context,
                                "This report has no Firebase Storage path.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            scope.launch {
                                firebaseService.getStorageDownloadUri(report.storagePath)
                                    .onSuccess { uri ->
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, uri).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            "Could not open synchronized report: ${it.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            val visibleRuns = remember(runs, searchQuery) {
                if (searchQuery.isBlank()) {
                    runs
                } else {
                    runs.filter { it.matchesSearch(searchQuery) }
                }
            }

            if (visibleRuns.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp)
                ) {
                    Text(text = "No matching analyses are available.", color = TextSecondary)
                }
            } else {
                visibleRuns.forEach { run ->
                    AnalysisReportRow(
                        run = run,
                        onClick = {
                            pendingReport = run
                            pdfLauncher.launch("BiasLab_Analysis_${run.id.take(8)}.pdf")
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            Spacer(modifier = Modifier.height(100.dp))
        }

        BottomNavBar(
            selectedIndex = 3,
            onTabSelected = onTabSelected,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun SyncedReportRow(report: SyncedReport, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = report.reportType.ifBlank { report.fileName.ifBlank { "Synchronized report" } },
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = listOf(report.sourcePlatform, report.status)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Text("Open", color = TealPrimary, fontWeight = FontWeight.Bold)
    }
}

private fun AnalyticsRun.matchesSearch(query: String): Boolean {
    val needle = query.trim()
    if (needle.isBlank()) return true
    return listOf(
        reportType,
        date,
        analysisSummary,
        findings.joinToString(" "),
        recommendations.joinToString(" "),
        metrics.joinToString(" ") {
            "${it.attribute} ${it.value} ${it.unit} ${it.status}"
        }
    ).any { it.contains(needle, ignoreCase = true) }
}

@Composable
private fun AnalysisReportRow(run: AnalyticsRun, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TealMuted),
            contentAlignment = Alignment.Center
        ) {
            Text("AI", color = TealPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = run.analyte.ifBlank { "Laboratory analysis" },
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = listOf(run.reportType, run.date)
                    .filter { it.isNotBlank() }
                    .joinToString(" - "),
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Text("Export PDF", color = TealPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
