# Water v0.2.126+ Complete Engine, Leak Fix, Diagnostics v4 & Rename Plan

Status: **ready for mechanical execution** (planning commit — `[skip ci]`)
Base HEAD: `f636f72` (`v0.2.125`, `Water-demo.apk`, SHA-256 `b4039c66d173351a6fac518bb06654061bd9e12541de56575ee2f6461f851e15`)
Target device: OPPO Reno10 5G (`CPH2531`, Android 15 / API 35, `MT6877V/TTZA` / Mali-G68, 1080×2412, density 3.00, `font_scale` 1.15, 60 Hz display supporting 60/90/120 Hz)
Repository: `Batmancpu/Water` (fork of `NEORUAA/Glasmio`)
Related contracts: [PLAYER_INTEGRATION.md](PLAYER_INTEGRATION.md), [WATER_MASTER_PLAN.md](WATER_MASTER_PLAN.md)

> **Execution rule (`AGENTS.md`):** This is a **brick-laying plan**. Execute every brick sequentially without re-reasoning. Do **not** skip verification commands. Do **not** combine unrelated phases into one giant unverified commit — follow the exact commit groups in **Section 6**. Keep **planning commits** tagged `[skip ci]` and strictly separate from **implementation commits** (which must pass GitHub Actions `Build` + `Demo` and publish a new APK on `main` Releases).

---

## Non-Negotiable Invariants

1. **100% Lossless Visual Quality:** No visible visual degradation ("I should not be able to tell no difference by looking at them"). Do not strip blur, refraction, inner shadows, highlights, continuous corners, or spring physics to cheat metrics.
2. **Privacy & Offline Boundary:** Zero `android.permission.INTERNET`, zero runtime network clients, zero analytics/crash uploads, zero automatic uploads, zero unique device identifiers, zero user content/clipboard/URLs/installed-app lists/full private directory paths in diagnostics. `python3 scripts/verify_privacy.py --variant debug` and `--variant demo` MUST pass.
3. **Six Reusable Library Modules Stay Separate:** `:glasmio-core`, `:glasmio-icons`, `:glasmio-glass`, `:glasmio-ui`, `:glasmio-preference`, `:glasmio-scaffold` remain independent of `:sample` (per [PLAYER_INTEGRATION.md](PLAYER_INTEGRATION.md)). Do **not** import `:sample` or Player code into libraries. Do **not** rename library packages or Maven coordinates in this plan (that breaks `PLAYER_INTEGRATION.md` and upstream mergeability).
4. **Terminology:** Use `Horizontal` for the bottom bar style and `"short landscape window"` for the adaptive window policy in all API names, tests, and docs.
5. **Local Research Artifacts:** Store any reusable probes/captures under `.local-research/` (git-ignored).
6. **Build Environment Note:** This VM may be offline for Gradle/Kotlin plugin downloads. Push implementation commits to `main` (or a branch) and verify via GitHub Actions (`build.yml` and `demo.yml`).

---

## 0. Evidence Summary & Proven Root Causes (`v0.2.120 → v0.2.123 → v0.2.125`)

### 0.1 Device Telemetry Progression (OPPO CPH2531, Android 15, 60 Hz)

| Metric | v0.2.120 | v0.2.123 | v0.2.125 |
|---|---:|---:|---:|
| `sample_count` | 2646 | 2821 | 2860 |
| `active_frame_p50_ms` | 16.67 | 16.67 | 16.67 |
| `active_frame_p95_ms` | 60.75 | 49.47 | 49.84 |
| `active_frame_p99_ms` | 129.93 | 108.69 | 130.70 |
| `overrun_p95_ms` | 44.08 | 32.81 | 33.17 |
| `frame_deadline_miss_percent` | 31.97% | 28.25% | **25.77%** |
| `total_elapsed_ms` | 146863 | 142124 | **139653** |
| `process_cpu_ms` | 171958 | 197384 | **159410** |
| `gc_count` / `gc_time_ms` | 23 / 1798 | 11 / 1189 | **10 / 1045** |
| `art_alloc_mb` / `art_freed_mb` | n/a | 578.9 / 494.3 | **473.1 / 352.9** |
| `process_pss_kb` (end) | 883781 | 858623 | **813689** (`total_pss=818472`) |
| `graphics` PSS (end) | 411864 | 347668 | **333512** |
| `native` PSS (end) | 300878 | 358718 | 340063 |
| `native_heap_used_mb` (end) | 349 | 355 | 336 (`peak=361.3`) |
| `missed_targets` | 2 | 1 | **0 (`68/68` = 100%)** |
| `Back/activity` `sum_overrun_ms` / `p99` | 661.3 / 85.68 | 528.4 / 94.15 | **265.4 / 36.60** |
| `Materials/activity` `sum_overrun_ms` / `late` | 384.9 / 15/15 | 426.5 / 18/18 | **273.1 / 18/23** |
| `Controls scroll#7/activity` `sum_overrun_ms` / `>=period` | 628.0 / 20 | 641.7 / 17 | **350.5 / 4** |
| `Controls:Segment:DayWeekMonth` `commands` / `late` | 275.82 / 5/10 | 255.89 / 5/9 | **16.08 / 0/2** |
| `shader_pool_hits` / `misses` | n/a | 289 / 88 | 232 / 85 |
| `aux_hits` / `misses` | n/a | n/a | **133 / 7 (95% hit rate)** |

### 0.2 Smoking-Gun Checkpoints from v0.2.125

```text
menus_popup       native=180.4MB (+10.8MB) pss=713MB (g=420MB) shpool=125/63 shaux=63/3
menus_alert       native=181.9MB (+1.4MB)  pss=734MB (g=437MB) shpool=127/63 shaux=65/4
menus_input_alert native=183.1MB (+1.2MB)  pss=739MB (g=447MB) shpool=128/64 shaux=66/4
menus_cascade_0   native=222.0MB (+37.1MB) pss=899MB (g=562MB) shpool=132/67 shaux=71/4 field=+11(+0.4MB)
menus_cascade_1   native=257.1MB (+33.5MB) pss=936MB (g=554MB) shpool=137/69 shaux=76/5 field=+16(+0.5MB)
menus_cascade_all native=349.3MB (+87.9MB) pss=1000MB(g=542MB) shpool=147/81 shaux=101/5 field=+134(+7.1MB)
menus_popover     native=353.8MB (+4.3MB)  pss=986MB (g=518MB) shpool=148/82 shaux=101/6
touch_menus_all   native=333.9MB (-19.0MB) pss=942MB (g=517MB) [after System.gc(); delay(150)]
```

### 0.3 Exact Proven Root Causes

