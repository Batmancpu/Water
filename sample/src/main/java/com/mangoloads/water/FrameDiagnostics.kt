package com.mangoloads.water

import android.view.FrameMetrics
import java.util.Locale
import kotlin.math.ceil

internal data class FramePerformanceSnapshot(
    val sampleCount: Int,
    val minRefreshHz: Float?,
    val maxRefreshHz: Float?,
    val p50Ms: Float?,
    val p95Ms: Float?,
    val p99Ms: Float?,
    val deadlineMissPercent: Float?,
    val breakdown: String = "",
    val longestLateStreak: Int = 0,
    val maxGapMs: Float? = null,
    val overrunP95Ms: Float? = null,
    val overrunMaxMs: Float? = null,
    val windowAttachCount: Int = 0,
    val windowDetachCount: Int = 0,
    val activeWindowCount: Int = 0,
    val droppedReports: Int = 0,
    val invalidSamples: Int = 0,
    val overwrittenSamples: Int = 0,
    val firstDrawCount: Int = 0,
)

internal object FrameDiagnostics {
    private const val CAPACITY = 36_000
    private const val DEFAULT_LIMIT = 2_400

    private val lock = Any()
    private var limit = DEFAULT_LIMIT
    private var discarded = 0
    private var dropped = 0
    private var invalid = 0
    private var first = 0
    private var count = 0

    // Window attachment tracking to catch leaked dialogs/sheets.
    private var windowAttachCount = 0
    private var windowDetachCount = 0
    private var activeWindowCount = 0

    // Stage tracking using integer IDs to avoid per-frame String allocations.
    private val stageNames = ArrayList<String>(64)
    private val stageIds = HashMap<String, Int>(64)
    private const val STAGE_HISTORY = 256
    private val stageHistoryTs = LongArray(STAGE_HISTORY)
    private val stageHistoryId = IntArray(STAGE_HISTORY)
    private var stageHistoryPos = 0
    private var stageHistoryCount = 0
    @Volatile private var currentStageId: Int = 0
    @Volatile private var currentStageName: String? = null

    private fun recordStageLocked(id: Int) {
        currentStageId = id
        val idx = stageHistoryPos % STAGE_HISTORY
        stageHistoryTs[idx] = System.nanoTime()
        stageHistoryId[idx] = id
        stageHistoryPos++
        if (stageHistoryCount < STAGE_HISTORY) stageHistoryCount++
    }

    private fun stageAtLocked(intendedVsyncNs: Long): Int {
        if (intendedVsyncNs <= 0L || stageHistoryCount == 0) return currentStageId
        val newest = stageHistoryPos - 1
        val oldest = (stageHistoryPos - stageHistoryCount).coerceAtLeast(0)
        for (i in newest downTo oldest) {
            val idx = i % STAGE_HISTORY
            if (stageHistoryTs[idx] <= intendedVsyncNs) return stageHistoryId[idx]
        }
        return currentStageId
    }

    var stage: String?
        get() = currentStageName
        set(value) {
            currentStageName = value
            val resolved = value ?: page
            synchronized(lock) {
                recordStageLocked(getOrCreateStageIdLocked(resolved))
            }
        }

    private var currentPageName: String = "Other"
    var page: String
        get() = currentPageName
        set(value) {
            currentPageName = value
            if (currentStageName == null) {
                synchronized(lock) {
                    recordStageLocked(getOrCreateStageIdLocked(value))
                }
            }
        }

    // Direct primitive ring arrays (zero HashMap lookups or String concatenations in hot path).
    private val durationsNanos = LongArray(CAPACITY)
    private val periodsNanos = LongArray(CAPACITY)
    private val rawNanos = LongArray(CAPACITY)
    private val deadlineNanos = LongArray(CAPACITY)
    private val queueNanos = LongArray(CAPACITY)
    private val vsyncDelayNanos = LongArray(CAPACITY)
    private val inputNanos = LongArray(CAPACITY)
    private val animNanos = LongArray(CAPACITY)
    private val syncNanos = LongArray(CAPACITY)
    private val commandsNanos = LongArray(CAPACITY)
    private val swapNanos = LongArray(CAPACITY)
    private val gpuNanos = LongArray(CAPACITY)
    private val layoutNanos = LongArray(CAPACITY)
    private val drawNanos = LongArray(CAPACITY)
    private val overrunNanos = LongArray(CAPACITY)
    private val intendedVsyncNanos = LongArray(CAPACITY)
    private val stageIdPerSample = IntArray(CAPACITY)
    private val isDialogPerSample = BooleanArray(CAPACITY)

