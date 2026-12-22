package io.github.neoruaa.glasmio.sample

import android.content.Intent
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioListRow

@Composable
internal fun GlasmioDiagnosticReportRow() {
    val context = LocalContext.current
    var report by remember { mutableStateOf<String?>(null) }
    val lab = LocalWaterLab.current
    if (lab != null) {
        GlasmioListRow(
            "Run real-touch stress benchmark",
            subtitle = "In-app simulated touch (no Accessibility needed) · drags, reversals, holds, cascades, sheets, lists & colors",
            showTopSeparator = true,
            showDisclosure = true,
            onClick = {
                lab.realTouch = true
                lab.running = true
            },
        )
        GlasmioListRow(
            "Run scripted benchmark (Compare 110)",
            subtitle = "Historical scripted pass · catalog, menus, sliders, sheets, switch and colors",
            showTopSeparator = true,
            showDisclosure = true,
            onClick = {
                lab.realTouch = false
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

@Composable
internal fun WaterReportDialog(contents: String, close: () -> Unit) {
    val context = LocalContext.current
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
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Water diagnostic report")
                        putExtra(Intent.EXTRA_TEXT, contents)
                    }
                    context.startActivity(Intent.createChooser(send, "Share diagnostic report"))
                    close()
                }) { Text("Share manually") }
            },
            dismissButton = {
                TextButton(onClick = { close() }) { Text("Close") }
            },
        )
    }
}
