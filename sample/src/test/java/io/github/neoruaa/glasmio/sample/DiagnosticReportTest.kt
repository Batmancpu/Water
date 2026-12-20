package io.github.neoruaa.glasmio.sample

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportTest {
    @Test
    fun frameSampleBufferIsBoundedAndReportsDeadlineMisses() {
        FrameDiagnostics.reset()
        val period = 8_333_333L
        repeat(2_500) { index ->
            FrameDiagnostics.record(period + if (index == 2_499) period else 0L, period)
        }
        val snapshot = FrameDiagnostics.snapshot()
        assertEquals(2_400, snapshot.sampleCount)
        assertEquals(0.0417f, snapshot.minRefreshHz!!, 1f)
        assertEquals(0.0417f, snapshot.maxRefreshHz!!, 1f)
        assertEquals(100f / 2_400f, snapshot.deadlineMissPercent!!, 0.01f)
        FrameDiagnostics.reset()
    }

    @Test
    fun reportContainsPerformanceContextAndNoSensitiveCollectionFields() {
        val report = formatDiagnosticReport(
            DiagnosticSnapshot(
                packageName = "io.github.neoruaa.glasmio.sample",
                versionName = "0.1.7",
                versionCode = 8,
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
                refreshRateHz = 120f,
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
                framePerformance = FramePerformanceSnapshot(240, 60f, 120f, 8.3f, 16.7f, 25f, 3.3f),
            ),
        )
        assertTrue(report.contains("process_pss_kb=120000"))
        assertTrue(report.contains("window_px=1080x2412"))
        assertTrue(report.contains("thermal_status=none"))
        assertTrue(report.contains("battery_percent=75"))
        assertTrue(report.contains("sample_count=240"))
        assertTrue(report.contains("active_frame_p95_ms=16.70"))
        listOf("imei=", "android_id=", "serial_number=", "clipboard_content=", "account_id=", "installed_package_list=", "build_fingerprint=")
            .forEach { assertFalse("Unexpected sensitive field: $it", report.contains(it, ignoreCase = true)) }
    }
}
