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
    GlasmioListRow(
        "Create diagnostic report",
        subtitle = "Local device and rendering baseline; nothing uploads automatically",
        showTopSeparator = true,
        showDisclosure = true,
        onClick = { report = collectDiagnosticReport(context) },
    )
    report?.let { contents ->
        AlertDialog(
            onDismissRequest = { report = null },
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
                    report = null
                }) { Text("Share manually") }
            },
            dismissButton = {
                TextButton(onClick = { report = null }) { Text("Close") }
            },
        )
    }
}
