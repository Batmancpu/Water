package io.github.neoruaa.glasmio.sample

internal data class FramePerformanceSnapshot(
    val sampleCount: Int,
    val minRefreshHz: Float?,
    val maxRefreshHz: Float?,
    val p50Ms: Float?,
    val p95Ms: Float?,
    val p99Ms: Float?,
    val deadlineMissPercent: Float?,
    val breakdown: String = "",
)

internal object FrameDiagnostics {
    private const val CAPACITY = 24_000
    @Volatile var stage: String? = null
    private var limit = 2400
    private var discarded = 0
    private var dropped = 0
    private var invalid = 0
    private val phases = linkedMapOf(
        "raw" to android.view.FrameMetrics.TOTAL_DURATION,
        "deadline" to android.view.FrameMetrics.DEADLINE,
        "queue" to android.view.FrameMetrics.UNKNOWN_DELAY_DURATION,
        "input" to android.view.FrameMetrics.INPUT_HANDLING_DURATION,
        "anim" to android.view.FrameMetrics.ANIMATION_DURATION,
        "sync" to android.view.FrameMetrics.SYNC_DURATION,
        "commands" to android.view.FrameMetrics.COMMAND_ISSUE_DURATION,
        "swap" to android.view.FrameMetrics.SWAP_BUFFERS_DURATION,
    )
    private val values = phases.mapValues { LongArray(CAPACITY) }
    private val worst = LongArray(CAPACITY)
    private val firstDraws = mutableMapOf<String, Pair<Int,Long>>()

    fun observe(metrics: android.view.FrameMetrics, period: Long, lost: Int, dialog: Boolean) = synchronized(lock) {
        val name = (stage ?: page) + if (dialog) "/sheet" else "/activity"
        dropped += lost
        val total = metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
        val deadline = metrics.getMetric(android.view.FrameMetrics.DEADLINE)
        if (metrics.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
            val prior = firstDraws[name]
            firstDraws[name] = ((prior?.first ?: 0) + 1) to maxOf(prior?.second ?: 0L, total)
            return@synchronized
        }
        if (total <= 0 || deadline <= 0) {
            invalid++
            return@synchronized
        }
        val index = (first + count) % limit
        for ((key, id) in phases) values.getValue(key)[index] = metrics.getMetric(id)
        worst[index] = total - deadline
        record(period + maxOf(0L, total - deadline), period,
            metrics.getMetric(android.view.FrameMetrics.GPU_DURATION),
            metrics.getMetric(android.view.FrameMetrics.LAYOUT_MEASURE_DURATION),
            metrics.getMetric(android.view.FrameMetrics.DRAW_DURATION))
        pages[index] = name
    }
    private val lock = Any()
    private val durationsNanos = LongArray(CAPACITY)
    private val periodsNanos = LongArray(CAPACITY)
    @Volatile var page = "Other"
    private val pages = Array(CAPACITY) { "Other" }
    private val gpu = LongArray(CAPACITY)
    private val layout = LongArray(CAPACITY)
    private val draw = LongArray(CAPACITY)
    private var first = 0
    private var count = 0

    fun record(durationNanos: Long, periodNanos: Long, gpuNs: Long = -1, layoutNs: Long = -1, drawNs: Long = -1) = synchronized(lock) {
        if (durationNanos <= 0L || periodNanos <= 0L) return@synchronized
        val index = (first + count) % limit
        pages[index] = page
        gpu[index] = gpuNs
        layout[index] = layoutNs
        draw[index] = drawNs
        durationsNanos[index] = durationNanos
        periodsNanos[index] = periodNanos
        if (count < limit) count++ else { discarded++; first = (first + 1) % limit }
    }

    fun reset(benchmark: Boolean = false) = synchronized(lock) {
        limit = if (benchmark) CAPACITY else 2400
        firstDraws.clear()
        discarded = 0
        dropped = 0
        invalid = 0
        first = 0
        count = 0
    }

    fun snapshot(): FramePerformanceSnapshot = synchronized(lock) {
        if (count == 0) return@synchronized FramePerformanceSnapshot(0, null, null, null, null, null, null)
        val samples = LongArray(count) { durationsNanos[(first + it) % limit] }
        val periods = LongArray(count) { periodsNanos[(first + it) % limit] }
        val misses = samples.indices.count { samples[it] > periods[it] }
        val details = (0 until count).groupBy { pages[(first + it) % limit] }
            .map { (name, indices) ->
                fun p95(values: LongArray, rank: Int = 95): String {
                    val times = indices.map { values[(first + it) % limit] }.filter { it >= 0 }.sorted()
                    if (times.isEmpty()) return "unavailable"
                    return "%.2f".format(java.util.Locale.ROOT, times[(times.size * rank - 1) / 100] / 1e6)
                }
                val late = indices.count { samples[it] > periods[it] }
                val slow = indices.maxBy { worst[(first + it) % limit] }
                val k = (first + slow) % limit
                fun ms(ns: Long) = if (ns < 0) "NA" else "%.2f".format(java.util.Locale.ROOT, ns / 1e6)
                val all = values + mapOf("gpu" to gpu, "layout" to layout, "draw" to draw)
                val severe = indices.count { samples[it] - periods[it] >= periods[it] }
                "$name late=$late/${indices.size} overrun_ge_period=$severe adjusted_p50/95/99_ms=${p95(durationsNanos,50)}/${p95(durationsNanos)}/${p95(durationsNanos,99)}\n" +
                    "p95_ms " + all.entries.joinToString(" ") { "${it.key}=${p95(it.value)}" } +
                    "\nworst_by_overrun_ms " + all.entries.joinToString(" ") { "${it.key}=${ms(it.value[k])}" }
            }.joinToString("\n")
        samples.sort()
        val rates = periods.map { (1_000_000_000.0 / it).toFloat() }
        fun percentile(fraction: Double): Float {
            val index = (kotlin.math.ceil(fraction * samples.size).toInt() - 1).coerceIn(0, samples.lastIndex)
            return samples[index] / 1_000_000f
        }
        FramePerformanceSnapshot(
            sampleCount = count, breakdown = "overwritten=$discarded lost_callbacks=$dropped invalid=$invalid\n" +
                firstDraws.entries.joinToString("\n") { (name, data) ->
                    "$name first_draws=${data.first} max_raw_ms=${data.second / 1e6}"
                } + "\n" + details,
            minRefreshHz = rates.minOrNull(),
            maxRefreshHz = rates.maxOrNull(),
            p50Ms = percentile(0.50),
            p95Ms = percentile(0.95),
            p99Ms = percentile(0.99),
            deadlineMissPercent = misses * 100f / count,
        )
    }
}
