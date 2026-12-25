package com.mangoloads.water

import io.github.neoruaa.glasmio.glass.render.GlassTelemetry
import io.github.neoruaa.glasmio.glass.render.GlassTelemetrySnapshot
import java.util.Locale

internal data class CheckpointRecord(
    val name: String,
    val elapsedMs: Long,
    val nativeBytes: Long,
    val nativeDeltaMb: Float,
    val pssKb: Long,
    val graphicsPssKb: Long,
    val libcMallocMb: Float,
    val devMaliMb: Float,
    val shpoolHits: Long,
    val shpoolMisses: Long,
    val shauxHits: Long,
    val shauxMisses: Long,
    val rawShaderCompiles: Long,
    val shaderCompileMs: Float,
    val fieldAllocs: Long,
    val fieldMb: Float,
    val sdfBuilds: Long,
    val sdfBuildMs: Float,
    val renderEffects: Long,
    val morphFrames: Long,
    val morphDrawMs: Float,
    val liveMorphRenderers: Long,
    val artAllocDeltaMb: Float,
    val openFd: Int,
)

internal data class MenuIsolationResult(
    val mode: String,
    val opens: Int,
    val nativeDeltaMb: Float,
    val nativePerOpenMb: Float,
    val libcMallocDeltaMb: Float,
    val devMaliDeltaMb: Float,
    val pssDeltaMb: Float,
    val graphicsDeltaMb: Float,
    val fieldAllocs: Long,
    val fieldMb: Float,
    val rawShaders: Long,
    val shaderCompileMs: Float,
    val sdfBuilds: Long,
    val sdfMs: Float,
    val renderEffects: Long,
    val morphFrames: Long,
    val morphDrawMs: Float,
    val morphPeakMs: Float,
    val liveRenderersEnd: Long,
    val lateFrames: Int,
    val totalFrames: Int,
    val p95Ms: Float,
    val worstRawMs: Float,
    val worstAnimMs: Float,
    val worstLayoutMs: Float,
    val worstDrawMs: Float,
    val worstCommandsMs: Float,
    val worstGpuMs: Float,
    val morphMatMs: Float = 0f,
    val morphFgRecMs: Float = 0f,
    val morphPortalMs: Float = 0f,
    val morphSrcFgMs: Float = 0f,
)

internal data class CascadeLeakIsolationResult(
    val mode: String,
    val opens: Int,
    val nativeDeltaMb: Float,
    val nativePerOpenMb: Float,
    val nativeAllocDeltaMb: Float,
    val nativeFreeDeltaMb: Float,
    val nativeArenaDeltaMb: Float,
    val libcMallocDeltaMb: Float,
    val devMaliDeltaMb: Float,
    val memfdDeltaMb: Float,
    val pssDeltaMb: Float,
    val graphicsDeltaMb: Float,
    val fdDelta: Int,
    val fieldAllocs: Long,
    val fieldReplaced: Long,
    val fieldClearedNull: Long,
    val fieldMb: Float,
    val sdfBuilds: Long,
    val renderEffects: Long,
    val rawShaders: Long,
    val morphFrames: Long,
    val liveRenderersEnd: Long,
    val topVmaDeltas: String,
)

