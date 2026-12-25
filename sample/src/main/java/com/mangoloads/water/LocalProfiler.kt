package com.mangoloads.water

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.os.ProfilingManager
import android.os.ProfilingResult
import android.widget.Toast
import androidx.annotation.RequiresApi
import java.io.File
import java.util.concurrent.Executors

/**
 * Opt-in local API 35+ Android ProfilingManager wrapper.
 * Strictly local to app-private filesDir/profiles; never uploads or leaves the device.
 */
internal object LocalProfiler {
    private val executor = Executors.newSingleThreadExecutor()

    fun requestNativeHeapProfile(context: Context, onStatus: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 35) {
            onStatus("Native heap profiling requires Android 15 (API 35+)")
            return
        }
        request(context, ProfilingManager.PROFILING_TYPE_HEAP_PROFILE, "heap", onStatus)
    }

    fun requestSystemTrace(context: Context, onStatus: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 35) {
            onStatus("System trace requires Android 15 (API 35+)")
            return
        }
        request(context, ProfilingManager.PROFILING_TYPE_SYSTEM_TRACE, "trace", onStatus)
    }

    @RequiresApi(35)
    private fun request(
        context: Context,
        profilingType: Int,
        tag: String,
        onStatus: (String) -> Unit,
    ) {
        val appContext = context.applicationContext
        val pm = appContext.getSystemService(ProfilingManager::class.java)
        if (pm == null) {
            onStatus("ProfilingManager unavailable on this device")
            return
        }
        runCatching {
            val outDir = File(appContext.filesDir, "profiles").apply { mkdirs() }
            pm.requestProfiling(
                profilingType,
                null,
                "water-$tag",
                CancellationSignal(),
                executor,
            ) { result: ProfilingResult ->
                val message = if (result.errorCode == ProfilingResult.ERROR_NONE) {
                    val path = result.resultFilePath
                    val file = path?.let { File(it) }
                    val sizeKb = if (file != null && file.exists()) {
                        val dest = File(outDir, file.name)
                        if (file.absolutePath != dest.absolutePath) {
                            runCatching { file.copyTo(dest, overwrite = true) }
                        }
                        file.length() / 1024L
                    } else -1L
                    val safeName = file?.name ?: "profile"
                    "Saved local $tag ($safeName, ${if (sizeKb >= 0) "${sizeKb}KB" else "unknown size"})"
                } else {
                    "Profiler returned code ${result.errorCode}"
                }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
                    onStatus(message)
                }
            }
            onStatus("Started local $tag capture — reproduce menu lag now")
        }.onFailure { err ->
            onStatus("Profiler unavailable (${err.javaClass.simpleName})")
        }
    }
}
