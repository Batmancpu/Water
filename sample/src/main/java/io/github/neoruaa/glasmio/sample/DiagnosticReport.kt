package io.github.neoruaa.glasmio.sample

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.view.WindowManager
import java.util.Locale

internal data class DiagnosticSnapshot(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val apiLevel: Int,
    val abis: String,
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val density: Float,
    val fontScale: Float,
    val refreshRateHz: Float?,
    val runtimeShaderPlatformEligible: Boolean,
    val memoryClassMb: Int,
    val largeMemoryClassMb: Int,
    val systemAvailableMb: Long,
    val systemLowMemory: Boolean,
    val processPssKb: Long,
    val javaHeapUsedMb: Long,
    val javaHeapMaxMb: Long,
    val nativeHeapUsedMb: Long,
    val thermalStatus: String,
    val batteryPercent: Int?,
    val charging: Boolean?,
    val requestedPermissions: List<String>,
    val framePerformance: FramePerformanceSnapshot,
    val buildType: String = "unknown",
    val supportedRefreshHz: String = "unavailable",
    val processCpuMs: Long? = null,
    val gcCount: String = "unavailable",
    val gcTimeMs: String = "unavailable",
    val nativeHeapSizeMb: Long? = null,
)

internal fun formatDiagnosticReport(snapshot: DiagnosticSnapshot): String = buildString {
    appendLine("WATER / GLASMIO LOCAL DIAGNOSTIC REPORT v3")
    appendLine("This report is generated on-device after a user action. No automatic upload.")
    appendLine()
    appendLine("APP")
    appendLine("package=${snapshot.packageName}")
    appendLine("version=${snapshot.versionName} (${snapshot.versionCode})")
    appendLine("build_type=${snapshot.buildType}")
    appendLine("android=${snapshot.androidRelease} (API ${snapshot.apiLevel})")
    appendLine("abi=${snapshot.abis}")
    appendLine()
    appendLine("DEVICE AND DISPLAY")
    appendLine("manufacturer_model=${snapshot.manufacturer} ${snapshot.model}")
    appendLine("window_px=${snapshot.widthPx}x${snapshot.heightPx}")
    appendLine("density_dpi=${snapshot.densityDpi}; density=${"%.2f".format(Locale.ROOT, snapshot.density)}")
    appendLine("font_scale=${"%.2f".format(Locale.ROOT, snapshot.fontScale)}")
    appendLine("display_refresh_hz=${snapshot.refreshRateHz?.let { "%.1f".format(Locale.ROOT, it) } ?: "unavailable"}")
    appendLine("display_supported_refresh_hz=${snapshot.supportedRefreshHz}")
    appendLine()
    appendLine("RENDERING")
    appendLine("AGSL_platform_eligible=${snapshot.runtimeShaderPlatformEligible} (driver execution path requires device validation)")
    val socModel = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else "unknown"
    appendLine("hardware=${android.os.Build.HARDWARE}; soc_model=$socModel; board=${android.os.Build.BOARD}")
    appendLine()
    appendLine("WINDOW FRAME PACING (combined samples, not display FPS; groups sorted by total positive overrun)")
    val frames = snapshot.framePerformance
    if (frames.sampleCount == 0) {
        appendLine("frame_metrics=unavailable; enable FPS Counter and repeat the checklist first")
    } else {
        appendLine("sample_count=${frames.sampleCount} (bounded recent sample; first_draws=${frames.firstDrawCount})")
        appendLine("refresh_hz_range=${frames.minRefreshHz?.let { "%.1f".format(Locale.ROOT, it) } ?: "unavailable"}-${frames.maxRefreshHz?.let { "%.1f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("active_frame_p50_ms=${frames.p50Ms?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("active_frame_p95_ms=${frames.p95Ms?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("active_frame_p99_ms=${frames.p99Ms?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("overrun_p95_ms=${frames.overrunP95Ms?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}; overrun_max_ms=${frames.overrunMaxMs?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("frame_deadline_miss_percent=${frames.deadlineMissPercent?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("longest_late_streak=${frames.longestLateStreak}; max_active_gap_ms=${frames.maxGapMs?.let { "%.2f".format(Locale.ROOT, it) } ?: "unavailable"}")
        appendLine("windows attach=${frames.windowAttachCount} detach=${frames.windowDetachCount} active=${frames.activeWindowCount}")
    }
    if (frames.breakdown.isNotEmpty()) appendLine(frames.breakdown)
    appendLine("Phase percentiles are independent (do not sum). Worst row fields belong to one frame.")
    appendLine("source=Activity and sheet Window metrics during opt-in monitoring. First draws separate. OS delay includes scheduling.")
    appendLine("These values include pipeline-budget normalization; they are not GPU-only timings.")
    appendLine()
    appendLine("MEMORY, CPU, AND THERMAL")
    appendLine("memory_class_mb=${snapshot.memoryClassMb}; large_memory_class_mb=${snapshot.largeMemoryClassMb}")
    appendLine("system_available_mb=${snapshot.systemAvailableMb}; system_low_memory=${snapshot.systemLowMemory}")
    appendLine("process_pss_kb=${snapshot.processPssKb}")
    runCatching {
        val memInfo = android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
        appendLine(
            "pss_breakdown_kb dalvik=${memInfo.dalvikPss} native=${memInfo.nativePss} " +
                "java_heap=${memInfo.getMemoryStat("summary.java-heap") ?: "na"} " +
                "native_heap=${memInfo.getMemoryStat("summary.native-heap") ?: "na"} " +
                "graphics=${memInfo.getMemoryStat("summary.graphics") ?: "na"} " +
                "code=${memInfo.getMemoryStat("summary.code") ?: "na"} " +
                "stack=${memInfo.getMemoryStat("summary.stack") ?: "na"} " +
                "private_other=${memInfo.getMemoryStat("summary.private-other") ?: "na"} " +
                "system=${memInfo.getMemoryStat("summary.system") ?: "na"} " +
                "total_pss=${memInfo.getMemoryStat("summary.total-pss") ?: "na"}"
        )
    }
    appendLine("java_heap_used_mb=${snapshot.javaHeapUsedMb}; java_heap_max_mb=${snapshot.javaHeapMaxMb}")
    appendLine("native_heap_used_mb=${snapshot.nativeHeapUsedMb}; native_heap_size_mb=${snapshot.nativeHeapSizeMb?.toString() ?: "unavailable"}")
    appendLine("process_cpu_ms=${snapshot.processCpuMs?.toString() ?: "unavailable"}; gc_count=${snapshot.gcCount}; gc_time_ms=${snapshot.gcTimeMs}")
    runCatching {
        val allocBytes = android.os.Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull() ?: -1L
        val freedBytes = android.os.Debug.getRuntimeStat("art.gc.bytes-freed")?.toLongOrNull() ?: -1L
        if (allocBytes >= 0L) {
            appendLine(
                "art_alloc_mb=${"%.1f".format(Locale.ROOT, allocBytes / (1024f * 1024f))} " +
                    "art_freed_mb=${"%.1f".format(Locale.ROOT, freedBytes / (1024f * 1024f))}"
            )
        }
    }
    runCatching {
        val allocs = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.bitmapsAllocated.get()
        val bytes = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.bitmapBytesAllocated.get()
        val skipped = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.uploadsSkipped.get()
        val hits = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.poolHits.get()
        val misses = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.poolMisses.get()
        val auxHits = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.auxHits.get()
        val auxMisses = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.auxMisses.get()
        appendLine("field_texture_allocs=$allocs field_texture_mb=${"%.1f".format(Locale.ROOT, bytes / (1024f * 1024f))} uploads_skipped=$skipped")
        appendLine("shader_pool_hits=$hits shader_pool_misses=$misses aux_hits=$auxHits aux_misses=$auxMisses")
    }
    appendLine("thermal_status=${snapshot.thermalStatus}")
    appendLine()
    appendLine("POWER")
    appendLine("battery_percent=${snapshot.batteryPercent?.toString() ?: "unavailable"}")
    appendLine("charging=${snapshot.charging?.toString() ?: "unavailable"}")
    appendLine()
    appendLine("APP PERMISSIONS")
    if (snapshot.requestedPermissions.isEmpty()) appendLine("none") else snapshot.requestedPermissions.sorted().forEach { appendLine(it) }
    appendLine()
    appendLine("Timings are milliseconds. Raw includes pipeline overlap. Worst row fields belong to one frame.")
    appendLine("Lost callbacks are missing measurements. Sparse idle draws do not measure animation speed.")
    appendLine("LIMITS")
    appendLine("No unique device identifiers, user content, audio, clipboard, URLs, installed-app inventory, or sensor history are collected.")
    appendLine("Android does not expose every GPU counter or battery-cell/thermal sensor to ordinary apps. Unavailable values are not inferred.")
    appendLine("A single snapshot is a baseline, not proof that future software or temperature changes cannot affect performance.")
}

internal fun collectDiagnosticReport(context: Context): String {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val metrics = context.resources.displayMetrics
    val bounds = windowManager.currentWindowMetrics.bounds
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
    val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val supportedRates = context.display?.supportedModes
        ?.map { "%.1f".format(Locale.ROOT, it.refreshRate) }
        ?.distinct()
        ?.joinToString(",")
        ?: "unavailable"
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val runtime = Runtime.getRuntime()
    val heapUsed = runtime.totalMemory() - runtime.freeMemory()
    val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
    val thermal = if (Build.VERSION.SDK_INT >= 29) when (powerManager.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "none"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
        else -> "unknown"
    } else "unavailable"
    val snapshot = DiagnosticSnapshot(
        packageName = context.packageName,
        versionName = packageInfo.versionName ?: "unknown",
        versionCode = packageInfo.longVersionCode,
        manufacturer = Build.MANUFACTURER,
        model = Build.MODEL,
        androidRelease = Build.VERSION.RELEASE ?: "unknown",
        apiLevel = Build.VERSION.SDK_INT,
        abis = Build.SUPPORTED_ABIS.joinToString(","),
        widthPx = bounds.width(),
        heightPx = bounds.height(),
        densityDpi = metrics.densityDpi,
        density = metrics.density,
        fontScale = context.resources.configuration.fontScale,
        refreshRateHz = context.display?.refreshRate,
        runtimeShaderPlatformEligible = Build.VERSION.SDK_INT >= 33,
        memoryClassMb = activityManager.memoryClass,
        largeMemoryClassMb = activityManager.largeMemoryClass,
        systemAvailableMb = memoryInfo.availMem / (1024 * 1024),
        systemLowMemory = memoryInfo.lowMemory,
        processPssKb = Debug.getPss(),
        javaHeapUsedMb = heapUsed / (1024 * 1024),
        javaHeapMaxMb = runtime.maxMemory() / (1024 * 1024),
        nativeHeapUsedMb = Debug.getNativeHeapAllocatedSize() / (1024 * 1024),
        thermalStatus = thermal,
        batteryPercent = batteryPercent,
        charging = if (status >= 0) status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL else null,
        requestedPermissions = packageInfo.requestedPermissions?.toList().orEmpty(),
        framePerformance = FrameDiagnostics.snapshot(),
        buildType = if (isDebuggable) "debug" else "release",
        supportedRefreshHz = supportedRates,
        processCpuMs = Process.getElapsedCpuTime(),
        gcCount = Debug.getRuntimeStat("art.gc.gc-count") ?: "unavailable",
        gcTimeMs = Debug.getRuntimeStat("art.gc.gc-time") ?: "unavailable",
        nativeHeapSizeMb = Debug.getNativeHeapSize() / (1024 * 1024),
    )
    return formatDiagnosticReport(snapshot)
}