internal data class SubmenuIsolationResult(
    val mode: String,
    val opens: Int,
    val nativeDeltaMb: Float,
    val nativePerOpenMb: Float,
    val nativeAllocDeltaMb: Float,
    val nativeFreeDeltaMb: Float,
    val nativeArenaDeltaMb: Float,
    val libcMallocDeltaMb: Float,
    val devMaliDeltaMb: Float,
    val memfdDeltaMb: Float,
    val pssDeltaMb: Float,
    val graphicsDeltaMb: Float,
    val fdDelta: Int,
    val lateFrames: Int,
    val totalFrames: Int,
    val p95Ms: Float,
    val worstRawMs: Float,
    val worstAnimMs: Float,
    val worstLayoutMs: Float,
    val worstDrawMs: Float,
    val worstCommandsMs: Float,
    val worstGpuMs: Float,
    val navGlassDraws: Long,
    val submenuNavGlassDraws: Long,
    val navGlassResizes: Long,
    val navShadowEffects: Long,
    val menuWeightHits: Long,
    val menuWeightMisses: Long,
    val menuWeightTypefaces: Long,
    val submenuPathCombines: Long,
    val liveBackdropNodesEnd: Long,
    val backdropLayersReleased: Long,
    val topVmaDeltas: String,
    val sfVarCalls: Long = 0L,
    val sfVarHits: Long = 0L,
    val sfVarFallbacks: Long = 0L,
    val sfGlyphHits: Long = 0L,
)

internal data class MenuOpenTrace(
    val index: Int,
    val kind: String,
    val durationMs: Long,
    val nativeDeltaMb: Float,
    val libcMallocDeltaMb: Float,
    val devMaliDeltaMb: Float,
    val pssDeltaMb: Float,
    val fieldAllocs: Long,
    val rawShaders: Long,
    val shaderCompileMs: Float,
    val sdfBuilds: Long,
    val sdfMs: Float,
    val renderEffects: Long,
    val morphFrames: Long,
    val morphDrawMs: Float,
    val morphPeakMs: Float,
    val liveRenderers: Long,
)

internal object BenchmarkTelemetryStore {
    private const val MAX_USER_MENU_TRACES = 24
    private val lock = Any()

    private val checkpoints = ArrayList<CheckpointRecord>(32)
    private val isolationResults = ArrayList<MenuIsolationResult>(8)
    private val cascadeIsolationResults = ArrayList<CascadeLeakIsolationResult>(8)
    private val submenuIsolationResults = ArrayList<SubmenuIsolationResult>(8)
    private val userMenuTraces = ArrayDeque<MenuOpenTrace>(MAX_USER_MENU_TRACES)

    private var activeMenuKind: String? = null
    private var activeMenuStartMs: Long = 0L
    private var activeMenuStartNative: Long = 0L
    private var activeMenuStartPssKb: Long = 0L
    private var activeMenuStartProc: QuickProcMetrics? = null
    private var activeMenuStartGlass: GlassTelemetrySnapshot? = null
    private var menuCounter: Int = 0

    fun resetCheckpoints() = synchronized(lock) {
        checkpoints.clear()
    }

    fun recordCheckpoint(record: CheckpointRecord) = synchronized(lock) {
        checkpoints.add(record)
    }

    fun checkpoints(): List<CheckpointRecord> = synchronized(lock) { checkpoints.toList() }

    fun resetIsolationResults() = synchronized(lock) {
        isolationResults.clear()
    }

    fun recordIsolationResult(result: MenuIsolationResult) = synchronized(lock) {
        isolationResults.add(result)
    }

    fun isolationResults(): List<MenuIsolationResult> = synchronized(lock) { isolationResults.toList() }

    fun resetCascadeIsolationResults() = synchronized(lock) {
        cascadeIsolationResults.clear()
    }

    fun recordCascadeIsolationResult(result: CascadeLeakIsolationResult) = synchronized(lock) {
        cascadeIsolationResults.add(result)
    }

    fun cascadeIsolationResults(): List<CascadeLeakIsolationResult> = synchronized(lock) { cascadeIsolationResults.toList() }

    fun resetSubmenuIsolationResults() = synchronized(lock) {
        submenuIsolationResults.clear()
    }

    fun recordSubmenuIsolationResult(result: SubmenuIsolationResult) = synchronized(lock) {
        submenuIsolationResults.add(result)
    }

    fun submenuIsolationResults(): List<SubmenuIsolationResult> = synchronized(lock) { submenuIsolationResults.toList() }

