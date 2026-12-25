package com.mangoloads.water

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportTest {
    private fun baseSnapshot(
        leakAnalysis: LeakAnalysis = LeakAnalysis(),
        verdicts: List<BudgetVerdict> = emptyList(),
        baselineDiff: BaselineDiff? = null,
    ) = DiagnosticSnapshot(
        packageName = "com.mangoloads.water",
        versionName = "0.2.126",
        versionCode = 126,
        manufacturer = "OPPO",
        model = "CPH2531",
        androidRelease = "15",
        apiLevel = 35,
        abis = "arm64-v8a",
        widthPx = 1080,
        heightPx = 2412,
        densityDpi = 480,
        density = 3f,
        fontScale = 1f,
        refreshRateHz = 60f,
        runtimeShaderPlatformEligible = true,
        memoryClassMb = 384,
        largeMemoryClassMb = 768,
        systemAvailableMb = 2048,
        systemLowMemory = false,
        processPssKb = 120000,
        javaHeapUsedMb = 64,
        javaHeapMaxMb = 384,
        nativeHeapUsedMb = 20,
        thermalStatus = "none",
        batteryPercent = 75,
        charging = false,
        requestedPermissions = emptyList(),
        framePerformance = FramePerformanceSnapshot(240, 60f, 60f, 8.3f, 16.7f, 25f, 3.3f),
        leakAnalysis = leakAnalysis,
        verdicts = verdicts,
        baselineDiff = baselineDiff,
    )

    @Test
    fun frameSampleBufferIsBoundedAndReportsDeadlineMisses() {
        FrameDiagnostics.reset()
        val period = 8_333_333L
        repeat(2_500) { index ->
            FrameDiagnostics.record(period + if (index == 2_499) period else 0L, period)
        }
        val snapshot = FrameDiagnostics.snapshot()
        assertEquals(2_400, snapshot.sampleCount)
        assertEquals(120f, snapshot.minRefreshHz!!, 1f)
        assertEquals(120f, snapshot.maxRefreshHz!!, 1f)
        assertEquals(100f / 2_400f, snapshot.deadlineMissPercent!!, 0.01f)
        FrameDiagnostics.reset()
    }

    @Test
    fun formatDiagnosticReportV4ContainsDigestAndNoPii() {
        val snap = baseSnapshot().copy(
            cascadeIsolationResults = listOf(
                CascadeLeakIsolationResult(
                    mode = "Cascade A:Full",
                    opens = 3,
                    nativeDeltaMb = 60f,
                    nativePerOpenMb = 20f,
                    nativeAllocDeltaMb = 55f,
                    nativeFreeDeltaMb = 2f,
                    nativeArenaDeltaMb = 57f,
                    libcMallocDeltaMb = 58f,
                    devMaliDeltaMb = -10f,
                    memfdDeltaMb = 0f,
                    pssDeltaMb = 40f,
                    graphicsDeltaMb = -5f,
                    fdDelta = 2,
                    fieldAllocs = 30,
                    fieldReplaced = 27,
                    fieldClearedNull = 3,
                    fieldMb = 1.5f,
                    sdfBuilds = 30,
                    renderEffects = 40,
                    rawShaders = 0,
                    morphFrames = 30,
                    liveRenderersEnd = 0,
                    topVmaDeltas = "[anon:libc_malloc]:+58.0MB",
                ),
                CascadeLeakIsolationResult(
                    mode = "Cascade B:NoFieldTex",
                    opens = 3,
                    nativeDeltaMb = 1f,
                    nativePerOpenMb = 0.3f,
                    nativeAllocDeltaMb = 1f,
                    nativeFreeDeltaMb = 0f,
                    nativeArenaDeltaMb = 1f,
                    libcMallocDeltaMb = 0.5f,
                    devMaliDeltaMb = 0f,
                    memfdDeltaMb = 0f,
                    pssDeltaMb = 1f,
                    graphicsDeltaMb = 0f,
                    fdDelta = 0,
                    fieldAllocs = 0,
                    fieldReplaced = 0,
                    fieldClearedNull = 0,
                    fieldMb = 0f,
                    sdfBuilds = 0,
                    renderEffects = 40,
                    rawShaders = 0,
                    morphFrames = 30,
                    liveRenderersEnd = 0,
                    topVmaDeltas = "none",
                ),
            ),
            submenuIsolationResults = listOf(
                SubmenuIsolationResult(
                    mode = "Sub A:Full",
                    opens = 2,
                    nativeDeltaMb = 40f,
                    nativePerOpenMb = 20f,
                    nativeAllocDeltaMb = 38f,
                    nativeFreeDeltaMb = 2f,
                    nativeArenaDeltaMb = 40f,
                    libcMallocDeltaMb = 42f,
                    devMaliDeltaMb = 5f,
                    memfdDeltaMb = 0f,
                    pssDeltaMb = 48f,
                    graphicsDeltaMb = 6f,
                    fdDelta = 0,
                    lateFrames = 10,
                    totalFrames = 20,
                    p95Ms = 64f,
                    worstRawMs = 120f,
                    worstAnimMs = 45f,
                    worstLayoutMs = 18f,
                    worstDrawMs = 6f,
                    worstCommandsMs = 40f,
                    worstGpuMs = 12f,
                    navGlassDraws = 30,
                    submenuNavGlassDraws = 28,
                    navGlassResizes = 24,
                    navShadowEffects = 12,
                    menuWeightHits = 4,
                    menuWeightMisses = 2,
                    menuWeightTypefaces = 6,
                    submenuPathCombines = 18,
                    liveBackdropNodesEnd = 3,
                    backdropLayersReleased = 5,
                    topVmaDeltas = "[anon:libc_malloc]:+42.0MB",
                ),
                SubmenuIsolationResult(
                    mode = "Sub D:FixedSize",
                    opens = 2,
                    nativeDeltaMb = 2f,
                    nativePerOpenMb = 1f,
                    nativeAllocDeltaMb = 2f,
                    nativeFreeDeltaMb = 0f,
                    nativeArenaDeltaMb = 2f,
                    libcMallocDeltaMb = 1f,
                    devMaliDeltaMb = 0f,
                    memfdDeltaMb = 0f,
                    pssDeltaMb = 2f,
                    graphicsDeltaMb = 0f,
                    fdDelta = 0,
                    lateFrames = 2,
                    totalFrames = 20,
                    p95Ms = 16.5f,
                    worstRawMs = 24f,
                    worstAnimMs = 4f,
                    worstLayoutMs = 3f,
                    worstDrawMs = 2f,
                    worstCommandsMs = 10f,
                    worstGpuMs = 5f,
                    navGlassDraws = 30,
                    submenuNavGlassDraws = 28,
                    navGlassResizes = 0,
                    navShadowEffects = 2,
                    menuWeightHits = 6,
                    menuWeightMisses = 0,
                    menuWeightTypefaces = 0,
                    submenuPathCombines = 18,
                    liveBackdropNodesEnd = 2,
                    backdropLayersReleased = 6,
                    topVmaDeltas = "none",
                ),
            ),
        )
        val report = formatDiagnosticReport(snap)
        assertTrue(report.contains("WATER LOCAL DIAGNOSTIC REPORT v8"))
        assertTrue(report.contains("GLASS ENGINE COUNTERS"))
        assertTrue(report.contains("sf_var("))
        assertTrue(report.contains("CASCADE SUBMENU LEAK A/B"))
        assertTrue(report.contains("SUBMENU DEEP ISOLATION"))
        assertTrue(report.contains("TOP 15 STAGE PHASE BREAKDOWN"))
        assertTrue(report.contains("root_cause:"))
        assertTrue(report.contains("Cascade B:NoFieldTex_eliminated_malloc"))
        assertTrue(report.contains("submenu_leak_verdict=Sub D:FixedSize_eliminated_malloc"))
        assertTrue(report.contains("=== AI DIGEST"))
        assertTrue(report.contains("VERDICT="))
        assertTrue(report.contains("PER-ELEMENT BUDGET TABLE"))
        assertTrue(report.contains("LIMITS"))
        assertTrue(report.contains("process_pss_kb=120000"))
        assertTrue(report.contains("window_px=1080x2412"))
        assertTrue(report.contains("thermal_status=none"))
        assertTrue(report.contains("battery_percent=75"))
        assertTrue(report.contains("sample_count=240"))
        assertTrue(report.contains("active_frame_p95_ms=16.70"))
        listOf("imei=", "android_id=", "serial_number=", "clipboard_content=", "account_id=", "installed_package_list=", "build_fingerprint=")
            .forEach { assertFalse("Unexpected sensitive field: $it", report.contains(it, ignoreCase = true)) }
    }

    @Test
    fun leakDetectorFlagsLinearCascadeGrowth() {
        val leak = DiagnosticAnalyzer.analyzeLeaks(
            cascadeNativeSlopeMbPerOpen = 18.5f,
            cascadeShpoolMissesAfterFirst = 12L,
            gcReclaimRatio = 0.7f,
            windowBalance = 1,
        )
        assertTrue(leak.flags.contains("FLAG:NATIVE_LEAK_LINEAR"))
        assertTrue(leak.flags.contains("FLAG:SHADER_MISS_ON_REPEAT"))
        assertEquals(BudgetGrade.FAIL, DiagnosticAnalyzer.overallVerdict(baseSnapshot(leakAnalysis = leak)))
    }

    @Test
    fun procMapsSanitizerStripsDirectoryPaths() {
        val maps = """
            1000-3000 r-xp 00000000 00:00 0 /data/app/~~abc/com.example.secret/base.apk
            4000-9000 r-xp 00000000 00:00 0 /system/lib64/libhwui.so
            a000-f000 rw-p 00000000 00:00 0 [anon:scudo:primary]
        """.trimIndent()
        val buckets = ProcSelfReader.parseMapsTopBuckets(maps, limit = 10).map { it.label }
        assertTrue(buckets.contains("other_file"))
        assertTrue(buckets.contains("libhwui.so"))
        assertTrue(buckets.contains("[anon:scudo:primary]"))
        assertFalse(buckets.any { it.contains("/data/app") || it.contains("com.example.secret") })
    }

    @Test
    fun baselineDiffComputesExactDeltas() {
        val baseline = DiagnosticBaseline(
            versionName = "0.2.125",
            versionCode = 125,
            savedAtEpochMs = 0L,
            missPercent = 25.77f,
            p50Ms = 16.67f,
            p95Ms = 49.84f,
            p99Ms = 130.70f,
            endPssMb = 800f,
            endNativeMb = 336L,
            endGraphicsMb = 330f,
            gcCount = "10",
            artAllocMb = 473f,
            cascadeSlopeMb = 18f,
            shpoolMisses = 85L,
        )
        val snap = baseSnapshot().copy(
            processPssKb = 500 * 1024L,
            framePerformance = FramePerformanceSnapshot(240, 60f, 60f, 16.67f, 20.0f, 40.0f, 3.3f),
        )
        val diff = DiagnosticBaselineStore.computeDiff(baseline, snap)
        assertTrue(diff.deltaMissPercent < 0f)
        assertTrue(diff.deltaP95Ms < 0f)
        assertTrue(diff.deltaEndPssMb < 0f)
        assertTrue(diff.summaryLine.contains("-29.84ms"))
    }

    @Test
    fun budgetVerdictRulesRespect60HzPeriod() {
        assertEquals(BudgetGrade.PASS, DiagnosticAnalyzer.gradeGroup(p95Ms = 16.0f, sumOverrunMs = 10f, maxRawMs = 20f, overrunGePeriod = 0, maxStreak = 1))
        assertEquals(BudgetGrade.WARN, DiagnosticAnalyzer.gradeGroup(p95Ms = 25.0f, sumOverrunMs = 80f, maxRawMs = 40f, overrunGePeriod = 1, maxStreak = 2))
        assertEquals(BudgetGrade.FAIL, DiagnosticAnalyzer.gradeGroup(p95Ms = 40.0f, sumOverrunMs = 200f, maxRawMs = 250f, overrunGePeriod = 3, maxStreak = 4))
    }
}
