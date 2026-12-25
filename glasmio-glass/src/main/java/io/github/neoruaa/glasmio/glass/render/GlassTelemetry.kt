package io.github.neoruaa.glasmio.glass.render

import androidx.annotation.RestrictTo
import java.util.concurrent.atomic.AtomicLong

/** Immutable snapshot of engine counters for zero-guess local diagnostics. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class GlassTelemetrySnapshot(
    val rawShaderCompiles: Long = 0L,
    val rawShaderCompileNs: Long = 0L,
    val menuRawShaderCompiles: Long = 0L,
    val auxEvictions: Long = 0L,
    val renderEffectsCreated: Long = 0L,
    val blurEffectsCreated: Long = 0L,
    val chainEffectsCreated: Long = 0L,
    val sdfBuilds: Long = 0L,
    val sdfBuildNative: Long = 0L,
    val sdfBuildFallback: Long = 0L,
    val sdfBuildNs: Long = 0L,
    val fieldBitmapsAllocated: Long = 0L,
    val fieldBitmapBytes: Long = 0L,
    val fieldBitmapsCleared: Long = 0L,
    val fieldUploadsSkipped: Long = 0L,
    val fieldUploadNs: Long = 0L,
    val morphFramesDrawn: Long = 0L,
    val morphDrawNs: Long = 0L,
    val morphPeakDrawNs: Long = 0L,
    val morphSourceRecordings: Long = 0L,
    val morphPortalDraws: Long = 0L,
    val morphRenderersCreated: Long = 0L,
    val morphRenderersReleased: Long = 0L,
    val shaderPoolHits: Long = 0L,
    val shaderPoolMisses: Long = 0L,
    val shaderAuxHits: Long = 0L,
    val shaderAuxMisses: Long = 0L,
) {
    val liveMorphRenderers: Long get() = (morphRenderersCreated - morphRenderersReleased).coerceAtLeast(0L)
    val liveFieldBitmaps: Long get() = (fieldBitmapsAllocated - fieldBitmapsCleared).coerceAtLeast(0L)

    operator fun minus(other: GlassTelemetrySnapshot): GlassTelemetrySnapshot = GlassTelemetrySnapshot(
        rawShaderCompiles = rawShaderCompiles - other.rawShaderCompiles,
        rawShaderCompileNs = rawShaderCompileNs - other.rawShaderCompileNs,
        menuRawShaderCompiles = menuRawShaderCompiles - other.menuRawShaderCompiles,
        auxEvictions = auxEvictions - other.auxEvictions,
        renderEffectsCreated = renderEffectsCreated - other.renderEffectsCreated,
        blurEffectsCreated = blurEffectsCreated - other.blurEffectsCreated,
        chainEffectsCreated = chainEffectsCreated - other.chainEffectsCreated,
        sdfBuilds = sdfBuilds - other.sdfBuilds,
        sdfBuildNative = sdfBuildNative - other.sdfBuildNative,
        sdfBuildFallback = sdfBuildFallback - other.sdfBuildFallback,
        sdfBuildNs = sdfBuildNs - other.sdfBuildNs,
        fieldBitmapsAllocated = fieldBitmapsAllocated - other.fieldBitmapsAllocated,
        fieldBitmapBytes = fieldBitmapBytes - other.fieldBitmapBytes,
        fieldBitmapsCleared = fieldBitmapsCleared - other.fieldBitmapsCleared,
        fieldUploadsSkipped = fieldUploadsSkipped - other.fieldUploadsSkipped,
        fieldUploadNs = fieldUploadNs - other.fieldUploadNs,
        morphFramesDrawn = morphFramesDrawn - other.morphFramesDrawn,
        morphDrawNs = morphDrawNs - other.morphDrawNs,
        morphPeakDrawNs = maxOf(morphPeakDrawNs, 0L),
        morphSourceRecordings = morphSourceRecordings - other.morphSourceRecordings,
        morphPortalDraws = morphPortalDraws - other.morphPortalDraws,
        morphRenderersCreated = morphRenderersCreated - other.morphRenderersCreated,
        morphRenderersReleased = morphRenderersReleased - other.morphRenderersReleased,
        shaderPoolHits = shaderPoolHits - other.shaderPoolHits,
        shaderPoolMisses = shaderPoolMisses - other.shaderPoolMisses,
        shaderAuxHits = shaderAuxHits - other.shaderAuxHits,
        shaderAuxMisses = shaderAuxMisses - other.shaderAuxMisses,
    )
}

/**
 * Zero-allocation local engine telemetry and opt-in A/B isolation flags.
 * Normal production defaults keep every flag `false` (100% lossless rendering).
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
object GlassTelemetry {
    @JvmField val rawShaderCompiles = AtomicLong(0L)
    @JvmField val rawShaderCompileNs = AtomicLong(0L)
    @JvmField val menuRawShaderCompiles = AtomicLong(0L)
    @JvmField val auxEvictions = AtomicLong(0L)
    @JvmField val renderEffectsCreated = AtomicLong(0L)
    @JvmField val blurEffectsCreated = AtomicLong(0L)
    @JvmField val chainEffectsCreated = AtomicLong(0L)
    @JvmField val sdfBuilds = AtomicLong(0L)
    @JvmField val sdfBuildNative = AtomicLong(0L)
    @JvmField val sdfBuildFallback = AtomicLong(0L)
    @JvmField val sdfBuildNs = AtomicLong(0L)
    @JvmField val fieldBitmapsAllocated = AtomicLong(0L)
    @JvmField val fieldBitmapBytes = AtomicLong(0L)
    @JvmField val fieldBitmapsCleared = AtomicLong(0L)
    @JvmField val fieldUploadsSkipped = AtomicLong(0L)
    @JvmField val fieldUploadNs = AtomicLong(0L)
    @JvmField val morphFramesDrawn = AtomicLong(0L)
    @JvmField val morphDrawNs = AtomicLong(0L)
    @JvmField val morphPeakDrawNs = AtomicLong(0L)
    @JvmField val morphSourceRecordings = AtomicLong(0L)
    @JvmField val morphPortalDraws = AtomicLong(0L)
    @JvmField val morphRenderersCreated = AtomicLong(0L)
    @JvmField val morphRenderersReleased = AtomicLong(0L)

    // Diagnostic A/B isolation switches (ALWAYS false in normal app usage).
    @Volatile @JvmField var disableMenuMorph: Boolean = false
    @Volatile @JvmField var disableMenuFieldTexture: Boolean = false
    @Volatile @JvmField var disableMenuGlassEffects: Boolean = false

    /** Optional local listener invoked by menu hosts on open/close for user-experience tracing. */
    @Volatile @JvmField var onMenuEvent: ((kind: String, opening: Boolean) -> Unit)? = null

    fun recordPeakMorphDrawNs(ns: Long) {
        while (true) {
            val prev = morphPeakDrawNs.get()
            if (ns <= prev || morphPeakDrawNs.compareAndSet(prev, ns)) return
        }
    }

    fun resetPeakMorphDrawNs() {
        morphPeakDrawNs.set(0L)
    }

    fun snapshot(): GlassTelemetrySnapshot = GlassTelemetrySnapshot(
        rawShaderCompiles = rawShaderCompiles.get(),
        rawShaderCompileNs = rawShaderCompileNs.get(),
        menuRawShaderCompiles = menuRawShaderCompiles.get(),
        auxEvictions = auxEvictions.get(),
        renderEffectsCreated = renderEffectsCreated.get(),
        blurEffectsCreated = blurEffectsCreated.get(),
        chainEffectsCreated = chainEffectsCreated.get(),
        sdfBuilds = sdfBuilds.get(),
        sdfBuildNative = sdfBuildNative.get(),
        sdfBuildFallback = sdfBuildFallback.get(),
        sdfBuildNs = sdfBuildNs.get(),
        fieldBitmapsAllocated = fieldBitmapsAllocated.get(),
        fieldBitmapBytes = fieldBitmapBytes.get(),
        fieldBitmapsCleared = fieldBitmapsCleared.get(),
        fieldUploadsSkipped = fieldUploadsSkipped.get(),
        fieldUploadNs = fieldUploadNs.get(),
        morphFramesDrawn = morphFramesDrawn.get(),
        morphDrawNs = morphDrawNs.get(),
        morphPeakDrawNs = morphPeakDrawNs.get(),
        morphSourceRecordings = morphSourceRecordings.get(),
        morphPortalDraws = morphPortalDraws.get(),
        morphRenderersCreated = morphRenderersCreated.get(),
        morphRenderersReleased = morphRenderersReleased.get(),
        shaderPoolHits = SharedRuntimeShaderPool.poolHits.get(),
        shaderPoolMisses = SharedRuntimeShaderPool.poolMisses.get(),
        shaderAuxHits = SharedRuntimeShaderPool.auxHits.get(),
        shaderAuxMisses = SharedRuntimeShaderPool.auxMisses.get(),
    )
}