    fun userMenuTraces(): List<MenuOpenTrace> = synchronized(lock) { userMenuTraces.toList() }

    fun installLiveMenuHook() {
        GlassTelemetry.onMenuEvent = { kind, opening ->
            if (opening) onMenuOpened(kind) else onMenuClosed(kind)
        }
    }

    private fun onMenuOpened(kind: String) = synchronized(lock) {
        if (activeMenuKind != null) return@synchronized
        activeMenuKind = kind
        activeMenuStartMs = android.os.SystemClock.elapsedRealtime()
        activeMenuStartNative = android.os.Debug.getNativeHeapAllocatedSize()
        activeMenuStartPssKb = android.os.Debug.getPss()
        activeMenuStartProc = ProcSelfReader.quickSnapshot()
        activeMenuStartGlass = GlassTelemetry.snapshot()
        GlassTelemetry.resetPeakMorphDrawNs()
    }

    private fun onMenuClosed(fallbackKind: String) = synchronized(lock) {
        val kind = activeMenuKind ?: return@synchronized
        activeMenuKind = null
        val elapsed = (android.os.SystemClock.elapsedRealtime() - activeMenuStartMs).coerceAtLeast(0L)
        val endNative = android.os.Debug.getNativeHeapAllocatedSize()
        val endPssKb = android.os.Debug.getPss()
        val endProc = ProcSelfReader.quickSnapshot()
        val startProc = activeMenuStartProc
        val startGlass = activeMenuStartGlass ?: return@synchronized
        val endGlass = GlassTelemetry.snapshot()
        val d = endGlass - startGlass
        menuCounter++
        val trace = MenuOpenTrace(
            index = menuCounter,
            kind = if (kind.isNotEmpty()) kind else fallbackKind,
            durationMs = elapsed,
            nativeDeltaMb = (endNative - activeMenuStartNative) / (1024f * 1024f),
            libcMallocDeltaMb = if (startProc != null) endProc.libcMallocMb - startProc.libcMallocMb else 0f,
            devMaliDeltaMb = if (startProc != null) endProc.devMaliMb - startProc.devMaliMb else 0f,
            pssDeltaMb = (endPssKb - activeMenuStartPssKb) / 1024f,
            fieldAllocs = d.fieldBitmapsAllocated,
            rawShaders = d.rawShaderCompiles,
            shaderCompileMs = d.rawShaderCompileNs / 1e6f,
            sdfBuilds = d.sdfBuilds,
            sdfMs = d.sdfBuildNs / 1e6f,
            renderEffects = d.renderEffectsCreated,
            morphFrames = d.morphFramesDrawn,
            morphDrawMs = d.morphDrawNs / 1e6f,
            morphPeakMs = endGlass.morphPeakDrawNs / 1e6f,
            liveRenderers = endGlass.liveMorphRenderers,
        )
        if (userMenuTraces.size >= MAX_USER_MENU_TRACES) userMenuTraces.removeFirst()
        userMenuTraces.addLast(trace)
    }

