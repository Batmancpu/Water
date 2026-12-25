package io.github.neoruaa.glasmio.sample

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.Locale

internal data class DiagnosticBaseline(
    val versionName: String,
    val versionCode: Long,
    val savedAtEpochMs: Long,
    val missPercent: Float,
    val p50Ms: Float,
    val p95Ms: Float,
    val p99Ms: Float,
    val endPssMb: Float,
    val endNativeMb: Long,
    val endGraphicsMb: Float,
    val gcCount: String,
    val artAllocMb: Float,
    val cascadeSlopeMb: Float?,
    val shpoolMisses: Long,
)

internal data class BaselineDiff(
    val baselineVersion: String,
    val deltaMissPercent: Float,
    val deltaP95Ms: Float,
    val deltaP99Ms: Float,
    val deltaEndPssMb: Float,
    val summaryLine: String,
)

internal object DiagnosticBaselineStore {
    private const val FILE_NAME = "diagnostic-baseline-v4.json"

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun save(context: Context, snapshot: DiagnosticSnapshot) {
        val baseline = DiagnosticBaseline(
            versionName = snapshot.versionName,
            versionCode = snapshot.versionCode,
            savedAtEpochMs = System.currentTimeMillis(),
            missPercent = snapshot.framePerformance.deadlineMissPercent ?: 0f,
            p50Ms = snapshot.framePerformance.p50Ms ?: 0f,
            p95Ms = snapshot.framePerformance.p95Ms ?: 0f,
            p99Ms = snapshot.framePerformance.p99Ms ?: 0f,
            endPssMb = snapshot.processPssKb / 1024f,
            endNativeMb = snapshot.nativeHeapUsedMb,
            endGraphicsMb = (snapshot.graphicsPssKb ?: 0L) / 1024f,
            gcCount = snapshot.gcCount,
            artAllocMb = (snapshot.artAllocBytes ?: 0L) / (1024f * 1024f),
            cascadeSlopeMb = snapshot.leakAnalysis.cascadeNativeSlopeMbPerOpen,
            shpoolMisses = snapshot.shaderPoolMisses,
        )
        val obj = JSONObject().apply {
            put("versionName", baseline.versionName)
            put("versionCode", baseline.versionCode)
            put("savedAtEpochMs", baseline.savedAtEpochMs)
            put("missPercent", baseline.missPercent.toDouble())
            put("p50Ms", baseline.p50Ms.toDouble())
            put("p95Ms", baseline.p95Ms.toDouble())
            put("p99Ms", baseline.p99Ms.toDouble())
            put("endPssMb", baseline.endPssMb.toDouble())
            put("endNativeMb", baseline.endNativeMb)
            put("endGraphicsMb", baseline.endGraphicsMb.toDouble())
            put("gcCount", baseline.gcCount)
            put("artAllocMb", baseline.artAllocMb.toDouble())
            if (baseline.cascadeSlopeMb != null) put("cascadeSlopeMb", baseline.cascadeSlopeMb.toDouble())
            put("shpoolMisses", baseline.shpoolMisses)
        }
        runCatching { file(context).writeText(obj.toString(), Charsets.UTF_8) }
    }

    fun load(context: Context): DiagnosticBaseline? = runCatching {
        val f = file(context)
        if (!f.exists()) return null
        val obj = JSONObject(f.readText(Charsets.UTF_8))
        DiagnosticBaseline(
            versionName = obj.optString("versionName", "unknown"),
            versionCode = obj.optLong("versionCode", 0L),
            savedAtEpochMs = obj.optLong("savedAtEpochMs", 0L),
            missPercent = obj.optDouble("missPercent", 0.0).toFloat(),
            p50Ms = obj.optDouble("p50Ms", 0.0).toFloat(),
            p95Ms = obj.optDouble("p95Ms", 0.0).toFloat(),
            p99Ms = obj.optDouble("p99Ms", 0.0).toFloat(),
            endPssMb = obj.optDouble("endPssMb", 0.0).toFloat(),
            endNativeMb = obj.optLong("endNativeMb", 0L),
            endGraphicsMb = obj.optDouble("endGraphicsMb", 0.0).toFloat(),
            gcCount = obj.optString("gcCount", "unavailable"),
            artAllocMb = obj.optDouble("artAllocMb", 0.0).toFloat(),
            cascadeSlopeMb = if (obj.has("cascadeSlopeMb")) obj.optDouble("cascadeSlopeMb").toFloat() else null,
            shpoolMisses = obj.optLong("shpoolMisses", 0L),
        )
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    fun computeDiff(baseline: DiagnosticBaseline, snapshot: DiagnosticSnapshot): BaselineDiff {
        val dMiss = (snapshot.framePerformance.deadlineMissPercent ?: 0f) - baseline.missPercent
        val dP95 = (snapshot.framePerformance.p95Ms ?: 0f) - baseline.p95Ms
        val dP99 = (snapshot.framePerformance.p99Ms ?: 0f) - baseline.p99Ms
        val dPss = (snapshot.processPssKb / 1024f) - baseline.endPssMb
        val line = "d_miss=${signed(dMiss)}% d_p95=${signed(dP95)}ms d_p99=${signed(dP99)}ms d_pss=${signed(dPss)}MB"
        return BaselineDiff(
            baselineVersion = "${baseline.versionName} (${baseline.versionCode})",
            deltaMissPercent = dMiss,
            deltaP95Ms = dP95,
            deltaP99Ms = dP99,
            deltaEndPssMb = dPss,
            summaryLine = line,
        )
    }

    private fun signed(v: Float): String =
        (if (v > 0f) "+" else "") + "%.2f".format(Locale.ROOT, v)
}
