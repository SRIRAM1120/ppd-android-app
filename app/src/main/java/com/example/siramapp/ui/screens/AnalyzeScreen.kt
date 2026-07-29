package com.example.siramapp.ui.screens

import android.content.Intent
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.DocumentInputPolicy
import com.example.siramapp.data.SelectedDocument
import com.example.siramapp.data.SyncedDataset
import com.example.siramapp.ui.components.BottomNavBar

private val SlateBackground = Color(0xFFF8FAFC)
private val SlateInk = Color(0xFF0F172A)
private val SlateMuted = Color(0xFF64748B)
private val SlateBorder = Color(0xFFCBD5E1)
private val Cobalt = Color(0xFF1D4ED8)

@Composable
fun AnalyzeScreen(
    datasets: List<SyncedDataset>,
    onAnalyzeClicked: (SelectedDocument, String) -> Unit,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pickerMimeTypes = arrayOf("*/*")
    var selectedDocument by remember { mutableStateOf<SelectedDocument?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        val resolver = context.contentResolver
        var fileName = "laboratory-document"
        var sizeBytes = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
        if (sizeBytes <= 0L) {
            sizeBytes = runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
        }
        if (sizeBytes <= 0L) {
            sizeBytes = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total >= DocumentInputPolicy.MAX_BYTES) break
                    }
                    total
                } ?: 0L
            }.getOrDefault(0L)
        }

        val contentType = DocumentInputPolicy.contentTypeFor(fileName)
        when {
            contentType == null -> Toast.makeText(
                context,
                "Choose a PDF, image, text, CSV, Excel, or Word file.",
                Toast.LENGTH_LONG
            ).show()

            sizeBytes !in 1 until DocumentInputPolicy.MAX_BYTES -> Toast.makeText(
                context,
                "The file must be larger than 0 bytes and smaller than " +
                    "${DocumentInputPolicy.MAX_MEGABYTES} MB.",
                Toast.LENGTH_LONG
            ).show()

            else -> {
                runCatching {
                    resolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                selectedDocument = SelectedDocument(
                    uri = uri,
                    fileName = fileName,
                    contentType = contentType,
                    sizeBytes = sizeBytes
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Bias Lab",
                color = SlateInk,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "AI laboratory document analysis",
                color = SlateMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .background(Color.White, RoundedCornerShape(20.dp))
                    .border(
                        width = 2.dp,
                        color = SlateBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable {
                        picker.launch(pickerMimeTypes)
                    }
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MedicalDocumentIcon()
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Select a lab report or health document",
                    color = SlateInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 25.sp
                )
                Text(
                    text = "PDF, image, TXT, CSV, XLS, XLSX, DOC, or DOCX - maximum " +
                        "${DocumentInputPolicy.MAX_MEGABYTES} MB",
                    color = SlateMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = {
                        picker.launch(pickerMimeTypes)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Cobalt,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (selectedDocument == null) "Browse Files" else "Change File",
                        fontWeight = FontWeight.Bold
                    )
                }
                selectedDocument?.let { document ->
                    Text(
                        text = "Selected: ${document.fileName}",
                        color = SlateMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            selectedDocument?.let { document ->
                Button(
                    onClick = {
                        onAnalyzeClicked(document, "Automatic Laboratory Analysis")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Cobalt,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Analyze Document", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Documents are read locally. Original files, filenames, paths, " +
                        "bytes, and URLs are never saved.",
                    color = SlateMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (datasets.isNotEmpty()) {
                Text(
                    text = "Dataset history",
                    color = SlateInk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp)
                )
                datasets.take(5).forEach { dataset ->
                    Text(
                        text = dataset.fileName.ifBlank { dataset.id },
                        color = SlateMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(80.dp))
        }

        BottomNavBar(
            selectedIndex = 1,
            onTabSelected = onTabSelected,
            modifier = Modifier.align(Alignment.BottomCenter),
            containerColor = SlateBackground,
            dividerColor = SlateBorder,
            selectedColor = Cobalt,
            unselectedColor = SlateMuted
        )
    }
}

@Composable
private fun MedicalDocumentIcon() {
    Box(
        modifier = Modifier
            .size(76.dp)
            .background(Color(0xFFEFF6FF), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(42.dp)) {
            val stroke = Stroke(
                width = 2.5.dp.toPx(),
                pathEffect = PathEffect.cornerPathEffect(2.dp.toPx())
            )
            drawRoundRect(
                color = Cobalt,
                topLeft = Offset(size.width * 0.18f, size.height * 0.08f),
                size = Size(size.width * 0.64f, size.height * 0.84f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
                style = stroke
            )
            drawLine(
                color = Cobalt,
                start = Offset(size.width * 0.32f, size.height * 0.38f),
                end = Offset(size.width * 0.68f, size.height * 0.38f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Cobalt,
                start = Offset(size.width * 0.32f, size.height * 0.55f),
                end = Offset(size.width * 0.68f, size.height * 0.55f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Cobalt,
                start = Offset(size.width * 0.32f, size.height * 0.72f),
                end = Offset(size.width * 0.56f, size.height * 0.72f),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
