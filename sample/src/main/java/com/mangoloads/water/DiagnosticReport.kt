package com.mangoloads.water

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
import io.github.neoruaa.glasmio.glass.render.GlassTelemetry
import io.github.neoruaa.glasmio.glass.render.GlassTelemetrySnapshot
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
    val blockingGcCount: String = "unavailable",
    val blockingGcTimeMs: String = "unavailable",
    val nativeHeapSizeMb: Long? = null,
    val nativeHeapFreeMb: Long? = null,
    val hardware: String = "unknown",
    val socModel: String = "unknown",
    val board: String = "unknown",
    val dalvikPssKb: Int? = null,
    val nativePssKb: Int? = null,
    val javaHeapPssKb: Long? = null,
    val nativeHeapPssKb: Long? = null,
    val graphicsPssKb: Long? = null,
    val codePssKb: Long? = null,
    val stackPssKb: Long? = null,
    val privateOtherPssKb: Long? = null,
    val systemPssKb: Long? = null,
    val totalPssKb: Long? = null,
    val artAllocBytes: Long? = null,
    val artFreedBytes: Long? = null,
    val fieldTextureAllocs: Long = 0L,
    val fieldTextureBytes: Long = 0L,
    val fieldTextureUploadsSkipped: Long = 0L,
    val shaderPoolHits: Long = 0L,
    val shaderPoolMisses: Long = 0L,
    val shaderAuxHits: Long = 0L,
    val shaderAuxMisses: Long = 0L,
    val glassTelemetry: GlassTelemetrySnapshot = GlassTelemetrySnapshot(),
    val cascadeStats: CascadeStats = CascadeStats(),
    val checkpoints: List<CheckpointRecord> = emptyList(),
    val isolationResults: List<MenuIsolationResult> = emptyList(),
    val cascadeIsolationResults: List<CascadeLeakIsolationResult> = emptyList(),
    val submenuIsolationResults: List<SubmenuIsolationResult> = emptyList(),
    val profilerStatus: String? = null,
    val userMenuTraces: List<MenuOpenTrace> = emptyList(),
    val procSelf: ProcSelfMetrics = ProcSelfMetrics(),
    val verdicts: List<BudgetVerdict> = emptyList(),
    val leakAnalysis: LeakAnalysis = LeakAnalysis(),
    val baselineDiff: BaselineDiff? = null,
    val sfVarCalls: Long = 0L,
    val sfVarHits: Long = 0L,
    val sfVarFallbacks: Long = 0L,
    val sfGlyphHits: Long = 0L,
)