    fun formatIsolationTable(results: List<MenuIsolationResult>): String = buildString {
        if (results.isEmpty()) {
            appendLine("not run yet (tap 'Start Full Diagnostic')")
            return@buildString
        }
        results.forEach { r ->
            appendLine(
                "${r.mode} opens=${r.opens} " +
                    "native=${signed(r.nativeDeltaMb)}MB (${signed(r.nativePerOpenMb)}/open) " +
                    "libc_malloc=${signed(r.libcMallocDeltaMb)}MB dev_mali=${signed(r.devMaliDeltaMb)}MB " +
                    "pss=${signed(r.pssDeltaMb)}MB gfx=${signed(r.graphicsDeltaMb)}MB " +
                    "field=${r.fieldAllocs}(${fmt1(r.fieldMb)}MB) " +
                    "raw_sh=${r.rawShaders}(${fmt1(r.shaderCompileMs)}ms) " +
                    "sdf=${r.sdfBuilds}(${fmt1(r.sdfMs)}ms) " +
                    "fx=${r.renderEffects} " +
                    "morph_draw=${r.morphFrames}f/${fmt1(r.morphDrawMs)}ms(peak=${fmt2(r.morphPeakMs)}ms mat=${fmt1(r.morphMatMs)} fg=${fmt1(r.morphFgRecMs)} prt=${fmt1(r.morphPortalMs)} src=${fmt1(r.morphSrcFgMs)}) " +
                    "live_rend=${r.liveRenderersEnd} " +
                    "late=${r.lateFrames}/${r.totalFrames} p95=${fmt2(r.p95Ms)}ms " +
                    "max[raw=${fmt1(r.worstRawMs)} anim=${fmt1(r.worstAnimMs)} lay=${fmt1(r.worstLayoutMs)} " +
                    "drw=${fmt1(r.worstDrawMs)} cmd=${fmt1(r.worstCommandsMs)} gpu=${fmt1(r.worstGpuMs)}]",
            )
        }
    }

    fun formatCascadeIsolationTable(results: List<CascadeLeakIsolationResult>): String = buildString {
        if (results.isEmpty()) {
            appendLine("not run yet (tap 'Start Full Diagnostic')")
            return@buildString
        }
        results.forEach { r ->
            appendLine(
                "${r.mode} opens=${r.opens} " +
                    "nat=${signed(r.nativeDeltaMb)}MB(${signed(r.nativePerOpenMb)}/open) " +
                    "arena=${signed(r.nativeArenaDeltaMb)}MB alloc=${signed(r.nativeAllocDeltaMb)}MB free=${signed(r.nativeFreeDeltaMb)}MB " +
                    "malloc=${signed(r.libcMallocDeltaMb)}MB mali=${signed(r.devMaliDeltaMb)}MB memfd=${signed(r.memfdDeltaMb)}MB " +
                    "pss=${signed(r.pssDeltaMb)}MB gfx=${signed(r.graphicsDeltaMb)}MB fd=${if (r.fdDelta >= 0) "+" else ""}${r.fdDelta} " +
                    "field=${r.fieldAllocs}(rep=${r.fieldReplaced},clr=${r.fieldClearedNull},${fmt1(r.fieldMb)}MB) " +
                    "sdf=${r.sdfBuilds} fx=${r.renderEffects} raw_sh=${r.rawShaders} " +
                    "morph=${r.morphFrames}f live_rend=${r.liveRenderersEnd} " +
                    "vma_delta=[${r.topVmaDeltas}]",
            )
        }
    }

    fun formatSubmenuIsolationTable(results: List<SubmenuIsolationResult>): String = buildString {
        if (results.isEmpty()) {
            appendLine("not run yet (tap 'Start Full Diagnostic')")
            return@buildString
        }
        results.forEach { r ->
            appendLine(
                "${r.mode} opens=${r.opens} " +
                    "nat=${signed(r.nativeDeltaMb)}MB(${signed(r.nativePerOpenMb)}/open) " +
                    "arena=${signed(r.nativeArenaDeltaMb)}MB alloc=${signed(r.nativeAllocDeltaMb)}MB free=${signed(r.nativeFreeDeltaMb)}MB " +
                    "malloc=${signed(r.libcMallocDeltaMb)}MB mali=${signed(r.devMaliDeltaMb)}MB memfd=${signed(r.memfdDeltaMb)}MB " +
                    "pss=${signed(r.pssDeltaMb)}MB gfx=${signed(r.graphicsDeltaMb)}MB fd=${if (r.fdDelta >= 0) "+" else ""}${r.fdDelta} " +
                    "late=${r.lateFrames}/${r.totalFrames} p95=${fmt2(r.p95Ms)}ms " +
                    "max[raw=${fmt1(r.worstRawMs)} anim=${fmt1(r.worstAnimMs)} lay=${fmt1(r.worstLayoutMs)} drw=${fmt1(r.worstDrawMs)} cmd=${fmt1(r.worstCommandsMs)} gpu=${fmt1(r.worstGpuMs)}] " +
                    "nav_drw=${r.navGlassDraws}(sub=${r.submenuNavGlassDraws}) nav_rsz=${r.navGlassResizes} sh_fx=${r.navShadowEffects} " +
                    "var(h=${r.menuWeightHits}/m=${r.menuWeightMisses}/tf=${r.menuWeightTypefaces}) " +
                    "sf_var(c=${r.sfVarCalls}/h=${r.sfVarHits}/fb=${r.sfVarFallbacks}/gm=${r.sfGlyphHits}) " +
                    "path_op=${r.submenuPathCombines} bd_live=${r.liveBackdropNodesEnd} bd_rel=${r.backdropLayersReleased} " +
                    "vma_delta=[${r.topVmaDeltas}]",
            )
        }
    }

