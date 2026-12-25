package com.mangoloads.water

import java.util.Locale

internal enum class BudgetGrade { PASS, WARN, FAIL }

internal data class BudgetVerdict(
    val name: String,
    val lateCount: Int,
    val sampleCount: Int,
    val sumOverrunMs: Float,
    val p95Ms: Float,
    val p99Ms: Float,
    val maxRawMs: Float,
    val cmdMaxMs: Float = 0f,
    val gpuMaxMs: Float = 0f,
    val vsyncMaxMs: Float = 0f,
    val overrunGePeriod: Int = 0,
    val maxStreak: Int = 0,
    val grade: BudgetGrade,
)

internal data class LeakAnalysis(
    val cascadeNativeSlopeMbPerOpen: Float? = null,
    val cascadeShpoolMissesAfterFirst: Long? = null,
    val gcReclaimRatio: Float? = null,
    val windowBalance: Int = 0,
    val flags: List<String> = emptyList(),
)

internal object DiagnosticAnalyzer {
    const val PERIOD_60HZ_MS = 16.67f

    fun gradeGroup(
        p95Ms: Float,
        sumOverrunMs: Float,
        maxRawMs: Float,
        overrunGePeriod: Int,
        maxStreak: Int,
        periodMs: Float = PERIOD_60HZ_MS,
    ): BudgetGrade = when {
        p95Ms > periodMs * 2f || sumOverrunMs > 150f || maxRawMs > 200f -> BudgetGrade.FAIL
        p95Ms <= periodMs && overrunGePeriod == 0 && maxStreak <= 1 -> BudgetGrade.PASS
        else -> BudgetGrade.WARN
    }

    fun analyzeLeaks(
        cascadeNativeSlopeMbPerOpen: Float?,
        cascadeShpoolMissesAfterFirst: Long?,
        gcReclaimRatio: Float?,
        windowBalance: Int,
        artAllocMb: Float? = null,
        maxCmdMs: Float? = null,
    ): LeakAnalysis {
        val flags = ArrayList<String>()
        if (cascadeNativeSlopeMbPerOpen != null && cascadeNativeSlopeMbPerOpen > 4.0f) {
            flags += "FLAG:NATIVE_LEAK_LINEAR"
        }
        if (cascadeShpoolMissesAfterFirst != null && cascadeShpoolMissesAfterFirst > 0L) {
            flags += "FLAG:SHADER_MISS_ON_REPEAT"
        }
        if (maxCmdMs != null && maxCmdMs > 100f) {
            flags += "FLAG:COLD_CMD_STALL>100ms"
        }
        if (artAllocMb != null && artAllocMb > 250f) {
            flags += "FLAG:ART_CHURN>250MB"
        }
        return LeakAnalysis(
            cascadeNativeSlopeMbPerOpen = cascadeNativeSlopeMbPerOpen,
            cascadeShpoolMissesAfterFirst = cascadeShpoolMissesAfterFirst,
            gcReclaimRatio = gcReclaimRatio,
            windowBalance = windowBalance,
            flags = flags,
        )
    }

    fun overallVerdict(snapshot: DiagnosticSnapshot): BudgetGrade {
        val leak = snapshot.leakAnalysis
        if (leak.flags.contains("FLAG:NATIVE_LEAK_LINEAR") ||
            (leak.cascadeShpoolMissesAfterFirst ?: 0L) > 2L ||
            snapshot.verdicts.any { it.grade == BudgetGrade.FAIL }
        ) {
            return BudgetGrade.FAIL
        }
        val missPct = snapshot.framePerformance.deadlineMissPercent ?: 0f
        if (missPct > 12f || snapshot.verdicts.any { it.grade == BudgetGrade.WARN }) {
            return BudgetGrade.WARN
        }
        return BudgetGrade.PASS
    }

