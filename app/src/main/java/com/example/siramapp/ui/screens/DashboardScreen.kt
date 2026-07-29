package com.example.siramapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.AnalyticsRun
import com.example.siramapp.ui.components.BellIcon
import com.example.siramapp.ui.components.BottomNavBar
import com.example.siramapp.ui.components.ProfileIcon

private val DashboardBlue = Color(0xFF0867F2)
private val DashboardPurple = Color(0xFFAE13F4)
private val DashboardInk = Color(0xFF172033)
private val DashboardMuted = Color(0xFF5A6270)
private val DashboardBackground = Color(0xFFF7F8FA)

@Composable
fun DashboardScreen(
    runs: List<AnalyticsRun>,
    displayName: String,
    onAddRunClicked: () -> Unit,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DashboardBackground)
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 92.dp)
        ) {
            item {
                DashboardHeader(
                    displayName = displayName,
                    onUploadClicked = onAddRunClicked,
                    onProfileClicked = { onTabSelected(4) }
                )
            }
            item {
                AiStatusCard(
                    total = runs.size,
                    thisWeek = runs.count {
                        it.createdAt >= System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L
                    },
                    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 22.dp)
                )
            }
            item {
                RecentAnalysisCard(
                    runs = runs,
                    onViewAll = { onTabSelected(2) },
                    onUploadClicked = onAddRunClicked,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)
                )
            }
        }

        BottomNavBar(
            selectedIndex = 0,
            onTabSelected = onTabSelected,
            containerColor = Color.White,
            dividerColor = Color(0xFFE5E8ED),
            selectedColor = DashboardBlue,
            unselectedColor = Color(0xFF536071),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DashboardHeader(
    displayName: String,
    onUploadClicked: () -> Unit,
    onProfileClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(DashboardBlue, Color(0xFF5B48FA), DashboardPurple)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp, bottom = 46.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Welcome back!",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = displayName.ifBlank { "Laboratory user" },
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 18.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            HeaderCircle { BellIcon(color = Color.White) }
            Spacer(modifier = Modifier.size(12.dp))
            HeaderCircle(onClick = onProfileClicked) { ProfileIcon(color = Color.White) }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 30.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onUploadClicked)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Quick Upload", color = Color.White, fontSize = 18.sp)
                Text(
                    "Start analyzing your lab files",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            Box(
                modifier = Modifier.size(62.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                UploadIcon(color = DashboardBlue)
            }
        }
    }
}

@Composable
private fun HeaderCircle(
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun AiStatusCard(total: Int, thisWeek: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseIcon(color = DashboardBlue)
                Text(
                    "AI Status",
                    color = DashboardInk,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 14.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatusTile(
                    value = total,
                    label = "Total Analysis",
                    valueColor = DashboardBlue,
                    background = Color(0xFFEEF5FF),
                    modifier = Modifier.weight(1f)
                )
                StatusTile(
                    value = thisWeek,
                    label = "This Week",
                    valueColor = DashboardPurple,
                    background = Color(0xFFFCF1FF),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatusTile(
    value: Int,
    label: String,
    valueColor: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .padding(horizontal = 18.dp, vertical = 22.dp)
    ) {
        Text(value.toString(), color = valueColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(label, color = DashboardMuted, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun RecentAnalysisCard(
    runs: List<AnalyticsRun>,
    onViewAll: () -> Unit,
    onUploadClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClockIcon(color = DashboardBlue)
                Text(
                    "Recent Analysis",
                    color = DashboardInk,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(start = 14.dp)
                )
                Text(
                    "View All",
                    color = DashboardBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onViewAll)
                )
            }

            if (runs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFF8FAFD))
                        .clickable(onClick = onUploadClicked)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No saved analyses yet", color = DashboardInk, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap Quick Upload to analyze a lab file",
                        color = DashboardMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            } else {
                runs.take(3).forEach { run ->
                    LightRunListItem(run, Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun LightRunListItem(run: AnalyticsRun, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFF8FAFD))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE5F0FF)),
            contentAlignment = Alignment.Center
        ) {
            DocumentIcon(color = DashboardBlue)
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                run.fileName.ifBlank {
                    run.reportType.ifBlank { "Lab Report" }
                },
                color = DashboardInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(run.reportType, run.date)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { run.analysisStatus },
                color = DashboardMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        val attention = run.metrics.count { !it.status.equals("Normal", true) }
        Text(
            text = if (attention == 0) "Low" else "$attention Alert",
            color = if (attention == 0) Color(0xFF138C4A) else Color(0xFFE06B22),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (attention == 0) Color(0xFFE4FBEF) else Color(0xFFFFF0E5))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun UploadIcon(color: Color) {
    Canvas(Modifier.size(32.dp)) {
        val stroke = 2.5.dp.toPx()
        drawLine(color, Offset(size.width / 2, size.height * .18f), Offset(size.width / 2, size.height * .68f), stroke)
        drawLine(color, Offset(size.width / 2, size.height * .18f), Offset(size.width * .34f, size.height * .36f), stroke)
        drawLine(color, Offset(size.width / 2, size.height * .18f), Offset(size.width * .66f, size.height * .36f), stroke)
        val tray = Path().apply {
            moveTo(size.width * .2f, size.height * .62f)
            lineTo(size.width * .2f, size.height * .82f)
            lineTo(size.width * .8f, size.height * .82f)
            lineTo(size.width * .8f, size.height * .62f)
        }
        drawPath(tray, color, style = Stroke(stroke))
    }
}

@Composable
private fun PulseIcon(color: Color) {
    Canvas(Modifier.size(30.dp)) {
        val path = Path().apply {
            moveTo(0f, size.height * .58f)
            lineTo(size.width * .25f, size.height * .58f)
            lineTo(size.width * .37f, size.height * .2f)
            lineTo(size.width * .56f, size.height * .82f)
            lineTo(size.width * .7f, size.height * .48f)
            lineTo(size.width, size.height * .48f)
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx()))
    }
}

@Composable
private fun ClockIcon(color: Color) {
    Canvas(Modifier.size(30.dp)) {
        val stroke = 2.5.dp.toPx()
        drawCircle(color, style = Stroke(stroke))
        drawLine(color, center, Offset(center.x, size.height * .28f), stroke)
        drawLine(color, center, Offset(size.width * .68f, size.height * .6f), stroke)
    }
}

@Composable
private fun DocumentIcon(color: Color) {
    Canvas(Modifier.size(27.dp)) {
        val stroke = 2.dp.toPx()
        drawRoundRect(
            color,
            topLeft = Offset(size.width * .18f, size.height * .08f),
            size = Size(size.width * .64f, size.height * .84f),
            style = Stroke(stroke)
        )
        val check = Path().apply {
            moveTo(size.width * .34f, size.height * .57f)
            lineTo(size.width * .46f, size.height * .68f)
            lineTo(size.width * .68f, size.height * .43f)
        }
        drawPath(check, color, style = Stroke(stroke))
    }
}
