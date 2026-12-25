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
    val fieldBitmapsReplaced: Long = 0L,
    val fieldUploadsSkipped: Long = 0L,
    val fieldUploadNs: Long = 0L,
    val morphFramesDrawn: Long = 0L,
    val morphDrawNs: Long = 0L,
    val morphDrawMaterialNs: Long = 0L,
    val morphDrawFgRecordNs: Long = 0L,
    val morphDrawPortalNs: Long = 0L,
    val morphDrawSourceFgNs: Long = 0L,
    val morphPeakDrawNs: Long = 0L,
    val morphSourceRecordings: Long = 0L,
    val morphPortalDraws: Long = 0L,
    val morphRenderersCreated: Long = 0L,
    val morphRenderersReleased: Long = 0L,
    val shaderPoolHits: Long = 0L,
    val shaderPoolMisses: Long = 0L,
    val shaderAuxHits: Long = 0L,
    val shaderAuxMisses: Long = 0L,
    val navGlassDraws: Long = 0L,
    val submenuNavGlassDraws: Long = 0L,
    val navGlassResizes: Long = 0L,
    val navShadowEffectsCreated: Long = 0L,
    val menuWeightHits: Long = 0L,
    val menuWeightMisses: Long = 0L,
    val menuWeightTypefacesCreated: Long = 0L,
    val submenuPathCombines: Long = 0L,
    val backdropNodesCreated: Long = 0L,
    val backdropNodesDetached: Long = 0L,
    val backdropLayersReleased: Long = 0L,
) {
    val liveMorphRenderers: Long get() = (morphRenderersCreated - morphRenderersReleased).coerceAtLeast(0L)
    val liveFieldBitmaps: Long get() = (fieldBitmapsAllocated - fieldBitmapsCleared - fieldBitmapsReplaced).coerceAtLeast(0L)
    val liveBackdropNodes: Long get() = (backdropNodesCreated - backdropNodesDetached).coerceAtLeast(0L)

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
        fieldBitmapsReplaced = fieldBitmapsReplaced - other.fieldBitmapsReplaced,
        fieldUploadsSkipped = fieldUploadsSkipped - other.fieldUploadsSkipped,
        fieldUploadNs = fieldUploadNs - other.fieldUploadNs,
        morphFramesDrawn = morphFramesDrawn - other.morphFramesDrawn,
        morphDrawNs = morphDrawNs - other.morphDrawNs,
        morphDrawMaterialNs = morphDrawMaterialNs - other.morphDrawMaterialNs,
        morphDrawFgRecordNs = morphDrawFgRecordNs - other.morphDrawFgRecordNs,
        morphDrawPortalNs = morphDrawPortalNs - other.morphDrawPortalNs,
        morphDrawSourceFgNs = morphDrawSourceFgNs - other.morphDrawSourceFgNs,
        morphPeakDrawNs = maxOf(morphPeakDrawNs, 0L),
        morphSourceRecordings = morphSourceRecordings - other.morphSourceRecordings,
        morphPortalDraws = morphPortalDraws - other.morphPortalDraws,
        morphRenderersCreated = morphRenderersCreated - other.morphRenderersCreated,
        morphRenderersReleased = morphRenderersReleased - other.morphRenderersReleased,
        shaderPoolHits = shaderPoolHits - other.shaderPoolHits,
        shaderPoolMisses = shaderPoolMisses - other.shaderPoolMisses,
        shaderAuxHits = shaderAuxHits - other.shaderAuxHits,
        shaderAuxMisses = shaderAuxMisses - other.shaderAuxMisses,
        navGlassDraws = navGlassDraws - other.navGlassDraws,
        submenuNavGlassDraws = submenuNavGlassDraws - other.submenuNavGlassDraws,
        navGlassResizes = navGlassResizes - other.navGlassResizes,
        navShadowEffectsCreated = navShadowEffectsCreated - other.navShadowEffectsCreated,
        menuWeightHits = menuWeightHits - other.menuWeightHits,
        menuWeightMisses = menuWeightMisses - other.menuWeightMisses,
        menuWeightTypefacesCreated = menuWeightTypefacesCreated - other.menuWeightTypefacesCreated,
        submenuPathCombines = submenuPathCombines - other.submenuPathCombines,
        backdropNodesCreated = backdropNodesCreated - other.backdropNodesCreated,
        backdropNodesDetached = backdropNodesDetached - other.backdropNodesDetached,
        backdropLayersReleased = backdropLayersReleased - other.backdropLayersReleased,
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
    @JvmField val fieldBitmapsReplaced = AtomicLong(0L)
    @JvmField val fieldUploadsSkipped = AtomicLong(0L)
    @JvmField val fieldUploadNs = AtomicLong(0L)
    @JvmField val morphFramesDrawn = AtomicLong(0L)
    @JvmField val morphDrawNs = AtomicLong(0L)
    @JvmField val morphDrawMaterialNs = AtomicLong(0L)
    @JvmField val morphDrawFgRecordNs = AtomicLong(0L)
    @JvmField val morphDrawPortalNs = AtomicLong(0L)
    @JvmField val morphDrawSourceFgNs = AtomicLong(0L)
    @JvmField val morphPeakDrawNs = AtomicLong(0L)
    @JvmField val morphSourceRecordings = AtomicLong(0L)
    @JvmField val morphPortalDraws = AtomicLong(0L)
    @JvmField val morphRenderersCreated = AtomicLong(0L)
    @JvmField val morphRenderersReleased = AtomicLong(0L)
    @JvmField val navGlassDraws = AtomicLong(0L)
    @JvmField val submenuNavGlassDraws = AtomicLong(0L)
    @JvmField val navGlassResizes = AtomicLong(0L)
    @JvmField val navShadowEffectsCreated = AtomicLong(0L)
    @JvmField val menuWeightHits = AtomicLong(0L)
    @JvmField val menuWeightMisses = AtomicLong(0L)
    @JvmField val menuWeightTypefacesCreated = AtomicLong(0L)
    @JvmField val submenuPathCombines = AtomicLong(0L)
    @JvmField val backdropNodesCreated = AtomicLong(0L)
    @JvmField val backdropNodesDetached = AtomicLong(0L)
    @JvmField val backdropLayersReleased = AtomicLong(0L)

    // Diagnostic A/B isolation switches (ALWAYS false in normal app usage).
    @Volatile @JvmField var disableMenuMorph: Boolean = false
    @Volatile @JvmField var disableMenuFieldTexture: Boolean = false
    @Volatile @JvmField var disableMenuGlassEffects: Boolean = false
    @Volatile @JvmField var disableSubmenuGlass: Boolean = false
    @Volatile @JvmField var disableSubmenuVarFont: Boolean = false
    @Volatile @JvmField var fixedSizeSubmenuGlass: Boolean = false
    @Volatile @JvmField var disableSubmenuShadows: Boolean = false
    @Volatile @JvmField var disableSubmenuOverlay: Boolean = false
    @Volatile @JvmField var disableSubmenuContentClip: Boolean = false

    fun resetDiagnosticFlags() {
        disableMenuMorph = false
        disableMenuFieldTexture = false
        disableMenuGlassEffects = false
        disableSubmenuGlass = false
        disableSubmenuVarFont = false
        fixedSizeSubmenuGlass = false
        disableSubmenuShadows = false
        disableSubmenuOverlay = false
        disableSubmenuContentClip = false
    }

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

    private class CallerStat {
        val count = AtomicLong(0L)
        val totalNs = AtomicLong(0L)
        val maxNs = AtomicLong(0L)
    }

    private val shaderCallers = java.util.concurrent.ConcurrentHashMap<String, CallerStat>()

    fun recordShaderCompile(caller: String, elapsedNs: Long) {
        val stat = shaderCallers.getOrPut(caller) { CallerStat() }
        stat.count.incrementAndGet()
        stat.totalNs.addAndGet(elapsedNs)
        while (true) {
            val prev = stat.maxNs.get()
            if (elapsedNs <= prev || stat.maxNs.compareAndSet(prev, elapsedNs)) break
        }
    }

    fun formatTopShaderCallers(limit: Int = 14): String = buildString {
        if (shaderCallers.isEmpty()) {
            appendLine("no raw shader compiles recorded yet")
            return@buildString
        }
        shaderCallers.entries
            .sortedByDescending { it.value.totalNs.get() }
            .take(limit)
            .forEach { (caller, stat) ->
                val c = stat.count.get()
                val totalMs = stat.totalNs.get() / 1e6
                val maxMs = stat.maxNs.get() / 1e6
                appendLine("$caller count=${c} total=${"%.1f".format(java.util.Locale.ROOT, totalMs)}ms max=${"%.1f".format(java.util.Locale.ROOT, maxMs)}ms")
            }
    }

    /** R8-safe AGSL shader identifier that survives obfuscation and line-number stripping. */
    fun inferShaderLabel(source: String): String = when {
        source.contains("lensSceneSupport") || source.contains("lensOutputOrigin") -> "control_lens_consumer"
        source.contains("extractWarp") || source.contains("extractOrigin") -> "control_lens_extract"
        source.contains("gaussianAxis") && source.contains("gaussianInputScale") -> "control_lens_gaussian_fused"
        source.contains("gaussianAxis") -> "control_lens_gaussian"
        source.contains("lensSliderShadow") || source.contains("lensAberration") -> "control_lens_scene"
        source.contains("liquidFieldGradient") && source.contains("drawingBounds") -> "menu_portal"
        source.contains("smoothedField") && source.contains("refraction") -> "morph_refraction"
        source.contains("smoothedField") && source.contains("highlight") -> "morph_highlight"
        source.contains("smoothedField") -> "morph_field_shader"
        source.contains("nativeMipOutputSize") -> "nav_glass_mip_down"
        source.contains("nativeAtlasEncode") && source.contains("materialOpacity") -> "nav_glass_completion"
        source.contains("nativeAtlasEncode") && source.contains("unionElements") -> "nav_glass_union"
        source.contains("nativeAtlasEncode") && source.contains("compoundElements") -> "nav_glass_compound"
        source.contains("nativeAtlasEncode") -> "nav_glass_atlas_pass"
        source.contains("nativeEdgeOpacity") && source.contains("appearance_materialOpacity") -> "nav_inner_edge_effect"
        source.contains("nativeEdgeOpacity") -> "nav_inner_edge_mask"
        source.contains("pressCenter") || source.contains("glowProgress") -> "press_highlight"
        source.contains("outerOpacity") && source.contains("lift") -> "nav_shadow_lift"
        source.contains("shadowLift") -> "nav_shadow_lift"
        source.contains("innerShadow") || source.contains("InnerShadow") -> "inner_shadow"
        source.contains("dropShadow") || source.contains("shadowRadius") -> "drop_shadow"
        source.contains("nativeMenuComplete") || source.contains("menuComplete") -> "native_menu_complete"
        source.contains("NativeControlRegion") || source.contains("regionOrigin") -> "native_control_pack"
        source.contains("sidebarExtension") || source.contains("extensionBlur") -> "sidebar_extension_blur"
        source.contains("vibrant") || source.contains("colorMatrix") -> "vibrant_highlight"
        source.contains("dispersion") || source.contains("aberration") -> "glass_refraction"
        source.contains("contour") -> "nav_contact_lens"
        source.contains("sigma") && source.contains("direction") -> "animated_gaussian_blur"
        source.contains("unionElements16") -> "nav_union16"
        source.contains("compoundElements16") -> "nav_compound16"
        else -> {
            val idx = source.indexOf("uniform ")
            val hint = if (idx >= 0) {
                source.substring(idx + 8, minOf(source.length, idx + 48))
                    .substringBefore(';')
                    .trim()
                    .substringAfterLast(' ')
                    .filter { it.isLetterOrDigit() || it == '_' }
                    .take(20)
            } else ""
            if (hint.isNotEmpty()) "agsl_$hint" else "agsl_${source.hashCode().toUInt().toString(16)}"
        }
    }

    fun callerLabel(source: String? = null): String {
        if (source != null) return inferShaderLabel(source)
        val frames = Throwable().stackTrace
        for (f in frames) {
            val cls = f.className
            if (cls.startsWith("io.github.neoruaa.glasmio.") && !cls.contains("GlassTelemetry") &&
                !cls.endsWith("RuntimeShaderKt") && !cls.endsWith("SharedRuntimeShaderPool")
            ) {
                val file = f.fileName ?: cls.substringAfterLast('.')
                return "$file:${f.lineNumber}"
            }
        }
        return "unknown"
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
        fieldBitmapsReplaced = fieldBitmapsReplaced.get(),
        fieldUploadsSkipped = fieldUploadsSkipped.get(),
        fieldUploadNs = fieldUploadNs.get(),
        morphFramesDrawn = morphFramesDrawn.get(),
        morphDrawNs = morphDrawNs.get(),
        morphDrawMaterialNs = morphDrawMaterialNs.get(),
        morphDrawFgRecordNs = morphDrawFgRecordNs.get(),
        morphDrawPortalNs = morphDrawPortalNs.get(),
        morphDrawSourceFgNs = morphDrawSourceFgNs.get(),
        morphPeakDrawNs = morphPeakDrawNs.get(),
        morphSourceRecordings = morphSourceRecordings.get(),
        morphPortalDraws = morphPortalDraws.get(),
        morphRenderersCreated = morphRenderersCreated.get(),
        morphRenderersReleased = morphRenderersReleased.get(),
        shaderPoolHits = SharedRuntimeShaderPool.poolHits.get(),
        shaderPoolMisses = SharedRuntimeShaderPool.poolMisses.get(),
        shaderAuxHits = SharedRuntimeShaderPool.auxHits.get(),
        shaderAuxMisses = SharedRuntimeShaderPool.auxMisses.get(),
        navGlassDraws = navGlassDraws.get(),
        submenuNavGlassDraws = submenuNavGlassDraws.get(),
        navGlassResizes = navGlassResizes.get(),
        navShadowEffectsCreated = navShadowEffectsCreated.get(),
        menuWeightHits = menuWeightHits.get(),
        menuWeightMisses = menuWeightMisses.get(),
        menuWeightTypefacesCreated = menuWeightTypefacesCreated.get(),
        submenuPathCombines = submenuPathCombines.get(),
        backdropNodesCreated = backdropNodesCreated.get(),
        backdropNodesDetached = backdropNodesDetached.get(),
        backdropLayersReleased = backdropLayersReleased.get(),
    )
}
