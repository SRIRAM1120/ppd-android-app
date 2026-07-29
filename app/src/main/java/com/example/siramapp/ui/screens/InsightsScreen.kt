package com.example.siramapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.data.ExtractedMetric
import com.example.siramapp.ui.components.BottomNavBar
import com.example.siramapp.ui.theme.CardBorder
import com.example.siramapp.ui.theme.DarkBackground
import com.example.siramapp.ui.theme.DarkSurface
import com.example.siramapp.ui.theme.StatusFail
import com.example.siramapp.ui.theme.TealPrimary
import com.example.siramapp.ui.theme.TextPrimary
import com.example.siramapp.ui.theme.TextSecondary

@Composable
fun InsightsScreen(
    runs: List<AnalyticsRun>,
    onRefresh: () -> Unit,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Health Trends",
                        color = TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Local findings, comparisons, and recommendations",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                OutlinedButton(onClick = onRefresh) {
                    Text("Refresh", color = TealPrimary)
                }
            }
            Spacer(modifier = Modifier.height(22.dp))

            if (runs.isEmpty()) {
                Text(
                    text = "Select a document to begin private local analysis.",
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp)
                )
            } else {
                LazyColumn {
                    item {
                        MetricComparisonCard(runs)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    items(runs, key = { it.id }) { run ->
                        AnalysisCard(run)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    item { Spacer(modifier = Modifier.height(88.dp)) }
                }
            }
        }

        BottomNavBar(
            selectedIndex = 2,
            onTabSelected = onTabSelected,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun MetricComparisonCard(runs: List<AnalyticsRun>) {
    val latest = runs.firstOrNull()
    val previous = runs.drop(1).firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = "Metric comparison",
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        if (latest == null || previous == null) {
            Text(
                text = "Add at least two reports to compare metric changes.",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            return@Column
        }

        val previousByName = previous.metrics.associateBy { it.attribute.lowercase() }
        val comparisons = latest.metrics.mapNotNull { metric ->
            val older = previousByName[metric.attribute.lowercase()] ?: return@mapNotNull null
            metric to older
        }
        if (comparisons.isEmpty()) {
            Text(
                text = "No overlapping metrics were found between the latest two reports.",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                comparisons.take(8).forEach { (current, older) ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = current.attribute,
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${older.value} -> ${current.value} ${current.unit}".trim(),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisCard(run: AnalyticsRun) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = run.analyte.ifBlank { "Laboratory analysis" },
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = run.analysisStatus,
            color = if (run.analysisStatus.contains("failed", ignoreCase = true)) {
                StatusFail
            } else {
                TealPrimary
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 5.dp)
        )

        if (run.analysisSummary.isNotBlank()) {
            SectionLabel("Summary")
            Text(run.analysisSummary, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
        }
        if (run.extractedMetrics.isNotEmpty()) {
            SectionLabel("Saved result table")
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                SavedMetricRow(
                    ExtractedMetric(
                        attribute = "Lab test",
                        value = "Result",
                        referenceRange = "Reference",
                        status = "Analysis",
                        classification = "Status"
                    ),
                    header = true
                )
                run.extractedMetrics.forEach { SavedMetricRow(it) }
            }
        }
        if (run.findings.isNotEmpty()) {
            SectionLabel("Findings")
            run.findings.forEach { finding ->
                Text(
                    text = "- $finding",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        if (run.recommendations.isNotEmpty()) {
            SectionLabel("Recommendations")
            run.recommendations.forEach { recommendation ->
                Text(
                    text = "- $recommendation",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        if (run.analysisError.isNotBlank()) {
            SectionLabel("Action required")
            Text(
                text = run.analysisError,
                color = StatusFail,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun SavedMetricRow(metric: ExtractedMetric, header: Boolean = false) {
    Row(
        modifier = Modifier
            .width(750.dp)
            .background(if (header) CardBorder else DarkSurface)
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Text(
            text = metric.attribute,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.width(150.dp)
        )
        Text(
            text = listOf(metric.value, metric.unit).filter(String::isNotBlank).joinToString(" "),
            color = TextPrimary,
            fontSize = 11.sp,
            modifier = Modifier.width(135.dp)
        )
        Text(
            text = metric.referenceRange,
            color = TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.width(230.dp)
        )
        Text(
            text = if (header) metric.classification else metric.displayStatus,
            color = if (header) TextPrimary else TealPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = if (header) metric.status else metric.displayAnalysis,
            color = when {
                header -> TextPrimary
                metric.displayAnalysis == "Anomaly" -> StatusFail
                metric.displayAnalysis == "Good" ->
                    androidx.compose.ui.graphics.Color(0xFFF59E0B)
                else -> TealPrimary
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(100.dp)
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = TealPrimary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 14.dp, bottom = 5.dp)
    )
}