1. **LINEAR NATIVE LEAK (`+37.1 MB`, `+33.5 MB`, `+87.9 MB` across 6 opens):**
   - `RuntimeShaderPool.uniformSlots()` ([RuntimeShaderCache.kt:183-184](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/RuntimeShaderCache.kt#L183-L184)) rejects **every** `uniform shader` whose name is not `"content"`.
   - `LiquidMorphFieldShader` ([GlassMorphRenderer.kt:1330-1331](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/GlassMorphRenderer.kt#L1330-L1331)) declares `uniform shader smoothedField;`.
   - Result matches telemetry **to the exact integer**: `menus_cascade_0` misses `+3` (`64→67`), `menus_cascade_1` misses `+2` (`67→69`), `menus_cascade_all` (6 opens) misses `+12` (`69→81` = **exactly 2 massive composite SkSL compiles per open**). On Android 15 / Mali-G68, compiling those huge composite SkSL shaders repeatedly expands `libhwui` / SPIR-V / driver arenas that `System.gc()` cannot reclaim.
   - Paths 0 & 1 (`+37.1 MB` / `+33.5 MB`) are ~2.4× larger than paths 2–7 avg (`+14.6 MB`) because they open 2 extra nested submenus (`Sort By`, `Date Added`).
   - Compounded by:
     - `GlasmioMenuAnchorState.release()` ([IosToolbarActionGroup.kt:483](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/IosToolbarActionGroup.kt#L483)) wipes `shaderPrograms = null`, killing prewarm forever after open 0.
     - `NavigationInnerShadowRenderer.release()` ([NavigationInnerShadows.kt:230-242](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NavigationInnerShadows.kt#L230-L242)) clears `maskShaders`/`effectShaders` **without** calling `bindLiquidMenuField(shader, null)`, leaving `RGBA_F16` `BitmapShader`/`Bitmap` references pinned inside `SharedRuntimeShaderPool.auxiliaryCaches` (64-entry LRU).
     - `GlassMorphRenderer.release()` ([GlassMorphRenderer.kt:381-396](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/GlassMorphRenderer.kt#L381-L396)) leaves `source.renderEffect`, `refracted.renderEffect`, `material.renderEffect`, `atlasBacking?.renderEffect`, and `highlightPaint.shader` attached until wrapper GC.
2. **`Touch switch hold` (`commands=356.58 ms`, `gpu=2.18 ms`) & `Touch Controls:Slider:Continuous` (`commands=275.26 ms`, `gpu=4.74 ms`):**
   - Cold first-ever compile of 3 `NativeControlLens` `RuntimeShader`s (`extractSource`, `gaussianSource`, `lensSource`) inside RenderThread `commands` on the very first press (`switch hold` runs first in `WaterExercise`).
   - Underdamped lift spring (`0.625f` damping in `DampedDragAnimation.kt:59-60`) overshoots `lift >= 1.0f` mid-gesture, making `rest = (1f - lift).coerceIn(0f, 1f)` hit `0f` and flipping `producesBlur` (`NativeControlLens.kt:94`) **`3 → 0 → 3` stages mid-gesture**!
   - `recordControlBlur` ([NativeGlassMipPyramid.kt:680-686](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NativeGlassMipPyramid.kt#L680-L686)) omits `.withFullHardwareBacking()`, so `SwitchThumb` and `SliderThumb` create separate Skia `GrTextureEffect` backing domains.
   - `GlasmioSwitch` ([GlassControls.kt:267](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlassControls.kt#L267)) attaches/detaches `Modifier.layerBackdrop(trackBackdrop, reuseContent = true)` on press/release (unlike `GlasmioSlider.kt:391`).
   - `MainActivity.kt:1485` recomposes `"Continuous · ${(value * 100).roundToInt()}%"` row title on every drag frame.
3. **`Touch ColorPicker:Close/sheet` (`late=18/19`, `sum_overrun_ms=717.4 ms`, `gpu=32.11 ms`) & `/activity` (`layout=108.48 ms`):**
   - `IosColorPicker.kt:150` uses `remember(visible, eyedropperSource)` for `sampling`, resetting `sampling = true → false` on frame 1 of dismissal — tearing down `Eyedropper` and inflating 120 `GridCell` `Box`es mid-exit!
   - `IosSheets.kt:734-741` sets `targetGlassFraction = 1f` when `closing == true`, disabling `opaqueSheet = true` and re-enabling FULL translucent Two-Rate glass + `materialBackdrop` + `IosSheetText` triple-`saveLayer` + `sheetCellBackground` `saveLayer` for all 19 closing frames!
   - `ColorPickerGrid` ([IosColorPicker.kt:685-695](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt#L685-L695)) creates 120 `Box` composables (`10×12`).
   - `ColorChannelSlider` ([IosColorPicker.kt:401-425](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt#L401-L425)) uses 4× `BoxWithConstraints` + unconditional lens overlay allocations at rest.
4. **`Touch Fixed open/sheet` (`max_raw_ms=504.49 ms`, `commands=150.27 ms`):**
   - `warmupNativeSheetGlass` ([NavigationGlassFilter.kt:233-252](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NavigationGlassFilter.kt#L233-L252)) is **never called anywhere in the repo**.
   - `glass` starts at `Animatable(1f)` ([IosSheets.kt:718](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosSheets.kt#L718)) even when `largeBackground == true` and `targetGlassFraction == 0f` on frame 1!
   - Frame 1 renders `GlasmioSheetSurface` glass at `alpha = 0f` before `measuredContentHeight` is measured ([IosSheets.kt:821](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosSheets.kt#L821)).
5. **`Touch Menus:AlertRow` (`anim=190.94 ms`, `vsync_delay=318.47 ms`):**
   - `DeferredDetachedCapture` frame-2 `activate()` swap mid-spring.
   - `AlertSurface` allocates/records `exportedBackdrop = alertLensBackdrop` even with no control lenses.
   - Full-screen `Modifier.fillMaxSize().graphicsLayer { scaleX; scaleY; alpha }` ([IosAlerts.kt:205-215](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosAlerts.kt#L205-L215)) forces a full-screen offscreen alpha layer during 404 ms motion.
   - Unremembered `fullScreenProperties` ([IosAlerts.kt:154-163](file:///home/antigravity/Batmancpu/Water/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosAlerts.kt#L154-L163)) and `alertLayerBlock` (`:356-361`).
6. **`GlasmioAdaptiveSlider.kt:246-249, 468-474, 494-518`:** Still 100% ungated at rest (invisible duplicate `alpha(0f).layerBackdrop(source)` + live `Clear` `GlassSurface`).
7. **`touch_messages_all` (`native=+42.9 MB`, `art_alloc=+119.5 MB`, `gc=+2`):**
   - `GlasmioMessageContextMenu.kt:123-128` calls `sourceLayer.record` on every closed redraw.
   - `GlasmioMessageContextMenu.kt:156-165` animates `dimmingLayer` scrim alpha **inside** `.layerBackdrop(dimmingLayer)`, invalidating both popup backdrops every frame.
   - `NavigationGlassUnionShape.kt:18-90` lacks `equals`/`hashCode` and allocates fresh `FloatArray`s / `NativeGlassFilterField` when `nativeField(samplingScale)` changes.
8. **Design-engine gaps (`glasmio-core`, `glasmio-icons`, `glasmio-ui`, `glasmio-scaffold`):**
   - `defaultGlassColors()` defaults to red (`#FF4245`/`#FF3B30`) while `glasmioColorScheme()` defaults to blue (`#0091FF`/`#0088FF`).
   - Button heights, paddings, font sizes, icon spacing, and missing min-width/touch-target/aspect-ratio tokens live hardcoded in `GlassButtons.kt:97-158` instead of `glasmio-core`.
   - `GlasmioSpacing` has only 3 values; `GlasmioMotion` has only 1 generic spring; icon-size, stroke-width, elevation, and full `systemGray` tokens are missing.
   - `glasmio-icons` packs ALL 8,087 canonical SFCompose symbols when `glasmio.sfcompose.sourceRoots` is unset on library builds.
   - `glasmio-scaffold` exposes `miuix-navigation3-ui-android`, `navigation3-runtime`, and `navigationevent-compose` as `api` dependencies.
   - Water currently has `minSdk = 31`; Player (`docs/PLAYER_INTEGRATION.md:32-33`) has `minSdk = 29`.

---

## Phase 1 (P0) — Fix the Linear Native Leak & Popup Churn

### Brick 1.1 — Pool `smoothedField` shaders safely without breaking `contour` rejection
- **Files:**
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/RuntimeShaderCache.kt` (lines 67–118, 183–194, 198–232)
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/LiquidMenuMorphSurface.kt` (near line 718, `bindLiquidMenuField`)
  - `glasmio-glass/src/test/java/io/github/neoruaa/glasmio/glass/render/RuntimeShaderPoolTest.kt`
- **Exact changes:**
  1. In `RuntimeShaderPool`:
     - Add optional constructor parameter:
       `private val resetChildShader: ((RuntimeShader, String) -> Boolean)? = null`
     - Add `val childShaders: List<String> = emptyList()` to `private class Plan(val slots: List<Slot>?, val childShaders: List<String> = emptyList())` and update `uniformSlots(source)` -> return `ParsedUniforms(slots, childShaders)?` (or keep `internal fun uniformSlots(source: String): List<Slot>?` as a wrapper delegating to `internal fun parseUniforms(source: String): ParsedUniforms?` so existing unit tests stay source-compatible!).
     - In `when (type)` at line 183–184:
       - If `name == "content"` and `parts.groupValues[3].isEmpty()`: allowed input shader (unchanged).
       - Else if `name == "smoothedField"` and `parts.groupValues[3].isEmpty()` and `resetChildShader != null`: record `"smoothedField"` in `childShaders` (do **not** reject!).
       - Else (including `"contour"` and any array `shader[N]`): return `null`! **Crucial:** `RuntimeShaderPoolTest.kt:57,86` explicitly asserts `"contour"` is rejected.
     - In `acquire(source)` (after resetting float/int slots, lines 90–99):
       For each `child` in `plan.childShaders`: call `if (resetChildShader?.invoke(shader, child) != true) return null`.
     - In `release(source, shader)` (lines 102–117):
       Before storing `shader` into `idle`, for each `child` in `plan.childShaders`: call `if (resetChildShader?.invoke(shader, child) != true) return` (this IMMEDIATELY drops any pinned `RGBA_F16` `BitmapShader`/`Bitmap` reference as soon as the scope detaches, even while the shader waits idle in the pool!).
  2. In `SharedRuntimeShaderPool` ([RuntimeShaderCache.kt:198-232](file:///home/antigravity/Batmancpu/Water/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/RuntimeShaderCache.kt#L198-L232)):
     - Change `ThreadLocal<RuntimeShaderPool>()` `initialValue()` to pass:
       ```kotlin
       RuntimeShaderPool(
           capacity = 64,
           perSource = 4,
           resetChildShader = { shader, name ->
               if (name == "smoothedField" && isRuntimeShaderSupported()) {
                   io.github.neoruaa.glasmio.glass.bindLiquidMenuField(
                       shader.asAndroidRuntimeShader(),
                       null,
                   )
                   true
               } else {
                   false
               }
           },
       )
       ```
     - **Guard edge case:** wrap `bindLiquidMenuField` inside `try { ...; true } catch (_: RuntimeException) { false }` so a shader declaring `smoothedField` without the companion `smoothedFieldEnabled`/`field*` uniforms fails closed and never crashes.
     - Increase default `RuntimeShaderPool.capacity` from `48` to `64` to accommodate both base and morph-field composite programs without thrashing.
  3. In `RuntimeShaderPoolTest.kt`:
     - Add test `reusedSmoothedFieldProgramResetsChildShaderOnReleaseAndAcquire`: constructs a `RuntimeShaderPool(resetChildShader = ...)` with source declaring `uniform shader content; uniform shader smoothedField; uniform float a;`, verifies `reset` is called on **both** `release` and `acquire`, verifies `contour` is still rejected, and verifies returning `false` from `resetChildShader` drops the shader instead of leasing it.
- **Pass/fail acceptance:** `menus_cascade_1` and `menus_cascade_all` `shpool` misses drop to **`0`** (or `<= 1` cold variant) after `menus_cascade_0`. `RuntimeShaderPoolTest` passes in CI.

### Brick 1.2 — Retain `SharedLiquidMenuShaderPrograms` on `GlasmioMenuAnchorState.release()` & pool transition shaders
- **Files:**
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/IosToolbarActionGroup.kt` (line 483)
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/GlassMorphRenderer.kt` (lines 195–210)
- **Exact changes:**
  1. In `GlasmioMenuAnchorState.release()` (`IosToolbarActionGroup.kt:483`):
     - Do **not** set `shaderPrograms = null` unconditionally when the anchor is only closing a menu. Confirm `shaderPrograms` references only the process-global `ThreadLocal<LiquidMenuShaderPrograms>` (zero `View`/`Context`/`GraphicsLayer`/`Bitmap` references).
     - Inside `release()`, if `shaderPrograms != null`, clear any `smoothedField` input bindings on its portal shader (`bindLiquidMenuField(portal, null)`) while keeping the `shaderPrograms` reference intact for opens 1–7! (Only drop `shaderPrograms = null` if `onForgotten` / anchor permanently disposed — even then, `SharedLiquidMenuShaderPrograms.get()` is already thread-local so `prewarmShaders()` returns the same instance with zero recompile.)
     - In `prewarmShaders()` ensure it checks `shaderPrograms != null` as a fast path so it never re-allocates.
  2. In `GlassMorphRenderer.kt` (lines 195–210):
     - Replace raw `RuntimeShader(TransitionRefractionShader)` and `RuntimeShader(TransitionHighlightShader)` lazy initializers with `SharedRuntimeShaderPool.obtainAuxiliary(...)`.
     - Ensure `release()` unbinds `smoothedField` via `bindLiquidMenuField(it, null)` on both if they declare `smoothedField` (lines 382–385).
- **Fallback/safety:** Wrap `bindLiquidMenuField` with `if (isRuntimeShaderSupported())`.

### Brick 1.3 — Unbind `smoothedField` in `NavigationInnerShadowRenderer.release()`
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NavigationInnerShadows.kt` (lines 230–242)
- **Exact change:**
  Replace lines 237–238 (`maskShaders.clear()` / `effectShaders.clear()`) with:
  ```kotlin
  if (isRuntimeShaderSupported()) {
      maskShaders.forEach { (fieldSource, shader) ->
          if (fieldSource != null) runCatching { bindLiquidMenuField(shader, null) }
      }
      effectShaders.forEach { (fieldSource, shader) ->
          if (fieldSource != null) runCatching { bindLiquidMenuField(shader, null) }
      }
  }
  maskShaders.clear()
  effectShaders.clear()
  ```
  - **Rationale:** `maskShaders` and `effectShaders` hold references to shaders cached in `SharedRuntimeShaderPool.auxiliaryCaches` (64-entry LRU). Without unbinding, the last `RGBA_F16` `BitmapShader`/`Bitmap` stays strongly referenced by the thread-local LRU until evicted!

### Brick 1.4 — Explicitly clear `renderEffect` and `highlightPaint.shader` in `GlassMorphRenderer.release()`
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/GlassMorphRenderer.kt` (lines 381–396)
- **Exact change:**
  Before `releaseOwnedEffectLayers()` (line 392), add:
  ```kotlin
  source.renderEffect = null
  refracted.renderEffect = null
  material.renderEffect = null
  atlasBacking?.renderEffect = null
  highlightPaint.shader = null
  sourceEffect = null
  sourceEffectRadius = Float.NaN
  ```
  - **Rationale:** Releases native `RenderEffect` and `SkShader` chains immediately on detach instead of waiting for `FinalizerDaemon` after wrapper GC. Verify every property name (`source`, `refracted`, `material`, `atlasBacking`, `highlightPaint`, `sourceEffect`, `sourceEffectRadius`) against lines 180–260 of `GlassMorphRenderer.kt` before editing; if any `renderEffect` is cleared inside `releaseOwnedEffectLayers()`, keep it in one place. Also clear `shadowLift` references if held on lines 241–244.

### Brick 1.5 — Stop `GlasmioMessageContextMenu` closed-state recording & `dimmingLayer` invalidation churn
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioMessageContextMenu.kt` (lines 123–128, 156–166)
- **Exact changes:**
  1. Lines 156–166: Currently `dimmingLayer` captures a `Box` whose `drawWithContent` draws `Color.Black.copy(alpha = (if (colors.isDark) 0.48f else 0.20f) * progress.value)`. Every frame of entrance/exit invalidates `dimmingLayer`, which invalidates `materialBackdrop` (`rememberSharedGlassBackdrop(popupBackdrop, dimmingLayer)`), forcing BOTH the reaction bar and context menu popups to re-sample and re-blur every frame!
     - Fix: Draw the **full-opacity or static target dim** on the layer sampled by the backdrop OR separate the visual scrim (`graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }` on a sibling `Box` **not** wrapped in `.layerBackdrop(dimmingLayer)`) so the sampled backdrop stays stable across frames and animates smoothly at zero extra blur cost! **Visual parity check:** verify the scrim tint behind the menu bubble still matches dark `0.48f` / light `0.20f` exactly when settled (`progress == 1f`) and fades smoothly during transition. If the glass refraction must reflect the exact animated dim tint on intermediate frames, quantize scrim invalidations or apply dim tint multiplicatively in the glass shader — never re-record the full-screen `dimmingLayer` at 60 Hz unnecessarily.
  2. Lines 123–128: Gate `sourceLayer.record { this@drawWithContent.drawContent() }` so it records only when invalidated or when a press/long-press capture is pending (instead of recording every single scroll/unrelated draw while closed).
     - Track `var sourceDirty by remember { mutableStateOf(true) }` / `remember { ... }` invalidated on `onGloballyPositioned` or layout/content changes, OR record lazily inside `anchor { ... }` / `drawLayer` when `!alive`. Verify the preview bubble matches pixel-for-pixel when opened.
- **Expected impact:** Cuts `touch_messages_all` `art_alloc_mb` (`+119.5 MB`), `gc` (`+2`), and `native` (`+42.9 MB`).

### Brick 1.6 — Stabilize `NavigationGlassUnionShape` caching (`equals`/`hashCode` + scaled field reuse)
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NavigationGlassUnionShape.kt` (lines 18–90)
- **Exact changes:**
  1. Store immutable `private val snapshotBounds = FloatArray(elements.size * 4)` / reuse `packedBounds`, `packedRadii`, `smoothness`, `minimumDimension`, `outline` to implement `equals(other: Any?): Boolean` and `hashCode(): Int` comparing `outline`, `smoothness`, `minimumDimension`, `elements.size`, `packedBounds.contentEquals(...)`, and `packedRadii.contentEquals(...)`.
  2. In `nativeField(samplingScale)` (lines 71–90): keep `scaledBounds` and `scaledRadii` as reusable fields (avoid allocating fresh `FloatArray(64)` + `FloatArray(32)` if `samplingScale` oscillates). If `samplingScale` matches `scaledFieldScale`, return `scaledField`. Even better: keep a 2-slot `(scale, field)` cache for `1.0f` and `0.5f` (the two scales actually used by navigation bars/sheets).
- **Expected impact:** Eliminates per-frame `NavigationDropShadow` & `DrawBackdropModifier` cache invalidations on compound pill/bar glass surfaces.

### Brick 1.7 — Graceful benchmark menu unmount & post-GC settling
- **File:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt` (lines 2456, 3046, and `menus_*` checkpoint area)
- **Exact changes:**
  1. At `MainActivity.kt:3046`, before setting `lab.menu = 0`, trigger normal close (dismiss gesture / Back / `delay(400L)`) so `GlasmioCascadingMenu.close()` finishes cleanly instead of abruptly cancelling `LaunchedEffect(expanded)` mid-`SurfaceSyncGroup`.
  2. In the post-menu GC diagnostic checkpoint (`touch_menus_all`), change `System.gc(); delay(150)` to `System.gc(); System.runFinalization(); delay(300)` (or two-step `before_gc` and `after_gc_300ms` checkpoints) so `NativeAllocationRegistry` cleaners on `FinalizerDaemon` and HWUI deferred destroys finish before measuring leaked bytes.
  3. Add an optional **A/B diagnostic toggle** (`lab.cascadeMorphEnabled = true` default — zero change to normal app or default benchmark) so if any residual leak remains above `5 MB` after Bricks 1.1–1.4, one report immediately isolates `LiquidMenuMorphSurface` vs `Popup`/`RenderNode`.

---

## Phase 2 (P0/P1) — Eliminate Stalls (`275–504 ms`), `ColorPicker:Close`, `GlasmioAdaptiveSlider` & Visual-Parity Audit

### Brick 2.1 — Eliminate `NativeControlLens` `3 → 0 → 3` mid-gesture stage flip on spring overshoot
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NativeControlLens.kt` (lines 86–105, 777–779)
- **Exact changes:**
  1. Currently (lines 86–94):
     ```kotlin
     val blur = when {
         small && !fullyResting -> 6.dp.toPx() * rest
         tab -> 2.dp.toPx()
         else -> 0f
     }
     val heldTab = tab && !fullyResting && rest == 0f &&
         scope.supportsNativeControlLensPlaneStages && scope.supportsNativeControlLensConsumerSharing
     val producesBlur = blur > 0f && !heldTab
     ```
     Because `DampedDragAnimation.kt:59-60` uses an underdamped spring (`0.625f`), `lift` overshoots `>= 1.0f`, driving `rest = 0f`, `blur = 0f`, `producesBlur = false` mid-gesture! That shrinks `stages` `3 → 0`, drops `controlBlurPlane` to `null`, changes `rects` (`4 → 3`), and reallocates `atlas` mid-drag — then flips back `0 → 3` on release/reversal!
  2. Change `producesBlur` for `small`:
     ```kotlin
     val keepSmallBlurSlot = small && !fullyResting
     val producesBlur = (blur > 0f || keepSmallBlurSlot) && !heldTab
     ```
  3. When `keepSmallBlurSlot && blur <= 0f`, pass `blurRadius = 0f` and ensure `lensHasBlur` uniform is set to **`0f`** (so `nativeControlNatural` at line 778 immediately executes `if (!blurred || lensHasBlur < .5) return nativeAtlasBilinear(lensOrigin + p, 0)` — **100% mathematically identical output**, zero Gaussian blur sampled, zero stage-count flip!).
  4. Guard `gaussianBlur` / `createBlurEffect` creation when `blur <= 0.01f`: skip adding blur work by emitting a pass-through/identity stage (or skipping `gaussian` uniform work via `lensHasBlur = 0f`) while keeping the 3-plane atlas slot count and `storageSize` **constant** across the entire lift gesture.
- **Pass/fail acceptance:** No mid-gesture `stages.size` transition during `switch hold` or `Slider:Continuous`; `commands` spike drops from `275–356 ms` to `< 25 ms`.

### Brick 2.2 — Apply `.withFullHardwareBacking()` in `recordControlBlur`
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NativeGlassMipPyramid.kt` (lines 680–686)
- **Exact change:**
  Mirror `recordControlUnwarpedBlur` (lines 725, 736) by applying `.withFullHardwareBacking()` to the `support` / `planeSize` arguments in `recordControlBlur` (when `fullHardwareBacking` is true) so `SwitchThumb` and `SliderThumb` share one Skia `GrTextureEffect` backing domain.
  - **Double check:** Confirm exact helper signature on `IntSize.withFullHardwareBacking()` in `NativeGlassMipPyramid.kt` before editing (keep existing `fullHardwareBacking: Boolean = false` default behavior unchanged where callers pass `false`).

### Brick 2.3 — Pre-warm `NativeControlLens` & `warmupNativeSheetGlass` once on idle/startup
- **Files:**
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NativeControlLens.kt` (add `warmupSmallControlLensShaders`)
  - `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/NavigationGlassFilter.kt` (already has `warmupNativeSheetGlass` at line 233 — call it!)
  - `sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt` (launch one-time warmup in `LaunchedEffect(Unit)` after first frame commit / idle)
- **Exact changes:**
  1. Add a `@RestrictTo(LIBRARY_GROUP)` or public `warmupNativeControlLensShaders(isDark: Boolean, density: Float)` helper in `NativeControlLens.kt` that compiles the 3 `small = true` shader sources (`extractAtlas`, `gaussianAtlas.16.true`, and `ControlLens...false.true.false.false`) into `NativeThumbProducers` / `NativeControlLensConsumerShaders` **once** (no `Bitmap` or `GraphicsLayer` retained!).
     - Note: `NativeControlLensConsumerPool` is `ThreadLocal` on the UI thread, so call it on `Dispatchers.Main.immediate` after `withFrameNanos {}` once the app is idle (or better: stagger 1 shader per frame across 3 idle frames so startup never stutters!).
  2. Call `warmupNativeSheetGlass(isDark = isDark, glassDiffusion = appearance.glassDiffusion)` (`NavigationGlassFilter.kt:233`) once during initial chrome mount / idle (both Light & Dark or current theme).
  3. **Expected impact:** Eliminates the cold `commands=356 ms` on first `switch hold` and cold `commands=150 ms` on first `Fixed open/sheet`.

### Brick 2.4 — Keep `GlasmioSwitch` `trackBackdrop` attached at rest & isolate `Slider:Continuous` row title
- **Files:**
  - `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlassControls.kt` (line 267)
  - `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioSlider.kt` (line 465)
  - `sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt` (lines 1484–1499)
- **Exact changes:**
  1. `GlassControls.kt:267`: Change `.then(if (appearance.usesRefraction && isLifted) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)` to `.then(if (appearance.usesRefraction) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)` (matching `GlasmioSlider.kt:391` so press frame never allocates a new `GraphicsLayer`).
  2. `GlasmioSlider.kt:465`: Align `isLifted` threshold from `animation.pressProgress > 0f` to `animation.pressProgress > 0.0001f` (matching `GlassControls.kt:208`).
  3. `MainActivity.kt:1484–1499`: Avoid recomposing the parent `GlasmioListRow` + `GlasmioSlider` on every slider drag tick due to `"Continuous · ${(value * 100).roundToInt()}%"`. Either pass a lambda/state-read inside a small leaf `Text` composable (using `derivedStateOf { (value * 100).roundToInt() }`) or render the percentage in `trailing = { SliderPercentLabel { value } }` so the `GlasmioSlider` slot isn't re-evaluated on integer percentage changes.

### Brick 2.5 — Fix `IosColorPicker` premature `sampling = false` reset during dismissal
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt` (lines 150, 189–194)
- **Exact change:**
  1. Line 150: Change:
     `var sampling by remember(visible, eyedropperSource) { mutableStateOf(false) }`
     to:
     `var sampling by remember(eyedropperSource) { mutableStateOf(false) }`
  2. Lines 189–194: Inside `LaunchedEffect(visible)`:
     ```kotlin
     LaunchedEffect(visible) {
         if (visible) {
             mode = 0
             sampling = false
             scrollState.scrollTo(0)
         }
     }
     ```
- **Rationale:** Matches `mode = 0` right next to it! Eliminates tearing down `Eyedropper` and inflating 120 `GridCell` `Box`es on frame 1 of `ColorPicker:Close` (`layout=108.48 ms` / `anim=108.41 ms`!).

### Brick 2.6 — Replace 120 `GridCell` `Box` composables in `ColorPickerGrid` with 1 `Canvas`
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt` (lines 685–695, 849–855)
- **Exact change:**
  1. Replace the `Column { repeat(10) { Row { repeat(12) { GridCell(...) } } } }` (120 layout + 120 semantics + 120 clickable nodes) with a single `Box(Modifier.fillMaxSize().clip(ColorPickerSwatchShape).pointerInput(latestPick) { ... }.drawWithCache { ... })`:
     - Draw the 10×12 swatch grid rectangles using precomputed `IosColorGrid` (zero allocations inside `onDrawBehind`).
     - Draw the selected swatch white inner stroke on top of the cell matching `opaqueColor` (`IosColorGridArgb[r][c] == opaqueColor`).
     - Handle both `detectTapGestures` and `detectDragGestures` by mapping `(pos.x / size.width * 12).toInt().coerceIn(0, 11)` and `(pos.y / size.height * 10).toInt().coerceIn(0, 9)` to `IosColorGrid[r][c]` and calling `latestPick`.
     - Preserve accessibility: attach `Modifier.semantics` with `contentDescription = "Color grid"` and selected swatch hex label (e.g., `stateDescription = "#RRGGBB"`), plus `customActions` or ensure `ComponentBehaviorTest` selectors still work (search `ComponentBehaviorTest.kt` for any `IosColorGrid` / swatch hex assertions before finalizing — if a test clicks a specific hex `contentDescription`, expose virtual `semantics` or keep `GridCell` only as a fallback test tag check? Better: grep `ComponentBehaviorTest.kt` and `MainActivity.kt` for `ColorPicker` selectors and `swatchLabel` first!).
- **Visual parity:** Exact 10×12 cell rects, exact `ColorPickerSwatchShape` clip, exact selection border.

### Brick 2.7 — Replace 4× `BoxWithConstraints` in `ColorChannelSlider` & gate rest lens allocations
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt` (lines 398–435)
- **Exact changes:**
  1. Replace `BoxWithConstraints` (line 405) with a regular `Box` + `var trackWidthPx by remember { mutableIntStateOf(0) }` updated via `.onSizeChanged { trackWidthPx = it.width }`. Compute `knobPx = minOf(with(density) { 34.dp.roundToPx() }, trackWidthPx)` and `travelPx = (trackWidthPx - knobPx).coerceAtLeast(0)`.
     - **Guard edge case:** Guard `if (trackWidthPx <= 0)` on drag fraction division so divide-by-zero / `NaN` cannot occur before first layout!
  2. Gate `rememberControlLensSource(active = useGlass)` (line 403) instead of `active = appearance.usesRefraction`.
  3. Only register `lensOverlay` (`lensOverlay?.anchorModifier`) when `useGlass` (or share one host overlay across the sheet rather than 4 separate subcomposition anchors).

### Brick 2.8 — Fix `IosSheets` cold open `1f → 0f` ramp, invisible frame-1 glass, and closing `0f → 1f` re-ramp
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosSheets.kt` (lines 718, 734–741, 821, 1020–1025)
- **Exact changes:**
  1. Line 718 (`glass` initial value):
     Instead of `val glass = remember(sheetState) { Animatable(1f) }`, compute the initial value:
     ```kotlin
     val initialGlass = if (controllerTop != null && largeBackground) 0f else 1f
     val glass = remember(sheetState) { Animatable(initialGlass) }
     ```
     - **Rationale:** `Fixed` and `fitContent` sheets with `skipPartiallyExpanded = true` start at `largeBackground = true` on frame 1! Starting at `1f` forced an entire open animation through `opaqueSheet = false` (Two-Rate glass + `materialBackdrop` + `IosSheetText` triple-`saveLayer` + `sheetCellBackground` `saveLayer`).
  2. Line 821 (invisible `measuredContentHeight == 0` frame on `contentSized`):
     Skip composing/drawing `GlasmioSheetSurface`'s heavy `navigationGlassBackground` / `CrossWindowBackdrop` / `navigationGlassDropShadow` during the hidden measurement frame when `contentSized && measuredContentHeight == 0` (render only the lightweight content subtree so `onSizeChanged` measures exact height on frame 1 with zero wasted GPU/layer work!).
  3. Lines 734–735 (closing glass re-ramp on `ColorPicker:Close`!):
     ```kotlin
     val closing = controllerTop != null && sheetState.targetValue == GlasmioSheetValue.Hidden
     val targetGlassFraction = if (largeBackground && !closing && sheetState.isVisible) 0f else 1f
     ```
     - **Note on strict visual parity:** When a large/fitted opaque sheet is dismissing (`closing == true`), flipping `targetGlassFraction` `0f → 1f` re-enables full translucent Two-Rate glass + triple-`saveLayer` text for all 19 exit frames (`gpu=32 ms`, `late=18/19`).
     - Change line 735 to keep `opaqueSheet` steady during dismissal when the sheet is already opaque/large (`val targetGlassFraction = if (largeBackground) 0f else 1f`). **Verify visually on CPH2531** during `Fixed close`, `Action close`, and `ColorPicker:Close` — if any transparency flash is desired during dismissal, use a lightweight plain `alpha` fade instead of re-enabling Two-Rate glass + triple-`saveLayer`!

### Brick 2.9 — Gate `GlasmioAdaptiveSlider` completely at rest (mirroring `GlasmioSegmentedControl`)
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioAdaptiveSlider.kt` (lines 246–249, 468–474, 494–518)
- **Exact changes:**
  1. Compute lifted state near lines 244–245:
     ```kotlin
     val isLifted by remember { derivedStateOf { dragKind == 1 || scale.value > 1.0001f } }
     val useGlass = GlasmioTheme.appearance.usesRefraction && isLifted
     ```
  2. Line 247: Gate `rememberControlLensSource(backdrop, active = useGlass)` (instead of `usesBackdrop`).
  3. Lines 468–474: Wrap the invisible `alpha(0f).layerBackdrop(source)` duplicate `AdaptiveContents` subtree in `if (useGlass) { ... }` (mirroring `GlassControls.kt:519-527`).
  4. Lines 494–518: Inside `PlaceControlLens(overlay, active = { isLifted }, visible = showChildThumb)`:
     - When `useGlass` is true: keep the existing `GlassSurface(..., material = NavigationGlassMaterial.Clear, ...)` untouched.
     - When `useGlass` is false: render a lightweight `Box(thumbModifier.alpha(...).background(Color.White.copy(alpha = restingFill.value.coerceIn(0f, 1f)), ConvexCapsule))` containing `AdaptiveThumbGlyph(thumbContent, Color.Black)` + a subtle `0.5.dp` `Color.Black.copy(alpha = 0.08f)` outline stroke so the resting pill looks visually identical at **zero backdrop/mip-pyramid cost**!

### Brick 2.10 — Optimize `IosAlerts` offscreen layer & lazy `exportedBackdrop`
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosAlerts.kt` (lines 154–163, 205–216, 352, 356–361, 379)
- **Exact changes:**
  1. Lines 154–163: Wrap `fullScreenProperties` in `remember(properties) { DialogProperties(...) }`.
  2. Lines 356–361: Wrap `alertLayerBlock` in `remember(...) { ... }`.
  3. Lines 352, 379: Only pass `exportedBackdrop = alertLensBackdrop` when a descendant control lens actually registers/acquires it (lazy pattern matching `GlassSurface.kt:1120-1126`).
  4. Lines 205–216: Replace the full-screen `Modifier.fillMaxSize().graphicsLayer { scaleX; scaleY; alpha }` wrapper with a centered `Box(Modifier.wrapContentSize().padding(48.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value; alpha = opacity.value })` **inside** the `fillMaxSize().windowInsetsPadding(...)` container — keeping the `48.dp` shadow margin inside the alpha layer so exterior shadows are NEVER clipped, while shrinking the offscreen alpha layer by >65% of screen pixels!
  5. Verify `IosAlerts.kt:230-239` does not call `rememberTextMeasurer()` conditionally inside a layout slot that changes (hoist to top of `GlasmioAlertDialog` if inside `BoxWithConstraints`).

### Brick 2.11 — Mandatory Visual-Parity Audit of `47dbd54` (Strict Zero-Difference Check)
Review these **5 changes from `47dbd54`** on CPH2531 side-by-side against `v0.2.120` screenshots (under `.local-research/` if captured). Restore any change where **any** visual difference is perceptible, keeping performance fast via pooling/gating:

| File & Line | What `47dbd54` Changed | Restore Plan If Perceptible |
|---|---|---|
| `GlasmioNavDisplay.kt:849-859` | Replaced `navigationGlassDropShadow(12.dp, offsetY=-3.dp, alpha=0.04f)` with `16.dp` linear horizontal gradient strip (`alpha=0.08f`) | Restore `navigationGlassDropShadow` with pooled shader (already pooled in `5f6d99e`!) and `cacheBlurResult = true` |
| `GlasmioMessageReactionBar.kt:149,191` | Removed `3.dp` animated entrance blur on reaction bar `Row` and `More reactions` emoji button | Restore animated blur using pooled `SharedRuntimeShaderPool.obtainAuxiliary` / `createAnimatedBlurComposeRenderEffect` gated on `blurPx > 0.25f` |
| `IosCascadingMenu.kt:906` | Removed `BlendMode.Luminosity` + `CompositingStrategy.Offscreen` on `GlasmioMenuSeparator` | Restore **only** if separator contrast differs visually over dark/vibrant wallpapers; otherwise document parity pass |
| `IosMenus.kt:597` | Removed `8.dp` animated entrance blur on non-morph, non-popover popup `GlasmioContextMenu` | Restore gated on `blurPx > 0.25f && morphMotion == null && !popoverMotion` after Phase 1 leak fix |
| `GlasmioSlider.kt:466-476` | Replaced `thumbGlassModifier` with white round-rect + `0.75.dp` black `0.08f` border at rest | Keep if visually indistinguishable (white pill at rest has no refraction in UIKit!); if rim highlight differs, draw the static cached rim highlight inside `restingThumbModifier` (zero backdrop cost!) |

---

## Phase 3 — Diagnostic Report v4 Overhaul (AI-Ready, Leak-Detecting, Unprivileged Android 15)

**Goals:**
1. Paste the top ~40 lines into ANY AI agent and instantly see PASS/WARN/FAIL budgets, leak slopes, pool health, and top-5 worst touch groups.
2. Collect every **unprivileged** Android 15 Linux/ART memory & GPU-proxy signal safely with **zero** `INTERNET`, **zero** PII/unique IDs, **zero** root required.
3. Support local **before/after baseline diffing** on-device so every APK update proves improvement immediately.

### Brick 3.1 — Make `DiagnosticSnapshot` & `formatDiagnosticReport()` 100% pure
- **File:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticReport.kt` (moved to `sample/src/main/java/com/mangoloads/water/DiagnosticReport.kt` in Phase 4 — execute Phase 3 under the current package first, then let Phase 4's `git mv` move all files together cleanly!)
- **Exact change:**
  Move ALL live reads OUT of `formatDiagnosticReport(snapshot)` (currently lines 75–76, 102–115, 119–128, 129–139) into `collectDiagnosticReport(context)` / new `collectDiagnosticSnapshot(context): DiagnosticSnapshot`:
  - `socModel`, `hardware`, `board`
  - `Debug.MemoryInfo` (`dalvikPss`, `nativePss`, `summary.java-heap`, `summary.native-heap`, `summary.graphics`, `summary.code`, `summary.stack`, `summary.private-other`, `summary.system`, `summary.total-pss`)
  - `Debug.getRuntimeStat(...)` (`art.gc.gc-count`, `art.gc.gc-time`, `art.gc.bytes-allocated`, `art.gc.bytes-freed`, `art.gc.blocking-gc-count`, `art.gc.blocking-gc-time`)
  - `LiquidMenuFieldTexture` (`bitmapsAllocated`, `bitmapBytesAllocated`, `uploadsSkipped`)
  - `SharedRuntimeShaderPool` (`poolHits`, `poolMisses`, `auxHits`, `auxMisses`)
  - New `ProcSelfMetrics` struct (Brick 3.2)
  - New `List<BudgetVerdict>` & `LeakAnalysis` (Brick 3.3)
  - Optional `BaselineDiff?` (Brick 3.4)
- **Benefit:** `formatDiagnosticReport(snapshot)` becomes deterministic, pure, and 100% JVM unit-testable without Robolectric!

### Brick 3.2 — Add Privacy-Safe Unprivileged Android 15 Telemetry (`ProcSelfReader.kt`)
- **New file:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/ProcSelfReader.kt`
- **All reads wrapped in `runCatching { ... }`, returning `"unavailable"` on SELinux/permission denial — NEVER crash, NEVER log full filesystem paths or other-app names.**
- **Allowlisted data ONLY:**
  1. **`/proc/self/status`** — parse numeric KB/count fields only:
     `VmPeak`, `VmSize`, `VmHWM`, `VmRSS`, `VmData`, `VmSwap`, `Threads`, `FDSize`.
  2. **`/proc/self/smaps_rollup`** — parse numeric KB fields only:
     `Rss`, `Pss`, `Pss_Anon`, `Pss_File`, `Pss_Shmem`, `Private_Clean`, `Private_Dirty`, `SwapPss`.
  3. **`/proc/self/maps`** — aggregate `end - start` **virtual size** grouped strictly by sanitized bucket label:
     - If pathname ends with `.so`: basename ONLY (e.g., `libhwui.so`, `libvulkan_mali.so`, `libglasmio_sdf.so`, `libart.so`).
     - If pathname starts with `[anon:` or `[stack` or `[heap`: keep bracket label truncated to 32 chars (e.g., `[anon:scudo:primary]`, `[anon:dalvik-main space]`, `[anon:libc_malloc]`).
     - If pathname is `/dev/kgsl*`, `/dev/mali*`, `/dev/ashmem*`, `/memfd:*`: keep generic prefix (`dev:mali`, `dev:ashmem`, `memfd`).
     - Everything else (including `/data/app/...`, `/data/user/...`, `/storage/...`, or empty): bucket as `other_file` or `anon_unnamed`. **Never emit full paths or user/package directories!**
     - Return top 10 buckets sorted descending by bytes.
  4. **`/proc/self/fd`** — `File("/proc/self/fd").list()?.size ?: -1` (**integer count only**; never call `readlink` or emit fd targets!).
  5. **Optional `ProfilingManager` hook (API 35+):**
     - Guard behind `Build.VERSION.SDK_INT >= 35` AND explicit user action button `"Capture native heap profile (API 35+)"` inside `Settings -> Diagnostics`.
     - Never invoke automatically during benchmarks or startup. Write only to app-private files dir, never auto-upload.

### Brick 3.3 — Add Compact AI-Ready Digest, Auto Verdict & Leak Detector (`DiagnosticAnalyzer.kt`)
- **New file:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticAnalyzer.kt`
- **Section order in `WATER / GLASMIO` → `WATER LOCAL DIAGNOSTIC REPORT v4`:**
  1. **`=== AI DIGEST (paste this block first) ===`** (max ~45 lines):
     - Header: `app=Water v0.2.X (code) build_type=release api=35 soc=MT6877V/TTZA hz=60.0`
     - Overall verdict: `VERDICT=PASS|WARN|FAIL`
     - Core pacing: `frames=N miss_pct=X% p50/p95/p99=A/B/C overrun_p95/max=D/E longest_streak=F first_draws=G`
     - Memory & leak summary: `pss_end=XMB peak_native=YMB end_native=ZMB gfx=WMB shpool=H/M(rate%) shaux=AH/AM(rate%) field=N(XMB) fd=K threads=T`
     - **Automatic Leak Detector** (computed from checkpoint series `menus_cascade_0`, `menus_cascade_1`, `menus_cascade_all`, `touch_menus_all`, and start→end):
       - `cascade_native_slope_mb_per_open` (FAIL if `> 4.0`, WARN if `> 1.5`, PASS if `<= 1.5`)
       - `cascade_shpool_misses_after_first` (FAIL if `> 2`, WARN if `> 0`, PASS if `== 0`)
       - `gc_reclaim_ratio` (`freed / peak_delta`, WARN if `< 0.5`)
       - `window_balance` (`attach - detach`, FAIL if `!= 1` when active)
     - **Top 5 Worst Groups** (1 line each: `name late=L/N sum=Sms p95=Pms p99=Qms cmd_max=Cms gpu_max=Gms vsync_max=Vms [PASS|WARN|FAIL]`)
     - **Baseline Diff** (1–5 lines if a saved baseline exists: `Δmiss_pct`, `Δp95`, `Δp99`, `Δend_pss`, `Δcascade_slope`)
     - **Actionable Flags** (e.g., `FLAG:SHADER_MISS_ON_REPEAT`, `FLAG:NATIVE_LEAK_LINEAR`, `FLAG:COLD_CMD_STALL>100ms`, `FLAG:SHEET_CLOSE_GLASS`, `FLAG:ART_CHURN>250MB`)
  2. **`PER-ELEMENT BUDGET TABLE`** — every group graded against 60 Hz (`period = 16.67 ms`):
     - `PASS`: `adjusted_p95 <= period` AND `overrun_ge_period == 0` AND `max_streak <= 1`
     - `WARN`: `adjusted_p95 <= period * 2` AND `sum_overrun_ms <= 150`
     - `FAIL`: `adjusted_p95 > period * 2` OR `sum_overrun_ms > 150` OR `max_raw_ms > 200` (first draws reported in separate `FIRST_DRAW` column with `FAIL` if `> 250 ms`, `WARN` if `> 120 ms`)
  3. **`MEMORY, PROC, SMAPS & TOP MAPPINGS`** (raw `Debug.MemoryInfo`, `art.gc.*`, `ProcSelfMetrics`, checkpoint delta table with `Δnative`, `Δpss`, `Δshpool_miss`, `Δshaux_hit`, `Δfield`, `Δart_alloc`)
  4. **`FULL FRAME GROUPS`** (sorted by `sum_overrun_ms`, same schema as v3)
  5. **`DEVICE, DISPLAY, PERMISSIONS & LIMITS`** (same privacy guarantees as v3)

### Brick 3.4 — Local Baseline Save & Diff (`DiagnosticBaselineStore.kt`)
- **New file:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticBaselineStore.kt`
- **Storage:** `File(context.filesDir, "diagnostic-baseline-v4.json")` (strictly app-private, no external permissions, no network).
- **Schema (`org.json.JSONObject`, zero extra deps!):** `versionName`, `versionCode`, `savedAtEpochMs`, `missPercent`, `p50Ms`, `p95Ms`, `p99Ms`, `endPssMb`, `endNativeMb`, `endGraphicsMb`, `gcCount`, `artAllocMb`, `cascadeSlopeMb`, `shpoolMisses`, `perGroupSumOverrunMs` (map of group name → sum).
- **Actions in `WaterReportDialog`:**
  - `Copy AI Digest` (copies ONLY the `AI DIGEST` block — fast 1-tap paste for AI!)
  - `Copy Full` (copies full v4 report)
  - `Save .txt` (existing `MediaStore.Downloads` path)
  - `Share` (existing `Intent.ACTION_SEND`)
  - `Set Baseline` / `Clear Baseline` (saves or deletes local JSON baseline)
- **Fix `DiagnosticReportRow.kt` UI:**
  - Replace deprecated `LocalClipboardManager` (lines 23, 88, 106) with `LocalClipboard` (`ClipData.newPlainText` via `ClipEntry`).
  - Replace cramped 3-button `Row` (line 99) with `FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp))` so 5 compact actions never clip or wrap awkwardly on 1080px screens with `font_scale = 1.15`.

### Brick 3.5 — Unit Tests for Report v4 (`DiagnosticReportTest.kt`)
- **Exact test cases:**
  1. `formatDiagnosticReportV4ContainsDigestAndNoPii` — synthetic snapshot with canary strings NOT present; confirms `AI DIGEST`, `VERDICT=`, `PER-ELEMENT BUDGET TABLE`, `LIMITS` present.
  2. `leakDetectorFlagsLinearCascadeGrowth` — feeds synthetic checkpoints (`+37`, `+33`, `+14` MB/open, `shpool` misses `+3/+2/+12`) and asserts `FLAG:NATIVE_LEAK_LINEAR` and `FLAG:SHADER_MISS_ON_REPEAT` and `VERDICT=FAIL`.
  3. `procMapsSanitizerStripsDirectoryPaths` — feeds `/data/app/~~abc/com.example.secret/base.apk`, `/system/lib64/libhwui.so`, `[anon:scudo:primary]` and asserts ONLY `other_file`, `libhwui.so`, `[anon:scudo:primary]` appear in output (zero `/data/app` or package leaks!).
  4. `baselineDiffComputesExactDeltas` — asserts negative delta formatted for improved `missPercent` / `p95Ms` / `endPssMb`.
  5. `budgetVerdictRulesRespect60HzPeriod` — asserts `PASS`/`WARN`/`FAIL` boundary cases.

---

## Phase 4 — Rename App to `"Water"` & Package/ApplicationId to `"com.mangoloads.water"`

> **Boundary Decision:** Rename **ONLY the `:sample` application** to `"Water"` and `com.mangoloads.water`. Keep the 6 reusable libraries (`:glasmio-core`, `:glasmio-icons`, `:glasmio-glass`, `:glasmio-ui`, `:glasmio-preference`, `:glasmio-scaffold`) on `io.github.neoruaa.glasmio.*` so [PLAYER_INTEGRATION.md](PLAYER_INTEGRATION.md), upstream merges, and `scripts/release_bundle.py` remain 100% intact.

### Brick 4.1 — Gradle, Manifest, Strings & Theme
- `sample/build.gradle.kts`:
  - Line 20: `namespace = "com.mangoloads.water"`
  - Line 23: `applicationId = "com.mangoloads.water"`
  - Leave lines 81, 96–97, 105–108, 122 (`glasmio.symbolFont`, `glasmio_symbols.ttf`, etc.) unchanged so `demo.yml` font extraction stays compatible.
- **Create** `sample/src/main/res/values/strings.xml`:
  ```xml
  <resources>
      <string name="app_name">Water</string>
  </resources>
  ```
- `sample/src/main/AndroidManifest.xml:2`:
  - Change `android:label="Glasmio"` → `android:label="@string/app_name"`
  - Keep `android:theme="@style/Theme.Glasmio"` (or rename to `Theme.Water` in **all 3 files**: `AndroidManifest.xml:2`, `sample/src/main/res/values/styles.xml:2`, `sample/src/main/res/values-night/styles.xml:2`).

### Brick 4.2 — Move Sample Kotlin Packages (`io.github.neoruaa.glasmio.sample` → `com.mangoloads.water`)
Use `git mv` so Git tracks renames cleanly:
- Move `sample/src/main/java/io/github/neoruaa/glasmio/sample/` → `sample/src/main/java/com/mangoloads/water/` (15 files: `DemoFpsCounter.kt`, `DemoPreferences.kt`, `DiagnosticReport.kt`, `DiagnosticReportRow.kt`, `FrameDiagnostics.kt`, `LiquidGlassDemo.kt`, `MainActivity.kt`, `MessageBubblesDemo.kt`, `SampleHeaderEntry.kt`, `TextEditingDemo.kt`, `TypographyDemo.kt`, plus `benchmark/BenchmarkManifest.kt`, `benchmark/BenchmarkTargetRegistry.kt`, `benchmark/BenchmarkTextDriver.kt`, `benchmark/InAppTouchDriver.kt`, plus any new Phase 3 files).
- Move `sample/src/test/java/io/github/neoruaa/glasmio/sample/` → `sample/src/test/java/com/mangoloads/water/` (`DiagnosticReportTest.kt`).
- Move `sample/src/androidTest/java/io/github/neoruaa/glasmio/sample/` → `sample/src/androidTest/java/com/mangoloads/water/` (4 files: `ComponentBehaviorTest.kt`, `ControlGestureOwnershipTest.kt`, `NavigationClockTest.kt`, `NavigationHeaderTest.kt`).
- Remove now-empty `io/github/neoruaa/glasmio/sample/` directories.
- Update every `package` declaration and `import` / fully qualified reference:
  - `io.github.neoruaa.glasmio.sample.benchmark` → `com.mangoloads.water.benchmark`
  - `io.github.neoruaa.glasmio.sample` → `com.mangoloads.water`
  - **CRITICAL:** Do **NOT** replace library imports (`io.github.neoruaa.glasmio.core.*`, `.glass.*`, `.icons.*`, `.preference.*`, `.scaffold.*`, `.ui.*`)!
- Update `DiagnosticReportTest.kt:28`: `packageName = "com.mangoloads.water"`.

### Brick 4.3 — User-Visible Sample Strings & Matching Test Assertions
- `sample/src/main/java/com/mangoloads/water/MainActivity.kt`:
  - Line 176: `"Home" -> "Water"`
  - Line 825: `leading = { Text("Water", ...) }`
  - Line 1034: `GlasmioListRow("Water", detail = version, showTopSeparator = false)`
  - Line 1036: `GlasmioListRow("GitHub", onClick = { uriHandler.openUri("https://github.com/Batmancpu/Water") })` (add an upstream credit row if not present so upstream attribution stays clear per `WATER_MASTER_PLAN.md:16`!)
  - Line 1439: `var preferenceName by rememberSaveable { mutableStateOf("Water") }`
- `sample/src/main/java/com/mangoloads/water/DemoFpsCounter.kt:194`: `HandlerThread("Water FPS")`
- `sample/src/main/java/com/mangoloads/water/DiagnosticReport.kt:55`: `"WATER LOCAL DIAGNOSTIC REPORT v4"`
- **CRITICAL test fixes** (`sample/src/androidTest/java/com/mangoloads/water/ComponentBehaviorTest.kt`):
  - Line 4067: `awaitDisplayed(popupRow and hasText("Water"))` (was `"Glasmio"`)
  - Line 4085: `awaitDisplayed(popupRow and hasText("Water")).performClick()` (was `"Glasmio"`)
  - Leave lines 4005–4006 test tags (`"GlasmioSearchFieldSurface"`, `"GlasmioSearchCancelSurface"`) unchanged if emitted by library `:glasmio-scaffold`/`:glasmio-ui`.
  - Leave lines 266–267, 2336–2337 (`"glasmio_symbols.ttf"`) unchanged.

### Brick 4.4 — Workflows & Verification Script Audit
- **`.github/workflows/build.yml:51` (CRITICAL):**
  Update EVERY `io.github.neoruaa.glasmio.sample.` in `-Pandroid.testInstrumentationRunnerArguments.class=...` to `com.mangoloads.water.`.
- **`.github/workflows/demo.yml`:**
  - Leave lines 18, 55 (`NEORUAA/Glasmio`) and 42–50 (pinned font download SHA-256) intact — `Batmancpu/Water` hits the `else` branch and releases on line 92 (`Batmancpu/Water`).
  - Leave `scripts/verify_privacy.py` unchanged (uses directory globs `sample/src/main`, completely package-agnostic!).

### Brick 4.5 — Explicitly Out of Scope (Do NOT Touch in Phase 4)
Do **not** rename `settings.gradle.kts:8` (`rootProject.name`), `gradle.properties:6-7` (`GROUP`/`VERSION_NAME`), `build.gradle.kts:22,57,87-90`, `glasmio-*/`, `scripts/release_bundle.py`, `scripts/verify_consumer.py`, `scripts/package_sfcompose.py`, `scripts/mirror_github_packages.py`, `scripts/generate_sf_symbol_catalog.py`, or `glasmio_symbols.ttf` / `glasmio_italic.ttf`.

---

## Phase 5 — Complete Self-Contained Water Design & Rendering Engine (`glasmio-core` → `glasmio-icons` → `glasmio-ui` → `glasmio-scaffold` → `glasmio-preference`)

**Goal:** Turn the 6 reusable libraries into a single coherent, complete design & rendering engine covering **colors, icons, text, fonts, styles, tokens, button sizes & aspect ratios, spacing, radii, strokes, elevation, and motion presets** — with **zero breaking changes** to existing public APIs (add new tokens + delegate existing constants to them).

### Brick 5.1 — Unify Color & Accent Tokens (`glasmio-core`)
- **File:** `glasmio-core/src/main/java/io/github/neoruaa/glasmio/core/GlassTokens.kt`
- **Exact changes:**
  1. Fix accent mismatch: check whether existing `defaultGlassColors(isDark)` (`#FF4245`/`#FF3B30` red) is depended upon by screenshot tests; introduce `GlasmioColors.systemBlueLight = Color(0xFF0088FF)`, `systemBlueDark = Color(0xFF0091FF)`, `systemRedLight = Color(0xFFFF3B30)`, `systemRedDark = Color(0xFFFF4245)` and document the canonical theme accent (`GlasmioTheme` uses blue; `defaultGlassColors()` red stays deprecated-documented or unified only after checking sample callers).
  2. Add missing semantic neutral tokens to `GlassColors` (default-valued constructor params or companion extensions so binary compatibility stays safe):
     - `systemGray1..6` (light & dark iOS values)
     - `disabledContent` (replace hardcoded `#404040` / `#BFBFBF` in `GlassButtons.kt:114`)
     - `separatorOpaque` and `separatorNonOpaque`

### Brick 5.2 — Promote Button Size, Aspect-Ratio & Touch-Target Tokens (`glasmio-core` + `glasmio-ui`)
- **Files:**
  - `glasmio-core/src/main/java/io/github/neoruaa/glasmio/core/GlasmioComponentTokens.kt` (**NEW**)
  - `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlassButtons.kt` (lines 97–158)
- **Exact definitions in `GlasmioComponentTokens.kt`:**
  - `data class GlasmioButtonSpec(val height: Dp, val minWidth: Dp, val minTouchTarget: Dp = 48.dp, val horizontalPadding: Dp, val iconSpacing: Dp, val iconSize: Dp, val fontSize: TextUnit, val fontWeight: FontWeight, val maxAspectRatio: Float? = null, val cornerRadius: Dp? = null)`
  - `object GlasmioButtonTokens`:
    - `Small = GlasmioButtonSpec(height = 28.dp, minWidth = 56.dp, minTouchTarget = 48.dp, horizontalPadding = 10.dp, iconSpacing = 4.dp, iconSize = 15.dp, fontSize = 15.sp, fontWeight = FontWeight(510))`
    - `Medium = GlasmioButtonSpec(height = 34.dp, minWidth = 68.dp, minTouchTarget = 48.dp, horizontalPadding = 12.dp, iconSpacing = 4.dp, iconSize = 15.dp, fontSize = 15.sp, fontWeight = FontWeight(510))`
    - `Large = GlasmioButtonSpec(height = 50.dp, minWidth = 88.dp, minTouchTarget = 50.dp, horizontalPadding = 20.dp, iconSpacing = 4.dp, iconSize = 17.dp, fontSize = 17.sp, fontWeight = FontWeight(510))`
    - `ProminentHorizontalPadding = 16.dp`
    - `IconButton = 44.dp` (`minTouchTarget = 48.dp`)
  - Delegate `GlasmioButtonDefaults` constants in `GlassButtons.kt` to `GlasmioButtonTokens.*` (zero visual change, zero breaking API change!).
  - Expose `LocalGlasmioButtonTokens` via `GlasmioTheme.buttonTokens`.

### Brick 5.3 — Complete Token Scales: Spacing, Radii, Icons, Strokes, Elevation & Motion (`glasmio-core`)
- **Files:**
  - `glasmio-core/src/main/java/io/github/neoruaa/glasmio/core/GlasmioTheme.kt`
  - `glasmio-core/src/main/java/io/github/neoruaa/glasmio/core/GlasmioComponentTokens.kt`
- **Exact additions (additive defaults only — zero breaking changes):**
  - `GlasmioSpacing` full scale: `xxs = 2.dp`, `xs = 4.dp`, `compact = 8.dp` (existing), `sm = 12.dp`, `regular = 16.dp` (existing), `cardGap = 20.dp`, `lg = 24.dp`, `section = 32.dp` (existing).
  - `GlasmioRadii`: `extraSmall = 8.dp`, `small = 16.dp`, `medium = 26.dp`, `floating = 32.dp`, `large = 38.dp`, `extraLarge = 44.dp`.
  - `GlasmioIconTokens`: `compact = 16.dp`, `toolbar = 17.dp`, `regular = 20.dp`, `rowSlot = 24.dp`, `prominent = 28.dp`, `checkmark = 17.dp`, `defaultStroke = 1.5.dp`.
  - `GlasmioStrokeTokens`: `hairline = 0.5.dp`, `subtle = 0.75.dp`, `regular = 1.dp`, `focus = 2.dp`.
  - `GlasmioElevationTokens`: named `GlasmioShadowSpec(radius: Dp, offsetY: Dp, alpha: Float)` presets (`Subtle = (8.dp, 2.dp, 0.04f)`, `NavEdge = (12.dp, -3.dp, 0.04f)`, `Floating = (18.dp, 6.dp, 0.10f)`, `Sheet = (28.dp, 8.dp, 0.16f)`).
  - `GlasmioMotion`: keep existing `spring<T>()`, and add named preset accessors matching current component physics numbers verbatim (`controlLift()`, `sheetPresent()`, `alertPresent()`, `menuPanel()`, `tabSwitch()`).
  - `GlasmioSurfaceTokens`: `topBarHeight = 62.dp`, `toolbarControlHeight = 44.dp`, `toolbarActionGap = 8.dp`, `floatingSearchPadding = 10.dp`, `listRowHeight = 52.dp`, `listRowSubtitleHeight = 68.dp`, `bottomBarHeight = 64.dp`.

### Brick 5.4 — Typography & Host Font Contract (`glasmio-core` + `glasmio-icons`)
- **Files:**
  - `glasmio-core/src/main/java/io/github/neoruaa/glasmio/core/GlasmioTypography.kt`
  - `docs/ENGINE_CONSUMING.md` (**NEW** concise consumer guide)
- **Exact additions:**
  1. Add `GlasmioFontConfig(bodyFamily: FontFamily = FontFamily.Default, italicFamily: FontFamily? = null, symbolTypeface: Typeface? = null)` and a `rememberGlasmioFontConfig` helper that caches `Typeface`/`FontFamily` instances cleanly (avoiding repeated `Typeface.create` or `setFontVariationSettings` churn on recomposition).
  2. Keep `scripts/release_bundle.py:63-64` invariant untouched: **no `.ttf`/`.otf` files inside published library AARs**! Host apps provide their own licensed fonts via `GlasmioFontConfig` / `LocalGlasmioSymbolTypeface`.
  3. Explicitly document the 4-tier icon resolution chain (`SfSymbol.kt:237-284`):
     1. Host `LocalGlasmioSymbolTypeface` (if `hasGlyph`)
     2. Custom `LocalGlasmioIconResolver`
     3. Bundled offline `SFCompose` vector assets (`assets/glasmio/sfcompose/`)
     4. `MaterialGlasmioIconResolver` fallback (`material-icons-extended`)

### Brick 5.5 — Icon Packaging Subsetting & Consumer Size Guide (`glasmio-icons`)
- **File:** `glasmio-icons/build.gradle.kts` (lines 61–87) + `docs/ENGINE_CONSUMING.md`
- **Exact changes:**
  1. Do not break default publishing, and document `glasmio.sfcompose.sourceRoots` & `glasmio.sfcompose.keep` clearly so consumer apps can tree-shake down from all 8,087 canonical symbols to only used icons (huge APK size savings!).
  2. Document the `io.github.nevodev:sfcompose:0.1.2` pin and `@Suppress("INVISIBLE_MEMBER")` coupling (`SfComposeIcon.kt:121,131`) so future Compose/SFCompose upgrades don't break unexpectedly.
  3. Add a note in `docs/ENGINE_CONSUMING.md` on the optional future decoupling of `material-icons-extended` (moving fallback into an opt-in artifact) and `:glasmio-scaffold`'s `api` exposure of `miuix-navigation3-ui-android` / `navigation3-runtime`.

### Brick 5.6 — SDK Compatibility & Baseline Profile Blueprint (Zero Runtime Changes Yet)
- Document in `docs/ENGINE_CONSUMING.md` (referencing [PLAYER_INTEGRATION.md](PLAYER_INTEGRATION.md) W05–W06):
  - Current floor: `minSdk = 31`, `compileSdk = 37.1`, AGP `9.4.1`, Kotlin Compose `2.4.21`.
  - Future Player alignment requires audited API-29 variants (no `overrideLibrary`!) with API 31+ effects guarded and tested on API 29, 30, 31, and 35.
  - Macrobenchmark / Baseline Profile blueprint: future `:baselineprofile` Gradle module targeting `com.mangoloads.water` (warming `MainActivity`, `Controls` switch/slider lift, `Fixed` sheet open, `GlasmioCascadingMenu` open, `Materials` scroll, `ColorPicker` open/close) to ship AOT-compiled hot paths in release APKs.

---

## 6. Exact Execution Order, Verification Commands, Commits & Release

Execute in **4 clean, separately-verified implementation commits** on `main` (so every CI run isolates risk cleanly):

### Commit 1 — Phase 1: Fix Linear Native Leak & Popup Churn
- Bricks: **1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 1.7**
- Commit message: `fix(glass,ui): pool smoothedField shaders, retain menu prewarm, unbind inner-shadow bitmaps, and stabilize popup/union caches`
- Verify via CI (`Build` + `Demo`):
  - `RuntimeShaderPoolTest` passes (including new `smoothedField` test and existing `contour` rejection test).
  - `scripts/verify_privacy.py --variant debug` and `--variant demo` pass.
  - All emulator tests in `.github/workflows/build.yml:51` pass.
  - New `v0.2.X` APK published on GitHub Releases.

### Commit 2 — Phase 2: Eliminate Stalls, `ColorPicker:Close`, `Fixed open`, `GlasmioAdaptiveSlider` & `IosAlerts`
- Bricks: **2.1, 2.2, 2.3, 2.4, 2.5, 2.6, 2.7, 2.8, 2.9, 2.10** (+ review **2.11** parity table)
- Commit message: `perf(glass,ui): keep small lens blur slot fixed, prewarm control/sheet shaders, fix ColorPicker/sheet ramps, and gate adaptive slider at rest`
- Verify via CI (`Build` + `Demo`) — check all `ComponentBehaviorTest` / `ControlGestureOwnershipTest` / `SampleNavigationBehaviorTest` tests pass (especially `ColorPicker` and `GlasmioAdaptiveSlider`!).

### Commit 3 — Phase 3: Diagnostic Report v4 Overhaul
- Bricks: **3.1, 3.2, 3.3, 3.4, 3.5**
- Commit message: `feat(diag): overhaul Diagnostic Report v4 with AI digest, leak detector, sanitized proc telemetry, and local baseline diff`
- Verify via CI (`Build` + `Demo`):
  - All 5 new `DiagnosticReportTest` cases pass.
  - `scripts/verify_privacy.py --variant debug` and `--variant demo` pass (confirming zero `INTERNET` / forbidden APIs).

### Commit 4 — Phase 4 & 5: Rename Sample to `Water` / `com.mangoloads.water` & Complete Engine Tokens
- Bricks: **4.1, 4.2, 4.3, 4.4** + **5.1, 5.2, 5.3, 5.4, 5.5, 5.6**
- Commit message: `feat(sample,core): rename app to Water (com.mangoloads.water) and unify core design/motion/button/icon tokens`
- Verify via CI (`Build` + `Demo`):
  - `build.yml:51` runs `com.mangoloads.water.*` tests on emulator and passes 100%.
  - `verify_consumer.py` passes (proving the 6 libraries remain independently consumable!).
  - `scripts/verify_privacy.py --variant debug` and `--variant demo` pass.
  - `Demo` workflow builds, zipaligns (`-P 16 4`), verifies signature, and publishes `Water-demo.apk` on GitHub Releases.

### Final On-Device Verification Pass (Owner runs new APK on OPPO CPH2531)
Pass/fail targets on the new `v0.2.X` v4 report:
- `cascade_shpool_misses_after_first == 0`
- `cascade_native_slope_mb_per_open <= 2.0 MB` (down from `15–37 MB/open`!)
- `Touch switch hold` & `Touch Controls:Slider:Continuous` `commands < 30 ms` (down from `275–356 ms`!)
- `Touch Fixed open/sheet` `max_raw_ms < 120 ms` (down from `504 ms`!)
- `Touch ColorPicker:Close/sheet` `sum_overrun_ms < 150 ms` (down from `717 ms`!)
- `frame_deadline_miss_percent < 12%` (down from `25.77%` — advancing toward the `<1%` continuous-motion goal in `PLAYER_INTEGRATION.md`)
- Visual inspection: **zero perceptible difference** across Light & Dark modes, switches, sliders, cascading menus, sheets, alerts, color picker, reaction bar, and navigation transitions.

---

## Verification Checklist Commands (for local online env or CI parity)

```bash
# 1. Privacy & offline boundary
python3 scripts/verify_privacy.py --variant debug
python3 scripts/verify_privacy.py --variant demo

# 2. Library boundary (matches build.yml:31)
! rg "com\.ljyh\.mei" glasmio-*/src

# 3. Unit tests across all modules
./gradlew testDebugUnitTest --parallel --build-cache --console=plain

# 4. Build sample + androidTest
./gradlew :sample:assembleDebug :sample:assembleDebugAndroidTest --parallel --build-cache --console=plain

# 5. Verify no sample package leaks into libraries
! rg "com\.mangoloads\.water" glasmio-*/src

# 6. Check git status & release
gh run list --limit 5
gh release view --json tagName,name,url,assets
```
