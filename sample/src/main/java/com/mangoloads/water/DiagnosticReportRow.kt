package com.mangoloads.water

import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun GlasmioDiagnosticReportRow() {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf<DiagnosticSnapshot?>(null) }
    var report by remember { mutableStateOf<String?>(null) }
    val lab = LocalWaterLab.current
    if (lab != null) {
        GlasmioListRow(
            "Start Full Diagnostic (One-Tap)",
            subtitle = "Runs EVERYTHING automatically: full touch stress + 4-way Menu Glass A/B + shader/proc profiler + auto-saves .txt report",
            showTopSeparator = true,
            showDisclosure = true,
            onClick = {
                lab.menuIsolationOnly = false
                lab.realTouch = true
                lab.running = true
            },
        )
    }
    var profilerStatus by remember { mutableStateOf("Optional · saves locally to app-private storage; never uploads") }
    GlasmioListRow(
        "Create diagnostic report",
        subtitle = "Instant local v5 snapshot with glass counters, shader callers, and recent menu opens",
        showTopSeparator = true,
        showDisclosure = true,
        onClick = {
            val collected = collectDiagnosticSnapshot(context)
            snapshot = collected
            report = formatDiagnosticReport(collected)
        },
    )
    if (Build.VERSION.SDK_INT >= 35) {
        GlasmioListRow(
            "Capture native heap profile (API 35+)",
            subtitle = profilerStatus,
            showTopSeparator = true,
            showDisclosure = true,
            onClick = { LocalProfiler.requestNativeHeapProfile(context) { profilerStatus = it } },
        )
        GlasmioListRow(
            "Capture system trace (API 35+)",
            subtitle = "Optional local Perfetto trace; no network",
            showTopSeparator = true,
            showDisclosure = true,
            onClick = { LocalProfiler.requestSystemTrace(context) { profilerStatus = it } },
        )
    }
    report?.let { contents ->
        WaterReportDialog(contents, snapshot = snapshot) {
            report = null
            snapshot = null
        }
    }
}

internal fun saveReportToDownloads(context: android.content.Context, contents: String): String? {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val fileName = "water-diagnostic-$stamp.txt"
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { it.write(contents.toByteArray(Charsets.UTF_8)) }
                ?: return null
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/$fileName"
        } else {
            val file = java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, fileName)
            file.writeText(contents, Charsets.UTF_8)
            file.absolutePath
        }
    }.getOrNull()
}

private fun extractAiDigest(contents: String): String {
    val start = contents.indexOf("=== AI DIGEST")
    if (start < 0) return contents
    val endMarker = "=== END AI DIGEST ==="
    val end = contents.indexOf(endMarker, start)
    return if (end >= 0) contents.substring(start, end + endMarker.length) else contents.substring(start)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WaterReportDialog(
    contents: String,
    snapshot: DiagnosticSnapshot? = null,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var hasBaseline by remember(context) { mutableStateOf(DiagnosticBaselineStore.load(context) != null) }
    androidx.compose.runtime.key(contents) {
        AlertDialog(
            onDismissRequest = { close() },
            title = { Text("Local diagnostic report v4") },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text(contents)
                }
            },
            confirmButton = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val digest = extractAiDigest(contents)
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Water AI Digest", digest)))
                        }
                        Toast.makeText(context, "AI Digest copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy AI Digest") }
                    TextButton(onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Water diagnostic report", contents)))
                        }
                        Toast.makeText(context, "Full report copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy Full") }
                    TextButton(onClick = {
                        val saved = saveReportToDownloads(context, contents)
                        val msg = if (saved != null) "Saved to $saved" else "Save failed — use Copy or Share"
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }) { Text("Save .txt") }
                    TextButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Water diagnostic report")
                            putExtra(Intent.EXTRA_TEXT, contents)
                        }
                        context.startActivity(Intent.createChooser(send, "Share diagnostic report"))
                        close()
                    }) { Text("Share") }
                    if (snapshot != null) {
                        TextButton(onClick = {
                            if (hasBaseline) {
                                DiagnosticBaselineStore.clear(context)
                                hasBaseline = false
                                Toast.makeText(context, "Baseline cleared", Toast.LENGTH_SHORT).show()
                            } else {
                                DiagnosticBaselineStore.save(context, snapshot)
                                hasBaseline = true
                                Toast.makeText(context, "Baseline saved", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(if (hasBaseline) "Clear Baseline" else "Set Baseline") }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { close() }) { Text("Close") }
            },
        )
    }
}