internal fun formatDiagnosticReport(snapshot: DiagnosticSnapshot): String = buildString {
    appendLine("WATER LOCAL DIAGNOSTIC REPORT v8")
    appendLine("This report is generated on-device after a user action. No automatic upload.")
    appendLine()
    append(DiagnosticAnalyzer.formatAiDigest(snapshot))
    appendLine()
    appendLine("MENU GLASS A/B ISOLATION (A=Full, B=NoMorph, C=NoFieldTex, D=NoGlassFX)")
    append(BenchmarkTelemetryStore.formatIsolationTable(snapshot.isolationResults))
    appendLine()
    appendLine("CASCADE SUBMENU LEAK A/B (isolates +libc_malloc growth across submenu opens)")
    append(BenchmarkTelemetryStore.formatCascadeIsolationTable(snapshot.cascadeIsolationResults))
    appendLine()
    appendLine("SUBMENU DEEP ISOLATION (pinpoints NavGlass, VarFont, FixedSize, Shadows, Overlay, ContentClip)")
    append(BenchmarkTelemetryStore.formatSubmenuIsolationTable(snapshot.submenuIsolationResults))
    snapshot.profilerStatus?.let { appendLine("api35_profiler_status=$it") }
    appendLine()
    appendLine("RECENT USER MENU OPENS (captures your actual menu open/close experience)")
    append(BenchmarkTelemetryStore.formatUserMenuTraces(snapshot.userMenuTraces))
    appendLine()
    appendLine("GLASS ENGINE COUNTERS (cumulative, zero-alloc)")
    val g = snapshot.glassTelemetry
    appendLine(
        "raw_shader_compiles=${g.rawShaderCompiles} raw_shader_compile_ms=${"%.2f".format(Locale.ROOT, g.rawShaderCompileNs / 1e6)} " +
            "menu_raw_compiles=${g.menuRawShaderCompiles} aux_evictions=${g.auxEvictions}",
    )
    appendLine(
        "nav_drw=${g.navGlassDraws} sub_nav_drw=${g.submenuNavGlassDraws} nav_rsz=${g.navGlassResizes} " +
            "nav_sh_fx=${g.navShadowEffectsCreated} " +
            "var_w(h=${g.menuWeightHits}/m=${g.menuWeightMisses}/tf=${g.menuWeightTypefacesCreated}) " +
            "sf_var(c=${snapshot.sfVarCalls}/h=${snapshot.sfVarHits}/fb=${snapshot.sfVarFallbacks}/gm=${snapshot.sfGlyphHits}) " +
            "path_op=${g.submenuPathCombines} " +
            "bd_node(c=${g.backdropNodesCreated}/d=${g.backdropNodesDetached}/live=${g.liveBackdropNodes}) " +
            "bd_rel=${g.backdropLayersReleased}",
    )
    appendLine("TOP SHADER COMPILE CALLERS (R8-safe AGSL label -> count, total ms, max ms)")
    append(io.github.neoruaa.glasmio.glass.render.GlassTelemetry.formatTopShaderCallers())
    appendLine("TOP 15 STAGE PHASE BREAKDOWN (p50/p95/max ms)")
    append(FrameDiagnostics.formatTopStagePhases(15))
    appendLine("TOP 10 WORST INDIVIDUAL FRAME SPIKES")
    append(FrameDiagnostics.worstSpikes())
    appendLine(
        "shpool=${g.shaderPoolHits}/${g.shaderPoolMisses} shaux=${g.shaderAuxHits}/${g.shaderAuxMisses} " +
            "render_fx=${g.renderEffectsCreated} blur_fx=${g.blurEffectsCreated} chain_fx=${g.chainEffectsCreated}",
    )
    appendLine(
        "sdf_builds=${g.sdfBuilds} (native=${g.sdfBuildNative} fallback=${g.sdfBuildFallback}) " +
            "sdf_ms=${"%.2f".format(Locale.ROOT, g.sdfBuildNs / 1e6)}",
    )
    appendLine(
        "field_allocs=${g.fieldBitmapsAllocated} field_replaced=${g.fieldBitmapsReplaced} field_cleared_null=${g.fieldBitmapsCleared} field_live=${g.liveFieldBitmaps} " +
            "field_mb=${"%.2f".format(Locale.ROOT, g.fieldBitmapBytes / (1024f * 1024f))} " +
            "field_skipped=${g.fieldUploadsSkipped} field_upload_ms=${"%.2f".format(Locale.ROOT, g.fieldUploadNs / 1e6)}",
    )
    appendLine(
        "morph_frames=${g.morphFramesDrawn} morph_draw_ms=${"%.2f".format(Locale.ROOT, g.morphDrawNs / 1e6)} " +
            "(mat=${"%.1f".format(Locale.ROOT, g.morphDrawMaterialNs / 1e6)} fg_rec=${"%.1f".format(Locale.ROOT, g.morphDrawFgRecordNs / 1e6)} " +
            "portal=${"%.1f".format(Locale.ROOT, g.morphDrawPortalNs / 1e6)} src_fg=${"%.1f".format(Locale.ROOT, g.morphDrawSourceFgNs / 1e6)}) " +
            "morph_peak_ms=${"%.2f".format(Locale.ROOT, g.morphPeakDrawNs / 1e6)} " +
            "morph_src_rec=${g.morphSourceRecordings} morph_portal_draws=${g.morphPortalDraws} " +
            "morph_rend_created=${g.morphRenderersCreated} morph_rend_released=${g.morphRenderersReleased} live=${g.liveMorphRenderers}",
    )
    val c = snapshot.cascadeStats
    if (c.nativeSlopeMbPerOpen != null) {
        appendLine(
            "cascade_delta slope_mb_per_open=${"%.2f".format(Locale.ROOT, c.nativeSlopeMbPerOpen)} " +
                "libc_malloc_delta_mb=${c.libcMallocDeltaMb?.let { "%.1f".format(Locale.ROOT, it) } ?: "na"} " +
                "dev_mali_delta_mb=${c.devMaliDeltaMb?.let { "%.1f".format(Locale.ROOT, it) } ?: "na"} " +
                "raw_shader_delta=${c.rawShaderCompilesDelta ?: "na"} " +
                "shpool_misses_after_first=${c.shpoolMissesAfterFirst ?: "na"} " +
                "live_rend=${c.liveRenderersAtEnd ?: "na"}",
        )
    }
    appendLine()
    appendLine("PER-ELEMENT BUDGET TABLE (60 Hz target = 16.67 ms)")
    if (snapshot.verdicts.isEmpty()) {
        appendLine("no per-group verdicts recorded yet")
    } else {
        snapshot.verdicts.sortedByDescending { it.sumOverrunMs }.forEach { v ->
            appendLine(
                "${v.name} [${v.grade}] late=${v.lateCount}/${v.sampleCount} " +
                    "sum=${"%.1f".format(Locale.ROOT, v.sumOverrunMs)}ms " +
                    "p95=${"%.2f".format(Locale.ROOT, v.p95Ms)}ms " +
                    "p99=${"%.2f".format(Locale.ROOT, v.p99Ms)}ms " +
                    "max=${"%.1f".format(Locale.ROOT, v.maxRawMs)}ms " +
                    "cmd_max=${"%.1f".format(Locale.ROOT, v.cmdMaxMs)}ms " +
                    "gpu_max=${"%.1f".format(Locale.ROOT, v.gpuMaxMs)}ms",
            )
        }
    }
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
    appendLine("hardware=${snapshot.hardware}; soc_model=${snapshot.socModel}; board=${snapshot.board}")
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
    appendLine("MEMORY, PROC, SMAPS & TOP MAPPINGS")
    appendLine("memory_class_mb=${snapshot.memoryClassMb}; large_memory_class_mb=${snapshot.largeMemoryClassMb}")
    appendLine("system_available_mb=${snapshot.systemAvailableMb}; system_low_memory=${snapshot.systemLowMemory}")
    appendLine("process_pss_kb=${snapshot.processPssKb}")
    if (snapshot.dalvikPssKb != null || snapshot.nativePssKb != null || snapshot.totalPssKb != null) {
        appendLine(
            "pss_breakdown_kb dalvik=${snapshot.dalvikPssKb ?: "na"} native=${snapshot.nativePssKb ?: "na"} " +
                "java_heap=${snapshot.javaHeapPssKb ?: "na"} " +
                "native_heap=${snapshot.nativeHeapPssKb ?: "na"} " +
                "graphics=${snapshot.graphicsPssKb ?: "na"} " +
                "code=${snapshot.codePssKb ?: "na"} " +
                "stack=${snapshot.stackPssKb ?: "na"} " +
                "private_other=${snapshot.privateOtherPssKb ?: "na"} " +
                "system=${snapshot.systemPssKb ?: "na"} " +
                "total_pss=${snapshot.totalPssKb ?: "na"}",
        )
    }
    appendLine("java_heap_used_mb=${snapshot.javaHeapUsedMb}; java_heap_max_mb=${snapshot.javaHeapMaxMb}")
    appendLine(
        "native_heap_used_mb=${snapshot.nativeHeapUsedMb}; " +
            "native_heap_size_mb=${snapshot.nativeHeapSizeMb?.toString() ?: "unavailable"}; " +
            "native_heap_free_mb=${snapshot.nativeHeapFreeMb?.toString() ?: "unavailable"}",
    )
    appendLine(
        "process_cpu_ms=${snapshot.processCpuMs?.toString() ?: "unavailable"}; " +
            "gc_count=${snapshot.gcCount}; gc_time_ms=${snapshot.gcTimeMs}; " +
            "blocking_gc_count=${snapshot.blockingGcCount}; blocking_gc_time_ms=${snapshot.blockingGcTimeMs}",
    )
    snapshot.artAllocBytes?.let { alloc ->
        val freed = snapshot.artFreedBytes ?: 0L
        appendLine(
            "art_alloc_mb=${"%.1f".format(Locale.ROOT, alloc / (1024f * 1024f))} " +
                "art_freed_mb=${"%.1f".format(Locale.ROOT, freed / (1024f * 1024f))}",
        )
    }
    appendLine(
        "field_texture_allocs=${snapshot.fieldTextureAllocs} " +
            "field_texture_mb=${"%.1f".format(Locale.ROOT, snapshot.fieldTextureBytes / (1024f * 1024f))} " +
            "uploads_skipped=${snapshot.fieldTextureUploadsSkipped}",
    )
    appendLine(
        "shader_pool_hits=${snapshot.shaderPoolHits} shader_pool_misses=${snapshot.shaderPoolMisses} " +
            "aux_hits=${snapshot.shaderAuxHits} aux_misses=${snapshot.shaderAuxMisses}",
    )
    if (snapshot.checkpoints.isNotEmpty()) {
        appendLine("CHECKPOINT MEMORY, PROC & GLASS DELTAS")
        snapshot.checkpoints.forEach { cp ->
            appendLine(
                "${cp.name} t=${cp.elapsedMs}ms " +
                    "nat=${"%.1f".format(Locale.ROOT, cp.nativeBytes / (1024f * 1024f))}MB(${"%+.1f".format(Locale.ROOT, cp.nativeDeltaMb)}) " +
                    "pss=${cp.pssKb / 1024}MB gfx=${cp.graphicsPssKb / 1024}MB " +
                    "malloc=${"%.1f".format(Locale.ROOT, cp.libcMallocMb)}MB mali=${"%.1f".format(Locale.ROOT, cp.devMaliMb)}MB " +
                    "raw_sh=${cp.rawShaderCompiles}(${"%.0f".format(Locale.ROOT, cp.shaderCompileMs)}ms) " +
                    "shpool=${cp.shpoolHits}/${cp.shpoolMisses} shaux=${cp.shauxHits}/${cp.shauxMisses} " +
                    "field=${cp.fieldAllocs}(${"%.1f".format(Locale.ROOT, cp.fieldMb)}MB) " +
                    "sdf=${cp.sdfBuilds}(${"%.0f".format(Locale.ROOT, cp.sdfBuildMs)}ms) " +
                    "fx=${cp.renderEffects} morph=${cp.morphFrames}f/${"%.0f".format(Locale.ROOT, cp.morphDrawMs)}ms " +
                    "live_rend=${cp.liveMorphRenderers} fd=${cp.openFd}",
            )
        }
    }
    val proc = snapshot.procSelf
    if (proc.statusKb.isNotEmpty()) {
        appendLine("proc_status=" + proc.statusKb.entries.joinToString(" ") { "${it.key}=${it.value}" })
    }
    if (proc.smapsRollupKb.isNotEmpty()) {
        appendLine("proc_smaps_rollup_kb=" + proc.smapsRollupKb.entries.joinToString(" ") { "${it.key}=${it.value}" })
    }
    appendLine("proc_open_fd=${if (proc.openFdCount >= 0) proc.openFdCount else "unavailable"}")
    if (proc.topMappings.isNotEmpty()) {
        appendLine("top_mappings_vm_mb=" + proc.topMappings.joinToString(", ") {
            "${it.label}:${"%.1f".format(Locale.ROOT, it.bytes / (1024f * 1024f))}"
        })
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

internal fun collectDiagnosticSnapshot(context: Context): DiagnosticSnapshot {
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
    val debugMem = runCatching { Debug.MemoryInfo().also { Debug.getMemoryInfo(it) } }.getOrNull()
    val allocBytes = runCatching { Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull() }.getOrNull()
    val freedBytes = runCatching { Debug.getRuntimeStat("art.gc.bytes-freed")?.toLongOrNull() }.getOrNull()
    val frameSnapshot = FrameDiagnostics.snapshot()
    val verdicts = FrameDiagnostics.groupSummaries()
    val checkpoints = BenchmarkTelemetryStore.checkpoints()
    val cascade = BenchmarkTelemetryStore.cascadeStats(checkpoints)
    val glass = GlassTelemetry.snapshot()
    val leakAnalysis = DiagnosticAnalyzer.analyzeLeaks(
        cascadeNativeSlopeMbPerOpen = cascade.nativeSlopeMbPerOpen,
        cascadeShpoolMissesAfterFirst = cascade.shpoolMissesAfterFirst,
        gcReclaimRatio = if (allocBytes != null && allocBytes > 0L && freedBytes != null) freedBytes.toFloat() / allocBytes.toFloat() else null,
        windowBalance = frameSnapshot.windowAttachCount - frameSnapshot.windowDetachCount,
        artAllocMb = allocBytes?.let { it / (1024f * 1024f) },
        maxCmdMs = verdicts.maxOfOrNull { it.cmdMaxMs },
    )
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
        framePerformance = frameSnapshot,
        buildType = if (isDebuggable) "debug" else "release",
        supportedRefreshHz = supportedRates,
        processCpuMs = Process.getElapsedCpuTime(),
        gcCount = Debug.getRuntimeStat("art.gc.gc-count") ?: "unavailable",
        gcTimeMs = Debug.getRuntimeStat("art.gc.gc-time") ?: "unavailable",
        blockingGcCount = Debug.getRuntimeStat("art.gc.blocking-gc-count") ?: "unavailable",
        blockingGcTimeMs = Debug.getRuntimeStat("art.gc.blocking-gc-time") ?: "unavailable",
        nativeHeapSizeMb = Debug.getNativeHeapSize() / (1024 * 1024),
        nativeHeapFreeMb = Debug.getNativeHeapFreeSize() / (1024 * 1024),
        hardware = Build.HARDWARE ?: "unknown",
        socModel = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else "unknown",
        board = Build.BOARD ?: "unknown",
        dalvikPssKb = debugMem?.dalvikPss,
        nativePssKb = debugMem?.nativePss,
        javaHeapPssKb = debugMem?.getMemoryStat("summary.java-heap")?.toLongOrNull(),
        nativeHeapPssKb = debugMem?.getMemoryStat("summary.native-heap")?.toLongOrNull(),
        graphicsPssKb = debugMem?.getMemoryStat("summary.graphics")?.toLongOrNull(),
        codePssKb = debugMem?.getMemoryStat("summary.code")?.toLongOrNull(),
        stackPssKb = debugMem?.getMemoryStat("summary.stack")?.toLongOrNull(),
        privateOtherPssKb = debugMem?.getMemoryStat("summary.private-other")?.toLongOrNull(),
        systemPssKb = debugMem?.getMemoryStat("summary.system")?.toLongOrNull(),
        totalPssKb = debugMem?.getMemoryStat("summary.total-pss")?.toLongOrNull(),
        artAllocBytes = allocBytes,
        artFreedBytes = freedBytes,
        fieldTextureAllocs = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.bitmapsAllocated.get(),
        fieldTextureBytes = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.bitmapBytesAllocated.get(),
        fieldTextureUploadsSkipped = io.github.neoruaa.glasmio.glass.LiquidMenuFieldTexture.uploadsSkipped.get(),
        shaderPoolHits = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.poolHits.get(),
        shaderPoolMisses = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.poolMisses.get(),
        shaderAuxHits = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.auxHits.get(),
        shaderAuxMisses = io.github.neoruaa.glasmio.glass.render.SharedRuntimeShaderPool.auxMisses.get(),
        glassTelemetry = glass,
        cascadeStats = cascade,
        checkpoints = checkpoints,
        isolationResults = BenchmarkTelemetryStore.isolationResults(),
        cascadeIsolationResults = BenchmarkTelemetryStore.cascadeIsolationResults(),
        submenuIsolationResults = BenchmarkTelemetryStore.submenuIsolationResults(),
        userMenuTraces = BenchmarkTelemetryStore.userMenuTraces(),
        procSelf = ProcSelfReader.read(),
        verdicts = verdicts,
        leakAnalysis = leakAnalysis,
        sfVarCalls = io.github.neoruaa.glasmio.icons.SfSymbolTelemetry.variationFontCalls.get(),
        sfVarHits = io.github.neoruaa.glasmio.icons.SfSymbolTelemetry.variationPaintHits.get(),
        sfVarFallbacks = io.github.neoruaa.glasmio.icons.SfSymbolTelemetry.variationFallbackCalls.get(),
        sfGlyphHits = io.github.neoruaa.glasmio.icons.SfSymbolTelemetry.glyphMetricsHits.get(),
    )
    val baseline = DiagnosticBaselineStore.load(context)
    return if (baseline != null) {
        snapshot.copy(baselineDiff = DiagnosticBaselineStore.computeDiff(baseline, snapshot))
    } else {
        snapshot
    }
}

internal fun collectDiagnosticReport(context: Context): String =
    formatDiagnosticReport(collectDiagnosticSnapshot(context))