    // Key: (stageId shl 1) or (if (dialog) 1 else 0)
    private val firstDrawCounts = HashMap<Int, Int>()
    private val firstDrawMaxNs = HashMap<Int, Long>()

    init {
        stageNames.add("Other")
        stageIds["Other"] = 0
    }

    private fun getOrCreateStageIdLocked(name: String): Int {
        stageIds[name]?.let { return it }
        val id = stageNames.size
        stageNames.add(name)
        stageIds[name] = id
        return id
    }

    fun onWindowAttached() = synchronized(lock) {
        windowAttachCount++
        activeWindowCount++
    }

    fun onWindowDetached() = synchronized(lock) {
        windowDetachCount++
        activeWindowCount = (activeWindowCount - 1).coerceAtLeast(0)
    }

    fun observe(metrics: FrameMetrics, period: Long, lost: Int, dialog: Boolean) {
        // Read all primitive FrameMetrics fields immediately before acquiring lock.
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
        val isFirstDraw = metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L
        val intendedVsync = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        val vsyncTs = metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP)
        val vsyncDelay = if (intendedVsync > 0L && vsyncTs > intendedVsync) vsyncTs - intendedVsync else 0L
        val queue = metrics.getMetric(FrameMetrics.UNKNOWN_DELAY_DURATION)
        val input = metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION)
        val anim = metrics.getMetric(FrameMetrics.ANIMATION_DURATION)
        val sync = metrics.getMetric(FrameMetrics.SYNC_DURATION)
        val commands = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION)
        val swap = metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION)
        val gpu = metrics.getMetric(FrameMetrics.GPU_DURATION)
        val layout = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION)
        val draw = metrics.getMetric(FrameMetrics.DRAW_DURATION)

        synchronized(lock) {
            val sid = stageAtLocked(intendedVsync)
            val key = (sid shl 1) or if (dialog) 1 else 0
            dropped += lost
            if (isFirstDraw) {
                firstDrawCounts[key] = (firstDrawCounts[key] ?: 0) + 1
                val prevMax = firstDrawMaxNs[key] ?: 0L
                if (total > prevMax) firstDrawMaxNs[key] = total
                return
            }
            if (total <= 0L || deadline <= 0L || period <= 0L) {
                invalid++
                return
            }
            val index = (first + count) % limit
            val overrun = total - deadline
            durationsNanos[index] = period + if (overrun > 0L) overrun else 0L
            periodsNanos[index] = period
            rawNanos[index] = total
            deadlineNanos[index] = deadline
            queueNanos[index] = queue
            vsyncDelayNanos[index] = vsyncDelay
            inputNanos[index] = input
            animNanos[index] = anim
            syncNanos[index] = sync
            commandsNanos[index] = commands
            swapNanos[index] = swap
            gpuNanos[index] = gpu
            layoutNanos[index] = layout
            drawNanos[index] = draw
            overrunNanos[index] = overrun
            intendedVsyncNanos[index] = intendedVsync
            stageIdPerSample[index] = sid
            isDialogPerSample[index] = dialog
            if (count < limit) count++ else { discarded++; first = (first + 1) % limit }
        }
    }

    fun record(durationNanos: Long, periodNanos: Long, gpuNs: Long = -1, layoutNs: Long = -1, drawNs: Long = -1) = synchronized(lock) {
        if (durationNanos <= 0L || periodNanos <= 0L) return@synchronized
        val index = (first + count) % limit
        stageIdPerSample[index] = currentStageId
        isDialogPerSample[index] = false
        rawNanos[index] = durationNanos
        deadlineNanos[index] = periodNanos
        queueNanos[index] = -1L
        vsyncDelayNanos[index] = -1L
        inputNanos[index] = -1L
        animNanos[index] = -1L
        syncNanos[index] = -1L
        commandsNanos[index] = -1L
        swapNanos[index] = -1L
        gpuNanos[index] = gpuNs
        layoutNanos[index] = layoutNs
        drawNanos[index] = drawNs
        overrunNanos[index] = durationNanos - periodNanos
        intendedVsyncNanos[index] = -1L
        durationsNanos[index] = durationNanos
        periodsNanos[index] = periodNanos
        if (count < limit) count++ else { discarded++; first = (first + 1) % limit }
    }

    fun reset(benchmark: Boolean = false) = synchronized(lock) {
        limit = if (benchmark) CAPACITY else DEFAULT_LIMIT
        firstDrawCounts.clear()
        firstDrawMaxNs.clear()
        stageNames.clear()
        stageIds.clear()
        stageNames.add("Other")
        stageIds["Other"] = 0
        stageHistoryPos = 0
        stageHistoryCount = 0
        currentStageName = null
        currentPageName = "Other"
        currentStageId = 0
        discarded = 0
        dropped = 0
        invalid = 0
        first = 0
        count = 0
        windowAttachCount = 0
        windowDetachCount = 0
    }

    fun snapshot(): FramePerformanceSnapshot = synchronized(lock) {
        if (count == 0) {
            return@synchronized FramePerformanceSnapshot(
                sampleCount = 0,
                minRefreshHz = null,
                maxRefreshHz = null,
                p50Ms = null,
                p95Ms = null,
                p99Ms = null,
                deadlineMissPercent = null,
                windowAttachCount = windowAttachCount,
                windowDetachCount = windowDetachCount,
                activeWindowCount = activeWindowCount,
                droppedReports = dropped,
                invalidSamples = invalid,
                overwrittenSamples = discarded,
                firstDrawCount = firstDrawCounts.values.sum(),
            )
        }
        val samples = LongArray(count) { durationsNanos[(first + it) % limit] }
        val periods = LongArray(count) { periodsNanos[(first + it) % limit] }
        val overruns = LongArray(count) { overrunNanos[(first + it) % limit].coerceAtLeast(0L) }
        var misses = 0
        var currentStreak = 0
        var longestStreak = 0
        var maxGapNs = 0L
        var prevActVsync = -1L
        var prevSheetVsync = -1L
        for (i in 0 until count) {
            val k = (first + i) % limit
            val isLate = samples[i] > periods[i]
            if (isLate) {
                misses++
                currentStreak++
                if (currentStreak > longestStreak) longestStreak = currentStreak
            } else {
                currentStreak = 0
            }
            val vsync = intendedVsyncNanos[k]
            if (vsync > 0L) {
                if (isDialogPerSample[k]) {
                    if (prevSheetVsync > 0L) {
                        val gap = vsync - prevSheetVsync
                        // Ignore idle holds > 250ms when measuring active motion gap.
                        if (gap in 1L..250_000_000L && gap > maxGapNs) maxGapNs = gap
                    }
                    prevSheetVsync = vsync
                } else {
                    if (prevActVsync > 0L) {
                        val gap = vsync - prevActVsync
                        if (gap in 1L..250_000_000L && gap > maxGapNs) maxGapNs = gap
                    }
                    prevActVsync = vsync
                }
            }
        }

        val groups = LinkedHashMap<Int, MutableList<Int>>()
        for (i in 0 until count) {
            val k = (first + i) % limit
            val key = (stageIdPerSample[k] shl 1) or if (isDialogPerSample[k]) 1 else 0
            groups.getOrPut(key) { ArrayList() }.add(i)
        }

        fun formatKey(key: Int): String {
            val sid = key ushr 1
            val name = stageNames.getOrElse(sid) { "Other" }
            return name + if ((key and 1) == 1) "/sheet" else "/activity"
        }

        fun pct(arr: LongArray, indices: List<Int>, rank: Int): String {
            val vals = ArrayList<Long>(indices.size)
            for (idx in indices) {
                val v = arr[(first + idx) % limit]
                if (v >= 0L) vals.add(v)
            }
            if (vals.isEmpty()) return "unavailable"
            vals.sort()
            return "%.2f".format(Locale.ROOT, vals[(vals.size * rank - 1) / 100] / 1e6)
        }

        fun ms(ns: Long) = if (ns < 0L) "NA" else "%.2f".format(Locale.ROOT, ns / 1e6)

        val phaseArrays = arrayOf(
            "raw" to rawNanos,
            "deadline" to deadlineNanos,
            "vsync_delay" to vsyncDelayNanos,
            "queue" to queueNanos,
            "input" to inputNanos,
            "anim" to animNanos,
            "sync" to syncNanos,
            "commands" to commandsNanos,
            "swap" to swapNanos,
            "gpu" to gpuNanos,
            "layout" to layoutNanos,
            "draw" to drawNanos,
        )

        val details = StringBuilder()
        // Sort worst offenders by total positive overrun descending for immediate triage.
        val sortedGroups = groups.entries.sortedByDescending { (_, indices) ->
            var sum = 0L
            for (idx in indices) {
                val ov = overrunNanos[(first + idx) % limit]
                if (ov > 0L) sum += ov
            }
            sum
        }
        for ((key, indices) in sortedGroups) {
            val name = formatKey(key)
            var late = 0
            var severe = 0
            var streak = 0
            var groupMaxStreak = 0
            var slowIdx = indices[0]
            var slowOverrun = Long.MIN_VALUE
            var totalPositiveOverrun = 0L
            for (idx in indices) {
                val k = (first + idx) % limit
                if (samples[idx] > periods[idx]) {
                    late++
                    streak++
                    if (streak > groupMaxStreak) groupMaxStreak = streak
                } else {
                    streak = 0
                }
                if (samples[idx] - periods[idx] >= periods[idx]) severe++
                val ov = overrunNanos[k]
                if (ov > 0L) totalPositiveOverrun += ov
                if (ov > slowOverrun) {
                    slowOverrun = ov
                    slowIdx = idx
                }
            }
            val kWorst = (first + slowIdx) % limit
            val lowSampleFlag = when {
                indices.size < 20 -> " [exploratory<20]"
                indices.size < 100 -> " [p99<100]"
                else -> ""
            }
            details.append(name)
                .append(" late=").append(late).append('/').append(indices.size)
                .append(" overrun_ge_period=").append(severe)
                .append(" max_streak=").append(groupMaxStreak)
                .append(" sum_overrun_ms=").append("%.1f".format(Locale.ROOT, totalPositiveOverrun / 1e6))
                .append(" adjusted_p50/95/99_ms=")
                .append(pct(durationsNanos, indices, 50)).append('/')
                .append(pct(durationsNanos, indices, 95)).append('/')
                .append(pct(durationsNanos, indices, 99))
                .append(lowSampleFlag)
                .append('\n')
            details.append("p95_ms ")
            for ((label, arr) in phaseArrays) {
                details.append(label).append('=').append(pct(arr, indices, 95)).append(' ')
            }
            details.append('\n')
            details.append("worst_by_overrun_ms ")
            for ((label, arr) in phaseArrays) {
                details.append(label).append('=').append(ms(arr[kWorst])).append(' ')
            }
            details.append('\n')
        }

        val firstDrawSummary = StringBuilder()
        var totalFirstDraws = 0
        for ((key, c) in firstDrawCounts) {
            totalFirstDraws += c
            val maxNs = firstDrawMaxNs[key] ?: 0L
            firstDrawSummary.append(formatKey(key))
                .append(" first_draws=").append(c)
                .append(" max_raw_ms=").append("%.2f".format(Locale.ROOT, maxNs / 1e6))
                .append('\n')
        }

        samples.sort()
        overruns.sort()
        val minRate = periods.minOf { 1_000_000_000.0 / it }.toFloat()
        val maxRate = periods.maxOf { 1_000_000_000.0 / it }.toFloat()
        fun percentile(sorted: LongArray, fraction: Double): Float {
            val index = (ceil(fraction * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)
            return sorted[index] / 1_000_000f
        }

        val breakdown = buildString {
            append("overwritten=").append(discarded)
                .append(" lost_callbacks=").append(dropped)
                .append(" invalid=").append(invalid)
                .append(" longest_late_streak=").append(longestStreak)
                .append(" max_active_gap_ms=").append(if (maxGapNs > 0L) "%.2f".format(Locale.ROOT, maxGapNs / 1e6) else "unavailable")
                .append(" window_attach=").append(windowAttachCount)
                .append(" window_detach=").append(windowDetachCount)
                .append(" active_windows=").append(activeWindowCount)
                .append('\n')
            append(firstDrawSummary)
            append(details)
        }.trimEnd()

        FramePerformanceSnapshot(
            sampleCount = count,
            minRefreshHz = minRate,
            maxRefreshHz = maxRate,
            p50Ms = percentile(samples, 0.50),
            p95Ms = percentile(samples, 0.95),
            p99Ms = percentile(samples, 0.99),
            deadlineMissPercent = misses * 100f / count,
            breakdown = breakdown,
            longestLateStreak = longestStreak,
            maxGapMs = if (maxGapNs > 0L) maxGapNs / 1_000_000f else null,
            overrunP95Ms = percentile(overruns, 0.95),
            overrunMaxMs = overruns.last() / 1_000_000f,
            windowAttachCount = windowAttachCount,
            windowDetachCount = windowDetachCount,
            activeWindowCount = activeWindowCount,
            droppedReports = dropped,
            invalidSamples = invalid,
            overwrittenSamples = discarded,
            firstDrawCount = totalFirstDraws,
        )
    }

    internal data class WindowFrameSummary(
        val totalFrames: Int,
        val lateFrames: Int,
        val p95Ms: Float,
        val worstRawMs: Float,
        val worstAnimMs: Float,
        val worstLayoutMs: Float,
        val worstDrawMs: Float,
        val worstCommandsMs: Float,
        val worstGpuMs: Float,
    )

    fun quickSummary(): WindowFrameSummary = synchronized(lock) {
        if (count == 0) {
            return@synchronized WindowFrameSummary(0, 0, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val samples = LongArray(count) { durationsNanos[(first + it) % limit] }
        var late = 0
        var wRaw = 0L; var wAnim = 0L; var wLay = 0L; var wDraw = 0L; var wCmd = 0L; var wGpu = 0L
        for (i in 0 until count) {
            val k = (first + i) % limit
            if (samples[i] > periodsNanos[k]) late++
            if (rawNanos[k] > wRaw) wRaw = rawNanos[k]
            if (animNanos[k] > wAnim) wAnim = animNanos[k]
            if (layoutNanos[k] > wLay) wLay = layoutNanos[k]
            if (drawNanos[k] > wDraw) wDraw = drawNanos[k]
            if (commandsNanos[k] > wCmd) wCmd = commandsNanos[k]
            if (gpuNanos[k] > wGpu) wGpu = gpuNanos[k]
        }
        samples.sort()
        val p95Idx = (ceil(0.95 * samples.size).toInt() - 1).coerceIn(0, samples.lastIndex)
        WindowFrameSummary(
            totalFrames = count,
            lateFrames = late,
            p95Ms = samples[p95Idx] / 1e6f,
            worstRawMs = wRaw / 1e6f,
            worstAnimMs = wAnim / 1e6f,
            worstLayoutMs = wLay / 1e6f,
            worstDrawMs = wDraw / 1e6f,
            worstCommandsMs = wCmd / 1e6f,
            worstGpuMs = wGpu / 1e6f,
        )
    }

    fun phaseSummaryForStagePrefix(prefix: String): WindowFrameSummary = synchronized(lock) {
        if (count == 0) {
            return@synchronized WindowFrameSummary(0, 0, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val matching = ArrayList<Long>()
        var late = 0
        var wRaw = 0L; var wAnim = 0L; var wLay = 0L; var wDraw = 0L; var wCmd = 0L; var wGpu = 0L
        for (i in 0 until count) {
            val k = (first + i) % limit
            val sName = stageNames.getOrElse(stageIdPerSample[k]) { "Other" }
            if (!sName.startsWith(prefix)) continue
            val d = durationsNanos[k]
            matching.add(d)
            if (d > periodsNanos[k]) late++
            if (rawNanos[k] > wRaw) wRaw = rawNanos[k]
            if (animNanos[k] > wAnim) wAnim = animNanos[k]
            if (layoutNanos[k] > wLay) wLay = layoutNanos[k]
            if (drawNanos[k] > wDraw) wDraw = drawNanos[k]
            if (commandsNanos[k] > wCmd) wCmd = commandsNanos[k]
            if (gpuNanos[k] > wGpu) wGpu = gpuNanos[k]
        }
        if (matching.isEmpty()) {
            return@synchronized WindowFrameSummary(0, 0, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        matching.sort()
        val p95Idx = (ceil(0.95 * matching.size).toInt() - 1).coerceIn(0, matching.lastIndex)
        WindowFrameSummary(
            totalFrames = matching.size,
            lateFrames = late,
            p95Ms = matching[p95Idx] / 1e6f,
            worstRawMs = wRaw / 1e6f,
            worstAnimMs = wAnim / 1e6f,
            worstLayoutMs = wLay / 1e6f,
            worstDrawMs = wDraw / 1e6f,
            worstCommandsMs = wCmd / 1e6f,
            worstGpuMs = wGpu / 1e6f,
        )
    }

    fun groupSummaries(): List<BudgetVerdict> = synchronized(lock) {
        if (count == 0) return@synchronized emptyList()
        val groups = LinkedHashMap<Int, MutableList<Int>>()
        for (i in 0 until count) {
            val k = (first + i) % limit
            val key = (stageIdPerSample[k] shl 1) or if (isDialogPerSample[k]) 1 else 0
            groups.getOrPut(key) { ArrayList() }.add(i)
        }
        val out = ArrayList<BudgetVerdict>(groups.size)
        for ((key, indices) in groups) {
            val name = stageNames.getOrElse(key ushr 1) { "Other" } +
                if ((key and 1) == 1) "/sheet" else "/activity"
            val adj = LongArray(indices.size)
            var late = 0
            var severe = 0
            var streak = 0
            var maxStreak = 0
            var sumOverrun = 0L
            var maxRaw = 0L
            var maxCmd = 0L
            var maxGpu = 0L
            var maxVsync = 0L
            var periodSum = 0.0
            for (pos in indices.indices) {
                val k = (first + indices[pos]) % limit
                val d = durationsNanos[k]
                val p = periodsNanos[k]
                adj[pos] = d
                periodSum += p
                if (d > p) {
                    late++
                    streak++
                    if (streak > maxStreak) maxStreak = streak
                } else streak = 0
                if (d - p >= p) severe++
                val ov = overrunNanos[k]
                if (ov > 0L) sumOverrun += ov
                if (rawNanos[k] > maxRaw) maxRaw = rawNanos[k]
                if (commandsNanos[k] > maxCmd) maxCmd = commandsNanos[k]
                if (gpuNanos[k] > maxGpu) maxGpu = gpuNanos[k]
                if (vsyncDelayNanos[k] > maxVsync) maxVsync = vsyncDelayNanos[k]
            }
            adj.sort()
            val p95 = adj[(adj.size * 95 - 1).coerceAtLeast(0) / 100] / 1e6f
            val p99 = adj[(adj.size * 99 - 1).coerceAtLeast(0) / 100] / 1e6f
            val periodMs = ((periodSum / indices.size) / 1e6).toFloat().coerceAtLeast(8.33f)
            val sumMs = sumOverrun / 1e6f
            val maxRawMs = maxRaw / 1e6f
            out += BudgetVerdict(
                name = name,
                lateCount = late,
                sampleCount = indices.size,
                sumOverrunMs = sumMs,
                p95Ms = p95,
                p99Ms = p99,
                maxRawMs = maxRawMs,
                cmdMaxMs = maxCmd / 1e6f,
                gpuMaxMs = maxGpu / 1e6f,
                vsyncMaxMs = maxVsync / 1e6f,
                overrunGePeriod = severe,
                maxStreak = maxStreak,
                grade = DiagnosticAnalyzer.gradeGroup(p95, sumMs, maxRawMs, severe, maxStreak, periodMs),
            )
        }
        out.sortByDescending { it.sumOverrunMs }
        out
    }

    fun formatTopStagePhases(limitCount: Int = 15): String = synchronized(lock) {
        if (count == 0) return@synchronized "no frames recorded yet\n"
        val groups = LinkedHashMap<Int, MutableList<Int>>()
        for (i in 0 until count) {
            val k = (first + i) % limit
            val key = (stageIdPerSample[k] shl 1) or if (isDialogPerSample[k]) 1 else 0
            groups.getOrPut(key) { ArrayList() }.add(i)
        }
        val sorted = groups.entries.sortedByDescending { (_, indices) ->
            var sum = 0L
            for (idx in indices) {
                val ov = overrunNanos[(first + idx) % limit]
                if (ov > 0L) sum += ov
            }
            sum
        }.take(limitCount)
        val phases = arrayOf(
            "vs" to vsyncDelayNanos,
            "q" to queueNanos,
            "anim" to animNanos,
            "sync" to syncNanos,
            "cmd" to commandsNanos,
            "swap" to swapNanos,
            "gpu" to gpuNanos,
            "lay" to layoutNanos,
            "drw" to drawNanos,
        )
        fun triplet(arr: LongArray, indices: List<Int>): String {
            val vals = ArrayList<Long>(indices.size)
            for (idx in indices) {
                val v = arr[(first + idx) % limit]
                if (v >= 0L) vals.add(v)
            }
            if (vals.isEmpty()) return "na"
            vals.sort()
            val p50 = vals[(vals.size * 50 - 1).coerceAtLeast(0) / 100] / 1e6
            val p95 = vals[(vals.size * 95 - 1).coerceAtLeast(0) / 100] / 1e6
            val max = vals.last() / 1e6
            return "%.1f/%.1f/%.1f".format(Locale.ROOT, p50, p95, max)
        }
        buildString {
            for ((key, indices) in sorted) {
                val name = stageNames.getOrElse(key ushr 1) { "Other" } +
                    if ((key and 1) == 1) "/sheet" else "/activity"
                var late = 0
                var sumOv = 0L
                for (idx in indices) {
                    val k = (first + idx) % limit
                    if (durationsNanos[k] > periodsNanos[k]) late++
                    val ov = overrunNanos[k]
                    if (ov > 0L) sumOv += ov
                }
                append(name)
                    .append(" n=").append(indices.size)
                    .append(" late=").append(late)
                    .append(" sum=").append("%.1f".format(Locale.ROOT, sumOv / 1e6)).append("ms")
                for ((label, arr) in phases) {
                    append(' ').append(label).append('=').append(triplet(arr, indices))
                }
                append('\n')
            }
        }
    }

    fun worstSpikes(limitCount: Int = 10): String = synchronized(lock) {
        if (count == 0) return@synchronized "no frames recorded yet\n"
        val indices = (0 until count).sortedByDescending { overrunNanos[(first + it) % limit] }.take(limitCount)
        buildString {
            for (idx in indices) {
                val k = (first + idx) % limit
                val ovMs = overrunNanos[k] / 1e6
                if (ovMs <= 0.0) continue
                val name = stageNames.getOrElse(stageIdPerSample[k]) { "Other" } +
                    if (isDialogPerSample[k]) "/sheet" else "/activity"
                fun m(v: Long) = if (v < 0L) "na" else "%.1f".format(Locale.ROOT, v / 1e6)
                appendLine(
                    "$name ov=${"%.1f".format(Locale.ROOT, ovMs)}ms raw=${m(rawNanos[k])} dl=${m(deadlineNanos[k])} " +
                        "vs=${m(vsyncDelayNanos[k])} q=${m(queueNanos[k])} anim=${m(animNanos[k])} sync=${m(syncNanos[k])} " +
                        "cmd=${m(commandsNanos[k])} swap=${m(swapNanos[k])} gpu=${m(gpuNanos[k])} " +
                        "lay=${m(layoutNanos[k])} drw=${m(drawNanos[k])}",
                )
            }
        }.ifEmpty { "no late frame spikes recorded\n" }
    }
}