    fun formatAiDigest(snapshot: DiagnosticSnapshot): String = buildString {
        val frames = snapshot.framePerformance
        val verdict = overallVerdict(snapshot)
        appendLine("=== AI DIGEST (paste this block first) ===")
        appendLine(
            "app=Water v${snapshot.versionName} (${snapshot.versionCode}) " +
                "build_type=${snapshot.buildType} api=${snapshot.apiLevel} " +
                "soc=${snapshot.socModel} hz=${snapshot.refreshRateHz?.let { "%.1f".format(Locale.ROOT, it) } ?: "na"}",
        )
        appendLine("VERDICT=$verdict")
        appendLine(
            "frames=${frames.sampleCount} " +
                "miss_pct=${frames.deadlineMissPercent?.let { "%.2f".format(Locale.ROOT, it) } ?: "na"}% " +
                "p50/p95/p99=${fmt(frames.p50Ms)}/${fmt(frames.p95Ms)}/${fmt(frames.p99Ms)} " +
                "overrun_p95/max=${fmt(frames.overrunP95Ms)}/${fmt(frames.overrunMaxMs)} " +
                "longest_streak=${frames.longestLateStreak} first_draws=${frames.firstDrawCount}",
        )
        val pssEndMb = snapshot.processPssKb / 1024f
        val shPoolRate = hitRate(snapshot.shaderPoolHits, snapshot.shaderPoolMisses)
        val shAuxRate = hitRate(snapshot.shaderAuxHits, snapshot.shaderAuxMisses)
        val threads = snapshot.procSelf.statusKb["Threads"] ?: -1L
        appendLine(
            "pss_end=${"%.1f".format(Locale.ROOT, pssEndMb)}MB " +
                "end_native=${snapshot.nativeHeapUsedMb}MB " +
                "gfx=${snapshot.graphicsPssKb?.let { "${it / 1024}MB" } ?: "na"} " +
                "shpool=${snapshot.shaderPoolHits}/${snapshot.shaderPoolMisses}($shPoolRate) " +
                "shaux=${snapshot.shaderAuxHits}/${snapshot.shaderAuxMisses}($shAuxRate) " +
                "field=${snapshot.fieldTextureAllocs}(${"%.1f".format(Locale.ROOT, snapshot.fieldTextureBytes / (1024f * 1024f))}MB) " +
                "fd=${snapshot.procSelf.openFdCount} threads=$threads",
        )
        val g = snapshot.glassTelemetry
        appendLine(
            "glass raw_sh=${g.rawShaderCompiles}(${"%.0f".format(Locale.ROOT, g.rawShaderCompileNs / 1e6)}ms) " +
                "menu_raw_sh=${g.menuRawShaderCompiles} " +
                "sdf=${g.sdfBuilds}(${"%.0f".format(Locale.ROOT, g.sdfBuildNs / 1e6)}ms) " +
                "fx=${g.renderEffectsCreated} morph=${g.morphFramesDrawn}f/${"%.0f".format(Locale.ROOT, g.morphDrawNs / 1e6)}ms " +
                "live_rend=${g.liveMorphRenderers} field_live=${g.liveFieldBitmaps}",
        )
        val leak = snapshot.leakAnalysis
        appendLine(
            "leak slope_mb_per_open=${fmt(leak.cascadeNativeSlopeMbPerOpen)} " +
                "shpool_misses_after_first=${leak.cascadeShpoolMissesAfterFirst ?: "na"} " +
                "gc_reclaim=${fmt(leak.gcReclaimRatio)} " +
                "win_bal=${leak.windowBalance}",
        )
        if (snapshot.verdicts.isNotEmpty()) {
            appendLine("top_worst:")
            snapshot.verdicts.sortedByDescending { it.sumOverrunMs }.take(5).forEach { v ->
                appendLine(
                    "  ${v.name} late=${v.lateCount}/${v.sampleCount} " +
                        "sum=${"%.1f".format(Locale.ROOT, v.sumOverrunMs)}ms " +
                        "p95=${"%.2f".format(Locale.ROOT, v.p95Ms)}ms " +
                        "p99=${"%.2f".format(Locale.ROOT, v.p99Ms)}ms " +
                        "cmd_max=${"%.1f".format(Locale.ROOT, v.cmdMaxMs)}ms " +
                        "gpu_max=${"%.1f".format(Locale.ROOT, v.gpuMaxMs)}ms " +
                        "vsync_max=${"%.1f".format(Locale.ROOT, v.vsyncMaxMs)}ms [${v.grade}]",
                )
            }
        }
        snapshot.baselineDiff?.let { diff ->
            appendLine("baseline_diff vs ${diff.baselineVersion}: ${diff.summaryLine}")
        }
        val rootCause = computeRootCauseSummary(snapshot)
        if (rootCause.isNotEmpty()) {
            appendLine("root_cause:")
            rootCause.forEach { appendLine("  $it") }
        }
        if (leak.flags.isNotEmpty()) {
            appendLine("flags=${leak.flags.joinToString(",")}")
        }
        appendLine("=== END AI DIGEST ===")
    }

