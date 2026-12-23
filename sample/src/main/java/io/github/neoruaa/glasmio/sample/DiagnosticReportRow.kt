package io.github.neoruaa.glasmio.sample

import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun GlasmioDiagnosticReportRow() {
    val context = LocalContext.current
    var report by remember { mutableStateOf<String?>(null) }
    val lab = LocalWaterLab.current
    if (lab != null) {
        GlasmioListRow(
            "Run full benchmark",
            subtitle = "In-app touch & state stress · Light + Dark · Slow + Rapid · every control · local report",
            showTopSeparator = true,
            showDisclosure = true,
            onClick = {
                lab.realTouch = true
                lab.running = true
            },
        )
    }
    GlasmioListRow(
        "Create diagnostic report",
        subtitle = "Local device and rendering baseline; nothing uploads automatically",
        showTopSeparator = true,
        showDisclosure = true,
        onClick = { report = collectDiagnosticReport(context) },
    )
    report?.let { contents -> WaterReportDialog(contents) { report = null } }
}

private fun saveReportToDownloads(context: android.content.Context, contents: String): String? {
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

@Composable
internal fun WaterReportDialog(contents: String, close: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    androidx.compose.runtime.key(contents) {
        AlertDialog(
            onDismissRequest = { close() },
            title = { Text("Local diagnostic report") },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text(contents)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val saved = saveReportToDownloads(context, contents)
                        val msg = if (saved != null) "Saved to $saved" else "Save failed — use Copy or Share"
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }) { Text("Save .txt") }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(contents))
                        Toast.makeText(context, "Report copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                    TextButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Water diagnostic report")
                            putExtra(Intent.EXTRA_TEXT, contents)
                        }
                        context.startActivity(Intent.createChooser(send, "Share diagnostic report"))
                        close()
                    }) { Text("Share") }
                }
            },
            dismissButton = {
                TextButton(onClick = { close() }) { Text("Close") }
            },
        )
    }
}