    fun formatUserMenuTraces(traces: List<MenuOpenTrace>): String = buildString {
        if (traces.isEmpty()) {
            appendLine("no user menu opens recorded yet")
            return@buildString
        }
        traces.forEach { t ->
            appendLine(
                "#${t.index} ${t.kind} dur=${t.durationMs}ms " +
                    "d_nat=${signed(t.nativeDeltaMb)}MB d_malloc=${signed(t.libcMallocDeltaMb)}MB d_mali=${signed(t.devMaliDeltaMb)}MB " +
                    "d_pss=${signed(t.pssDeltaMb)}MB field=${t.fieldAllocs} " +
                    "raw_sh=${t.rawShaders}(${fmt1(t.shaderCompileMs)}ms) sdf=${t.sdfBuilds}(${fmt1(t.sdfMs)}ms) " +
                    "fx=${t.renderEffects} morph=${t.morphFrames}f/${fmt1(t.morphDrawMs)}ms(pk=${fmt2(t.morphPeakMs)}ms) live_rend=${t.liveRenderers}",
            )
        }
    }

    fun cascadeStats(records: List<CheckpointRecord>): CascadeStats {
        val pre = records.lastOrNull { it.name == "menus_input_alert" || it.name == "menus_alert" || it.name == "menus_popup" }
        val c0 = records.lastOrNull { it.name == "menus_cascade_0" }
        val all = records.lastOrNull { it.name == "menus_cascade_all" }
        if (pre == null || all == null) return CascadeStats()
        val opens = 8f
        val slope = (all.nativeBytes - pre.nativeBytes) / (1024f * 1024f) / opens
        val missesAfterFirst = if (c0 != null) (all.shpoolMisses - c0.shpoolMisses).coerceAtLeast(0L) else null
        return CascadeStats(
            nativeSlopeMbPerOpen = slope,
            shpoolMissesAfterFirst = missesAfterFirst,
            libcMallocDeltaMb = all.libcMallocMb - pre.libcMallocMb,
            devMaliDeltaMb = all.devMaliMb - pre.devMaliMb,
            rawShaderCompilesDelta = all.rawShaderCompiles - pre.rawShaderCompiles,
            liveRenderersAtEnd = all.liveMorphRenderers,
        )
    }

    private fun signed(v: Float): String = (if (v > 0f) "+" else "") + fmt1(v)
    private fun fmt1(v: Float): String = "%.1f".format(Locale.ROOT, v)
    private fun fmt2(v: Float): String = "%.2f".format(Locale.ROOT, v)
}

internal data class CascadeStats(
    val nativeSlopeMbPerOpen: Float? = null,
    val shpoolMissesAfterFirst: Long? = null,
    val libcMallocDeltaMb: Float? = null,
    val devMaliDeltaMb: Float? = null,
    val rawShaderCompilesDelta: Long? = null,
    val liveRenderersAtEnd: Long? = null,
)