    internal fun computeRootCauseSummary(snapshot: DiagnosticSnapshot): List<String> {
        val out = ArrayList<String>(4)
        val iso = snapshot.isolationResults
        if (iso.isNotEmpty()) {
            val full = iso.firstOrNull { it.mode == "A:Full" }
            val noMorph = iso.firstOrNull { it.mode == "B:NoMorph" }
            val noFx = iso.firstOrNull { it.mode == "D:NoGlassFX" }
            if (full != null) {
                val phases = listOf(
                    "anim" to full.worstAnimMs,
                    "layout" to full.worstLayoutMs,
                    "draw" to full.worstDrawMs,
                    "cmd" to full.worstCommandsMs,
                    "gpu" to full.worstGpuMs,
                ).maxByOrNull { it.second }
                if (phases != null && phases.second > 0f) {
                    out += "menu_fps_dominant=${phases.first}(${fmt(phases.second)}ms) " +
                        "A_p95=${fmt(full.p95Ms)}ms " +
                        "noMorph_p95=${noMorph?.let { fmt(it.p95Ms) } ?: "na"}ms " +
                        "noFX_p95=${noFx?.let { fmt(it.p95Ms) } ?: "na"}ms"
                }
            }
        }
        val casc = snapshot.cascadeIsolationResults
        if (casc.isNotEmpty()) {
            val full = casc.firstOrNull { it.mode.contains("Full") }
            val best = casc.filter { it != full }.minByOrNull { it.libcMallocDeltaMb }
            if (full != null) {
                val culprit = when {
                    full.libcMallocDeltaMb < 2f && full.nativeDeltaMb < 4f -> "none_reproduced"
                    best != null && best.libcMallocDeltaMb < full.libcMallocDeltaMb * 0.4f ->
                        "${best.mode}_eliminated_malloc(${fmt(full.libcMallocDeltaMb)}->${fmt(best.libcMallocDeltaMb)}MB)"
                    else -> "shared_across_all_modes(full_malloc=${fmt(full.libcMallocDeltaMb)}MB,alloc=${fmt(full.nativeAllocDeltaMb)}MB,free=${fmt(full.nativeFreeDeltaMb)}MB)"
                }
                out += "cascade_leak_verdict=$culprit"
            }
        }
        val sub = snapshot.submenuIsolationResults
        if (sub.isNotEmpty()) {
            val full = sub.firstOrNull { it.mode.contains("Full") }
            val others = sub.filter { it != full }
            if (full != null) {
                val bestLeak = others.minByOrNull { it.libcMallocDeltaMb }
                val leakVerdict = when {
                    full.libcMallocDeltaMb < 2f && full.nativeDeltaMb < 4f -> "none_reproduced"
                    bestLeak != null && bestLeak.libcMallocDeltaMb < full.libcMallocDeltaMb * 0.4f ->
                        "${bestLeak.mode}_eliminated_malloc(${fmt(full.libcMallocDeltaMb)}->${fmt(bestLeak.libcMallocDeltaMb)}MB)"
                    else -> "shared_across_all_modes(full_malloc=${fmt(full.libcMallocDeltaMb)}MB,nav_rsz=${full.navGlassResizes},sh_fx=${full.navShadowEffects},var_tf=${full.menuWeightTypefaces},bd_live=${full.liveBackdropNodesEnd})"
                }
                out += "submenu_leak_verdict=$leakVerdict"
                val bestFps = others.filter { it.totalFrames > 0 }.minByOrNull { it.p95Ms }
                if (bestFps != null && full.totalFrames > 0) {
                    out += "submenu_fps_verdict=full_p95=${fmt(full.p95Ms)}ms best=${bestFps.mode}(p95=${fmt(bestFps.p95Ms)}ms,anim=${fmt(bestFps.worstAnimMs)}ms,cmd=${fmt(bestFps.worstCommandsMs)}ms)"
                }
            }
        }
        return out
    }

    private fun fmt(v: Float?): String = v?.let { "%.2f".format(Locale.ROOT, it) } ?: "na"

    private fun hitRate(hits: Long, misses: Long): String {
        val total = hits + misses
        return if (total <= 0L) "na" else "${"%.0f".format(Locale.ROOT, hits * 100f / total)}%"
    }
}
