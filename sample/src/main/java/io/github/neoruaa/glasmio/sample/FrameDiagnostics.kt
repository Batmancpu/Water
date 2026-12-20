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
    private const val CAPACITY = 2_400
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
        val index = (first + count) % CAPACITY
        pages[index] = page
        gpu[index] = gpuNs
        layout[index] = layoutNs
        draw[index] = drawNs
        durationsNanos[index] = durationNanos
        periodsNanos[index] = periodNanos
        if (count < CAPACITY) count++ else first = (first + 1) % CAPACITY
    }

    fun reset() = synchronized(lock) {
        first = 0
        count = 0
    }

    fun snapshot(): FramePerformanceSnapshot = synchronized(lock) {
        if (count == 0) return@synchronized FramePerformanceSnapshot(0, null, null, null, null, null, null)
        val samples = LongArray(count) { durationsNanos[(first + it) % CAPACITY] }
        val periods = LongArray(count) { periodsNanos[(first + it) % CAPACITY] }
        val misses = samples.indices.count { samples[it] > periods[it] }
        val details = (0 until count).groupBy { pages[(first + it) % CAPACITY] }
            .map { (name, indices) ->
                fun p95(values: LongArray): String {
                    val times = indices.map { values[(first + it) % CAPACITY] }.filter { it >= 0 }.sorted()
                    if (times.isEmpty()) return "unavailable"
                    return "%.2f".format(java.util.Locale.ROOT, times[(times.size * 95 - 1) / 100] / 1e6)
                }
                val late = indices.count { samples[it] > periods[it] }
                "$name late=$late/${indices.size} p95_ms total_adjusted=${p95(durationsNanos)} gpu=${p95(gpu)} layout=${p95(layout)} draw=${p95(draw)}"
            }.joinToString("\n")
        samples.sort()
        val rates = periods.map { (1_000_000_000.0 / it).toFloat() }
        fun percentile(fraction: Double): Float {
            val index = (kotlin.math.ceil(fraction * samples.size).toInt() - 1).coerceIn(0, samples.lastIndex)
            return samples[index] / 1_000_000f
        }
        FramePerformanceSnapshot(
            sampleCount = count, breakdown = details,
            minRefreshHz = rates.minOrNull(),
            maxRefreshHz = rates.maxOrNull(),
            p50Ms = percentile(0.50),
            p95Ms = percentile(0.95),
            p99Ms = percentile(0.99),
            deadlineMissPercent = misses * 100f / count,
        )
    }
}
