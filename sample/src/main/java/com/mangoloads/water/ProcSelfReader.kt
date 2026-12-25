package com.mangoloads.water

import java.io.File

internal data class MapBucket(val label: String, val bytes: Long)

internal data class ProcSelfMetrics(
    val statusKb: Map<String, Long> = emptyMap(),
    val smapsRollupKb: Map<String, Long> = emptyMap(),
    val topMappings: List<MapBucket> = emptyList(),
    val openFdCount: Int = -1,
)

internal data class QuickProcMetrics(
    val libcMallocMb: Float = 0f,
    val devMaliMb: Float = 0f,
    val memfdMb: Float = 0f,
    val openFd: Int = -1,
    val nativeHeapSizeMb: Float = 0f,
    val nativeHeapAllocMb: Float = 0f,
    val nativeHeapFreeMb: Float = 0f,
)

internal object ProcSelfReader {
    private val statusAllowlist = setOf(
        "VmPeak", "VmSize", "VmHWM", "VmRSS", "VmData", "VmSwap", "Threads", "FDSize",
    )
    private val smapsAllowlist = setOf(
        "Rss", "Pss", "Pss_Anon", "Pss_File", "Pss_Shmem", "Private_Clean", "Private_Dirty", "SwapPss",
    )

    fun readMapBucketsBytes(): Map<String, Long> {
        val totals = HashMap<String, Long>()
        runCatching {
            File("/proc/self/maps").forEachLine { line ->
                val firstSpace = line.indexOf(' ')
                if (firstSpace <= 0) return@forEachLine
                val range = line.substring(0, firstSpace)
                val dash = range.indexOf('-')
                if (dash <= 0) return@forEachLine
                val start = range.substring(0, dash).toULongOrNull(16) ?: return@forEachLine
                val end = range.substring(dash + 1).toULongOrNull(16) ?: return@forEachLine
                if (end <= start) return@forEachLine
                val bytes = (end - start).toLong().coerceAtLeast(0L)
                val tokens = line.trim().split(Regex("\\s+"), limit = 6)
                val rawPath = if (tokens.size >= 6) tokens[5] else ""
                val label = sanitizeMapLabel(rawPath)
                totals[label] = (totals[label] ?: 0L) + bytes
            }
        }
        return totals
    }

    fun formatTopVmaDeltas(before: Map<String, Long>, after: Map<String, Long>, limit: Int = 5): String {
        val keys = before.keys + after.keys
        val deltas = keys.mapNotNull { k ->
            val d = (after[k] ?: 0L) - (before[k] ?: 0L)
            if (kotlin.math.abs(d) >= 512L * 1024L) k to (d / (1024f * 1024f)) else null
        }.sortedByDescending { kotlin.math.abs(it.second) }.take(limit)
        if (deltas.isEmpty()) return "none"
        return deltas.joinToString(",") { (k, mb) ->
            "$k:${if (mb > 0f) "+" else ""}${"%.1f".format(java.util.Locale.ROOT, mb)}MB"
        }
    }

    fun quickSnapshot(): QuickProcMetrics {
        val buckets = readMapBucketsBytes()
        val fd = runCatching { File("/proc/self/fd").list()?.size ?: -1 }.getOrDefault(-1)
        val mb = 1024f * 1024f
        val natSize = runCatching { android.os.Debug.getNativeHeapSize() }.getOrDefault(0L)
        val natAlloc = runCatching { android.os.Debug.getNativeHeapAllocatedSize() }.getOrDefault(0L)
        val natFree = runCatching { android.os.Debug.getNativeHeapFreeSize() }.getOrDefault(0L)
        return QuickProcMetrics(
            libcMallocMb = (buckets["[anon:libc_malloc]"] ?: 0L) / mb,
            devMaliMb = (buckets["dev:mali"] ?: 0L) / mb,
            memfdMb = (buckets["memfd"] ?: 0L) / mb,
            openFd = fd,
            nativeHeapSizeMb = natSize / mb,
            nativeHeapAllocMb = natAlloc / mb,
            nativeHeapFreeMb = natFree / mb,
        )
    }

    fun read(): ProcSelfMetrics = ProcSelfMetrics(
        statusKb = runCatching { parseKeyValueKb(File("/proc/self/status").readText(), statusAllowlist) }
            .getOrDefault(emptyMap()),
        smapsRollupKb = runCatching { parseKeyValueKb(File("/proc/self/smaps_rollup").readText(), smapsAllowlist) }
            .getOrDefault(emptyMap()),
        topMappings = runCatching { parseMapsTopBuckets(File("/proc/self/maps").readText(), limit = 10) }
            .getOrDefault(emptyList()),
        openFdCount = runCatching { File("/proc/self/fd").list()?.size ?: -1 }.getOrDefault(-1),
    )

    internal fun parseKeyValueKb(text: String, allowlist: Set<String>): Map<String, Long> {
        val result = LinkedHashMap<String, Long>()
        text.lineSequence().forEach { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) return@forEach
            val key = line.substring(0, colon).trim()
            if (key !in allowlist) return@forEach
            val token = line.substring(colon + 1).trim().split(Regex("\\s+")).firstOrNull()
            val value = token?.toLongOrNull() ?: return@forEach
            result[key] = value
        }
        return result
    }

    internal fun sanitizeMapLabel(rawPath: String): String {
        val path = rawPath.trim()
        if (path.isEmpty()) return "anon_unnamed"
        if (path.endsWith(".so")) {
            return path.substringAfterLast('/').ifEmpty { "other_file" }
        }
        if (path.startsWith("[anon:") || path.startsWith("[stack") || path.startsWith("[heap")) {
            return path.take(32)
        }
        if (path.startsWith("/dev/kgsl")) return "dev:kgsl"
        if (path.startsWith("/dev/mali")) return "dev:mali"
        if (path.startsWith("/dev/ashmem")) return "dev:ashmem"
        if (path.startsWith("/memfd:")) return "memfd"
        return "other_file"
    }

    internal fun parseMapsTopBuckets(text: String, limit: Int = 10): List<MapBucket> {
        val totals = HashMap<String, Long>()
        text.lineSequence().forEach { line ->
            val firstSpace = line.indexOf(' ')
            if (firstSpace <= 0) return@forEach
            val range = line.substring(0, firstSpace)
            val dash = range.indexOf('-')
            if (dash <= 0) return@forEach
            val start = range.substring(0, dash).toULongOrNull(16) ?: return@forEach
            val end = range.substring(dash + 1).toULongOrNull(16) ?: return@forEach
            if (end <= start) return@forEach
            val bytes = (end - start).toLong().coerceAtLeast(0L)
            val tokens = line.trim().split(Regex("\\s+"), limit = 6)
            val rawPath = if (tokens.size >= 6) tokens[5] else ""
            val label = sanitizeMapLabel(rawPath)
            totals[label] = (totals[label] ?: 0L) + bytes
        }
        return totals.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { MapBucket(it.key, it.value) }
    }
}
