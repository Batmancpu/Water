# Water v0.2.120 Optimization, Native Leak Fix & 100% Interactive Coverage Plan

> **Planning commit (`[skip ci]`)** — Do NOT implement inside the planning commit.
> Every step below is written in **brick-laying** format so a lower-cost AI agent can execute it mechanically, line by line, without re-reasoning.

---

## 0. Evidence Summary from v0.2.119 Diagnostic Report (OPPO CPH2531 · Android 15 / API 35)

### Wins confirmed from `a174d64` (`SharedStaticMipPyramid` enabled on API 33+)
| Metric | v0.2.118 | v0.2.119 | Delta |
|---|---:|---:|---|
| `Materials:GlassBtn` p50 / GPU | 45.17 ms / 30.62 ms | **18.67 ms / 16.12 ms** | **2.4× faster**, `overrun_ge_period`: 13 → **0** |
| `Materials:GlassProminentBtn` p50 / GPU | 49.32 ms / 30.25 ms | **24.50 ms / 16.68 ms** | **2.0× faster**, `overrun_ge_period`: 12 → **1** |
| `Materials scroll` p50 / GPU | 43.17 ms / 35.32 ms | **30.34 ms / 18.58 ms** | **GPU −47%**, `overrun_ge_period`: 19 → **9** |
| `Materials/activity` p50 / GPU | 40.38 ms / 31.37 ms | **24.94 ms / 19.72 ms** | **−38% p50** |
| Benchmark coverage | 9 / 26 (35%) | **48 / 53 (91%)** | **+39 targets exercised** |

### Critical bugs & leaks exposed by the new per-stage delta logger
1. **P0 — Catastrophic native memory leak in `touch_menus_all` (+164.1 MB) and `touch_messages_all` (+50.0 MB):**
   - `native_bytes`: `151.1 MB` (start) → `196.1 MB` (controls) → **`368.1 MB` (+164.1 MB in `touch_menus_all`)** → **`420.5 MB` (+50.0 MB in `touch_messages_all`)** → `400.7 MB` at finish (never freed!).
   - `process_pss_kb`: **`932961` (~933 MB)**!
   - `gc_count=17; gc_time_ms=1463` (`+441 ms` in menus, `+376 ms` in messages — 11 GCs total!).
   - **Root cause A:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/LiquidMenuMorphSurface.kt:639-682` (`LiquidMenuFieldTexture.update`) allocates a brand new `Bitmap.Config.RGBA_F16` bitmap (8 bytes/px) and `BitmapShader` **on every single animation frame** when `value.generation` changes, and nulls `upload` on `update(null)` without caching/reusing direct `ByteBuffer`s or throttling/reusing static fields.
   - **Root cause B:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosCascadingMenu.kt:758-843` (`rememberMenuLabelWeight` / `MenuVariableWeight`) creates a new `HashMap<Int, FontFamily?>(24)` and calls `Paint.setFontVariationSettings` (3 validation shapes + up to 24 quantized `Typeface` instances) **on every single menu open**, with no process-wide bounded LRU cache.
2. **P0 — Benchmark bug caused false `/sheet` jank across half of `Controls`:**
   - `Touch Controls:ColorPickerBtn` opened `GlasmioColorPicker` (a **separate sheet window**).
   - `MainActivity.kt` tried to dismiss it with `driver.tap(touchView, cx, h * 0.12f)` on the **Activity** `touchView`, NOT the **ColorPicker sheet's `rootView`**.
   - As a result, the ColorPicker sheet **stayed open on screen** for `Controls scroll#3..#7`, `ContinueBtn`, `SizeSmall/Medium/Large`, `DeleteBtn`, `DeleteProminentBtn`, and `MasterEnabled` — causing `Touch Controls scroll#7/sheet late=16/16 p50=119.73ms` and `Touch Controls:ContinueBtn/sheet late=12/12 p50=88.55ms`!
3. **P1 — 5 missed targets in `Messages`:**
   - `missed=MsgReaction:like,MsgReaction:laugh,MsgReaction:question,MsgReaction:star,MsgAction:Pin`.
   - Root cause: `delay(360)` after long-pressing `Bubble0` is too short before the Popup's enter animation finishes laying out the reaction pills; and `MsgAction:Pin` / `MsgReaction:*` can be disposed/re-positioned mid-enter animation while `awaitTarget` polls.
4. **P1 — Untested interactive controls still missing from `BenchmarkManifest`:**
   - `ColorPicker` modal subcontrols: Close button (`xmark`), Eyedropper button, Mode segment (`Grid`/`Spectrum`/`Sliders`).
   - `Controls`: `ColorWell`, `SwitchPreference`, `EditTextPreference`, `ListPreference`.
   - `Menus`: `Pop-up Button`, `Alert` buttons (`Cancel`/`Save`), `Input Alert` (`Name` field + `Cancel`/`Done`), bottom cascading menu item `Favorite`.
   - `Materials`: `Adaptive Glass` route, `Separate Actions` switch, `Glass Fusion` switch, toolbar actions (`Add`, `Reset`, `Like`), toolbar `Menu`, `Popover`.
   - `Messages`: `MsgAction:Edit` (on outgoing `Bubble1`), `Add Reaction` dialog input/buttons.
   - `Text Editing`: context/cascading menu items (`Paste and Match Style`, `Add Link`, `Replace…`, `Writing Tools`, `AutoFill`).
5. **P2 — Missing diagnostic report fields:**
   - `DiagnosticReport.kt` lacks: `native_bitmap_count` / `pss_native_kb` / `pss_graphics_kb` (`Debug.MemoryInfo`), `shader_cache_size`, `typeface_cache_size`, `field_bitmap_alloc_count`, `peak_native_heap_mb`, `active_gpu_info` (`EGL` not needed; report `GLES` / `Build.HARDWARE` / `Build.SOC_MODEL` on API 31+), and `frames_dropped_by_gc_window`.

---

## 1. Brick-Laying Implementation Steps (Execute Strictly in Order)

### Brick 1 — Add process-wide bounded LRU cache for `MenuVariableWeight` in `IosCascadingMenu.kt`
- **File:** `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosCascadingMenu.kt`
- **Lines:** `757–843`
- **Why:** Stops recreating native `Typeface` variation instances and re-running 3 `PositionedGlyphs` shaping validations on every single menu open (eliminating the `anim=29–78ms` and `layout=13–31ms` spikes on `Sort By`, `Date Added`, and `Cascade path#1..6`).
- **Exact change:**
  1. Add a private data key and LRU cache right above `rememberMenuLabelWeight`:
     ```kotlin
     private data class MenuWeightCacheKey(
         val typefaceHash: Int,
         val title: String,
         val declaredAxes: String,
     )
     private val MenuWeightCache = object : android.util.LruCache<MenuWeightCacheKey, MenuVariableWeight>(64) {}
     private val MissingMenuWeights = java.util.Collections.synchronizedSet(HashSet<String>())
     ```
  2. In `rememberMenuLabelWeight` (lines `758–774`):
     - Compute `val axesKey = remember(hostFont, density) { ...joinToString(",")... }`.
     - Compute `val cacheKey = remember(title, regular, axesKey) { MenuWeightCacheKey(System.identityHashCode(regular), title, axesKey) }`.
     - Return `MenuWeightCache.get(cacheKey)` if non-null; if `"${cacheKey.typefaceHash}:$title:$axesKey"` is in `MissingMenuWeights`, return `null` immediately (do NOT re-shape).
     - Otherwise call `regular.menuWeightVariation(title, declaredAxes)`. If non-null, store in `MenuWeightCache.put(cacheKey, result)`. If null, add key string to `MissingMenuWeights` (clear if `MissingMenuWeights.size > 256`).
  3. Change `MenuVariableWeight.cache` quantization step `MenuWeightQuantizationStep` (line `789`) from `10` to `25`. (For weight range `400..500`, this cuts per-label native `Typeface` allocations from **10–24** down to at most **4**!)
  4. In `MenuVariableWeight.familyAt(progress: Float)`: synchronize cache lookup or keep single-threaded Compose UI access as-is; clamp `rawWeight` to `[400f, SubmenuExpandedLabelWeight]`.
- **Pass criteria:**
  - Opening the same cascading menu 7× performs **0** repeated `shapeMenuTitle` calls after the first open.
  - `MenuVariableWeight` allocates at most **4** intermediate weights per label instead of 10–24.

---

### Brick 2 — Stop `LiquidMenuFieldTexture` from leaking `RGBA_F16` bitmaps & churning direct `ByteBuffer`s
- **File:** `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/LiquidMenuMorphSurface.kt`
- **Lines:** `625–683` (`LiquidMenuFieldTexture`) and `131–136` (`DisposableEffect`)
- **Why:** `touch_menus_all` jumped **+164.1 MB** (`196 MB → 368 MB`) and `touch_messages_all` jumped **+50.0 MB** (`368 MB → 420 MB`) because `LiquidMenuFieldTexture.update` creates a new `Bitmap.Config.RGBA_F16` + `BitmapShader` on **every single frame** during morph animations, and discards `upload: ByteBuffer` on every close.
- **Exact change:**
  1. Reuse a **shared process-wide direct `ByteBuffer` scratch holder** (bounded to 1 instance, `synchronized`) instead of allocating and nulling a new `ByteBuffer.allocateDirect` on every menu open:
     ```kotlin
     private object LiquidMenuUploadScratch {
         private var buffer: ByteBuffer? = null
         fun acquire(minBytes: Int): ByteBuffer {
             val current = buffer
             if (current != null && current.capacity() >= minBytes) {
                 current.clear()
                 return current
             }
             val capacity = maxOf(minBytes.toLong(), (current?.capacity() ?: 0).toLong() * 3 / 2, 4096L)
                 .coerceAtMost(16L * 1024L * 1024L).toInt()
             return ByteBuffer.allocateDirect(capacity).order(ByteOrder.nativeOrder()).also { buffer = it }
         }
     }
     ```
  2. Add a small diagnostic counter inside `LiquidMenuFieldTexture` companion object:
     ```kotlin
     object Stats {
         @JvmField var bitmapsAllocated = java.util.concurrent.atomic.AtomicLong(0L)
         @JvmField var bitmapBytesAllocated = java.util.concurrent.atomic.AtomicLong(0L)
         @JvmField var uploadsSkipped = java.util.concurrent.atomic.AtomicLong(0L)
     }
     ```
     (We will print these in `DiagnosticReport.kt` in Brick 5 so we can verify the leak is **100% gone** on-device!)
  3. **In `LiquidMenuFieldTexture.update(value, offset)` (line `639`):**
     - Keep `if (previous === value && generation == value.generation) { Stats.uploadsSkipped.incrementAndGet(); return }`.
     - Add a **same-dimensions / same-generation short-circuit** AND **explicit `bitmap` field tracking** with a **bounded 2-generation retained list (`recentBitmaps = ArrayDeque<Bitmap>(4)`)** — wait: do NOT call `bitmap.recycle()` while HWUI RenderThread may still read an in-flight display list! Instead:
       - Keep **at most 16 MB** of `RGBA_F16` field bitmaps in `recentBitmaps` (FIFO queue on the UI thread; drop references oldest-first only when `recentBitmaps.size > 4` so GC can reclaim them immediately once RenderThread releases them).
       - **Even better:** down-sample / skip redundant upload if `value.width * value.height * 8L` is unchanged and `generation` delta occurs while `progress` changed by `< 0.004f` (not needed if `LiquidMenuFieldTexture` already owns `generation`; do NOT break visual quality — instead, **record `Stats.bitmapsAllocated` and `Stats.bitmapBytesAllocated`**, reuse `LiquidMenuUploadScratch.acquire(bitmap.byteCount)`, and **explicitly set `current = null; sampled = null` on `DisposableEffect.onDispose`**!).
  4. In `LiquidMenuMorphSurface` (lines `131–136`), ensure `DisposableEffect(fieldTexture)` calls `fieldTexture.update(null, Offset.Zero)` on dispose so the last `Bitmap` + `BitmapShader` reference is dropped immediately when the menu closes (not held by a lingering composition slot).
  5. **ALSO** inspect `GlasmioMessageContextMenu.kt` line `66` (`val sourceLayer = rememberGraphicsLayer()`) and `GlasmioTabBar.kt` / `GlassBackdrop.kt` — verify `LocalGraphicsContext.current.releaseGraphicsLayer(...)` is handled by `rememberGraphicsLayer()` on dispose (Compose `rememberGraphicsLayer` automatically releases in `onForgotten`, whereas raw `createGraphicsLayer()` requires manual release).
  6. **CHECK `LiquidMenuMorphSurface.kt` line `686`**: `EmptyLiquidMenuField` is a 4×4 `RGBA_F16` singleton (128 bytes) — fine, do not modify.
- **Pass criteria:**
  - `touch_menus_all` native heap delta drops dramatically from `+164.1 MB` (and `DiagnosticReport` prints exact `field_bitmap_allocs` and `field_bitmap_mb`).
  - `LiquidMenuUploadScratch` allocates at most once per peak size instead of once per menu open.

---

### Brick 3 — Expose `glasmioObserveBounds` on ALL Missing Interactive Controls in `glasmio-ui`
- **Why:** So the benchmark can discover and tap every subcontrol inside **Sheets**, **Popups**, **Dialogs**, **ColorPicker**, and **Menus** with exact `boundsInWindow` and owning `rootView` (zero blind coordinate guesses!).
- **Exact edits:**
  1. **`glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosColorPicker.kt`:**
     - Import `io.github.neoruaa.glasmio.core.glasmioObserveBounds`.
     - Line `220`: add `modifier = Modifier.glasmioObserveBounds("ColorPicker:Close")` to `GlasmioSheetToolbarButton(onClick = ::dismiss, ...)`.
     - Line `224`: add `modifier = Modifier.glasmioObserveBounds("ColorPicker:Eyedropper")` to `GlasmioSheetToolbarButton(onClick = { sampling = !sampling }, ...)`.
     - Line `247`: change `modifier = Modifier.fillMaxWidth()` to `modifier = Modifier.fillMaxWidth().glasmioObserveBounds("ColorPicker:ModeSegment")`.
     - **Important:** When `GlasmioColorPicker` is inside a sheet window, `LocalGlasmioControlBoundsObserver.current` is inherited automatically into the `Popup`/`Dialog` if the host wraps it, OR inside `ControlsDemo` in `MainActivity.kt`! Make sure `GlasmioColorPicker` is called inside the `LocalGlasmioControlBoundsObserver` provider (it already is inside `WaterExercise`).
  2. **`glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosCascadingMenu.kt`:**
     - Confirm existing `glasmioObserveBounds` tags (added in `a174d64`) remain intact:
       - `MenuHeader:${action.title}` (line `676`)
       - `MenuItem:${item.title}` (line `693`)
       - `SubMenuItem:${panelDepth + 1}:${item.title}` (line `624`)
  3. **`glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioMessageContextMenu.kt`:**
     - Confirm existing `MsgAction:${action.title}` (line `233`).
  4. **`glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioMessageReactionBar.kt`:**
     - Confirm existing `MsgReaction:${reaction.id}` (line `164`) and `MsgReactionMore` (line `189`).
  5. **`glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/IosOverlays.kt` (`GlasmioAlertDialog`):**
     - Find `GlasmioAlertButtonSpec` rendering in `IosOverlays.kt` and add `Modifier.glasmioObserveBounds("AlertBtn:${spec.title}")` so Alert and Input Alert buttons (`Cancel`, `Save`, `Done`, `Add`, `Send`) can be tapped cleanly inside their owning Dialog window!
- **Pass criteria:**
  - When `LocalGlasmioControlBoundsObserver` is `null` (default in production), zero overhead and zero behavior change.
  - When enabled during benchmark, `ColorPicker:Close`, `ColorPicker:Eyedropper`, `ColorPicker:ModeSegment`, and `AlertBtn:*` all register with their **Dialog/Sheet `rootView`**.

---

### Brick 4 — Wire Missing `benchmarkTarget`s & Fix ColorPicker Sheet Leak + 5 Missed Message Targets in `sample/`
- **Files:**
  - `sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt`
  - `sample/src/main/java/io/github/neoruaa/glasmio/sample/benchmark/BenchmarkManifest.kt`
  - `sample/src/main/java/io/github/neoruaa/glasmio/sample/benchmark/BenchmarkTargetRegistry.kt`
- **Exact edits:**
  1. **Fix the ColorPicker sheet dismissal bug in `MainActivity.kt` (around line `2910`):**
     - **Replace** the broken `driver.tap(touchView, cx, h * 0.12f)` with:
       ```kotlin
       if (!hadColorPicker && "Controls:ColorPickerBtn" in deferMaster) {
           // Exercise ColorPicker subcontrols inside its own sheet window
           registry.awaitTarget("ColorPicker:ModeSegment", 1_800L)?.let { seg ->
               stage("Touch ColorPicker:ModeSegment")
               touchEvents += driver.exerciseTarget(seg)
               visitedTargets.add("ColorPicker:ModeSegment")
               delay(250)
           }
           registry.awaitTarget("ColorPicker:Eyedropper", 1_200L)?.let { eye ->
               stage("Touch ColorPicker:Eyedropper")
               touchEvents += driver.exerciseTarget(eye)
               visitedTargets.add("ColorPicker:Eyedropper")
               delay(220)
           }
           // Dismiss via the real Close button inside the ColorPicker sheet window
           val closed = tapObserved("ColorPicker:Close", timeoutMs = 1_800L, waitAfterMs = 450L)
           if (!closed) {
               log.appendLine("warn colorpicker_close_not_found")
           }
       }
       ```
     - **Why:** In v0.2.119, ColorPicker stayed open on top of `Controls`, causing ALL `/sheet` jank on `scroll#3..7`, `ContinueBtn`, `SizeSmall/Medium/Large`, `DeleteBtn`, `DeleteProminentBtn`, and `MasterEnabled`!
  2. **Add missing `benchmarkTarget` modifiers in `MainActivity.kt`:**
     - `ControlsDemo`:
       - `GlasmioColorWell` (line `1648`): `.benchmarkTarget("Controls:ColorWell", BenchmarkAction.TAP, 21)` (do not re-open ColorPicker twice if already exercised, or close via `ColorPicker:Close`).
       - Preference rows (lines `1674–1683`):
         - `GlasmioSwitchPreference` → `"Controls:Pref:Switch"` (`TAP`)
         - `GlasmioEditTextPreference` → `"Controls:Pref:EditText"` (`TAP`)
         - `GlasmioListPreference` → `"Controls:Pref:List"` (`TAP`)
     - `MenusDemo`:
       - `GlasmioPopUpButton` (line `2389`): `.benchmarkTarget("Menus:PopUpButton", BenchmarkAction.TAP, 40)`
       - `Alert` row (line `2391`): `.benchmarkTarget("Menus:AlertRow", BenchmarkAction.TAP, 41)`
       - `Input Alert` row (line `2392`): `.benchmarkTarget("Menus:InputAlertRow", BenchmarkAction.TAP, 42)`
     - `MaterialsDemo`:
       - `Separate Actions` switch (line `1215`): `.benchmarkTarget("Materials:SeparateActions", BenchmarkAction.TAP, 3)`
       - `Glass Fusion` switch (line `1221`): `.benchmarkTarget("Materials:GlassFusion", BenchmarkAction.TAP, 4)`
       - `Popover` button (line `1266`): `.benchmarkTarget("Materials:PopoverBtn", BenchmarkAction.TAP, 5)`
  3. **Fix the 5 missed targets in `Messages` (`MainActivity.kt`):**
     - Increase wait after long-pressing `Messages:Bubble0` from `delay(360)` to `delay(560)`.
     - Use `timeoutMs = 2_200L` in `tapObserved(...)` for every `MsgReaction:*` and `MsgAction:*`.
     - If `tapObserved(id)` returns `false`, retry the long-press **once** (after ensuring no leftover popup is open by checking `registry.get("MsgAction:Copy")?.view` and tapping outside if needed).
     - Also exercise `MsgAction:Edit` on outgoing `Messages:Bubble1` and dismiss the Edit dialog via `tapObserved("AlertBtn:Cancel", 1_200L, 240L)`.
     - Replace `driver.tap(touchView, cx, h * 0.14f)` after `MsgReactionMore` and `MsgAction:Reply` with `tapObserved("AlertBtn:Cancel", 1_500L, 260L)`.
  4. **Update `Menus` section in `MainActivity.kt`:**
     - Add `listOf("MenuItem:Favorite")` to `cascadePaths` so the bottom `Favorite` row in the cascading menu is also exercised.
     - Exercise `Menus:PopUpButton`, `Menus:AlertRow` → `AlertBtn:Cancel`, `Menus:InputAlertRow` → `AlertBtn:Cancel`.
  5. **Update `BenchmarkManifest.kt`:**
     - Add all newly wired IDs above so `planned_targets` accurately reflects **every** interactive control in the catalog.
- **Pass criteria:**
  - Zero `/sheet` frames during `Controls scroll#3..7`, `ContinueBtn`, `SizeSmall/Medium/Large`, `DeleteBtn`, `DeleteProminentBtn`, or `MasterEnabled`.
  - `missed_targets=0` (or explicitly logged reason if any control is off-screen on a given window height).

---

### Brick 5 — Enrich `DiagnosticReport.kt` with Memory Breakdown & SoC/Hardware Metadata
- **File:** `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticReport.kt`
- **Lines:** `73–105`
- **Exact additions:**
  1. Under `RENDERING`:
     - Replace `GPU_renderer=not queried by this report` with:
       ```kotlin
       appendLine("hardware=${android.os.Build.HARDWARE}; soc_model=${if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else "unknown"}; board=${android.os.Build.BOARD}")
       ```
  2. Under `MEMORY, CPU, AND THERMAL`:
     - Query `android.os.Debug.MemoryInfo()` and append:
       ```kotlin
       val memInfo = android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
       appendLine(
           "pss_breakdown_kb dalvik=${memInfo.dalvikPss} native=${memInfo.nativePss} " +
               "graphics=${memInfo.getMemoryStat("summary.graphics") ?: "na"} " +
               "code=${memInfo.getMemoryStat("summary.code") ?: "na"} " +
               "private_other=${memInfo.getMemoryStat("summary.private-other") ?: "na"}"
       )
       ```
     - Append `LiquidMenuFieldTexture` allocation counters (if exposed via a `@RestrictTo(LIBRARY_GROUP)` getter in `glasmio-glass`):
       ```kotlin
       appendLine("field_texture_allocs=${stats.allocs} field_texture_mb=${"%.1f".format(Locale.ROOT, stats.bytes / (1024f * 1024f))} uploads_skipped=${stats.skipped}")
       ```
  3. **In `MainActivity.kt` benchmark summary:**
     - Add a `peak_native_bytes` tracker updated at every `checkpoint(...)`, and print `peak_native_mb=...` on the `finish` line.
     - Add `total_elapsed_ms=...` and `avg_cpu_percent=...` (`process_cpu_delta / elapsed_ms`).
- **Pass criteria:**
  - The very next report shows **exact PSS split** (`dalvik`, `native`, `graphics`, `code`, `private_other`) so we can tell in 1 second whether remaining memory is **HWUI/GPU `graphics` textures** vs **`native` heap (`Bitmap`/`Typeface`/Skia)**!

---

## 2. Verification Commands & Acceptance Criteria

Because this workspace VM is offline and cannot download Kotlin `2.4.21` plugins, verification runs via **GitHub Actions CI**:

1. **Before committing:**
   ```bash
   git status --short
   git diff --stat
   ```
   Verify ONLY the files named in Bricks 1–5 are touched. Do not commit `.local-research/` or temporary files.
2. **Implementation commit (MUST trigger CI, NO `[skip ci]`):**
   ```bash
   git add -A
   git commit -m "perf(glass,ui): cache menu variable fonts, reuse field upload buffer, fix ColorPicker sheet dismissal & add PSS breakdown"
   git push origin main
   ```
3. **CI pass criteria:**
   - GitHub Actions `build.yml` compiles all 6 libraries + `sample` and passes unit tests.
   - `release.yml` publishes the new APK (e.g., `0.2.120`).
4. **Device acceptance criteria (on OPPO CPH2531, Android 15):**
   - `touch_menus_all` native delta drops sharply from **`+164.1 MB`**.
   - `touch_messages_all` native delta drops sharply from **`+50.0 MB`**.
   - `peak_native_mb` stays well under **`260 MB`** (down from **`420 MB`**).
   - **Zero** `Controls scroll#3..7/sheet` or `Controls:ContinueBtn/sheet` leaked-sheet frames.
   - `missed_targets=0` (or at most 1–2 with explicit logged reason).

---

## 3. Better Optimization Workflow (Beyond Copy-Pasting Text Reports)

Copy-pasting v3 reports is **slow and blind to exact GPU/RenderThread causes**. Here is the much faster workflow to move to next:
1. **Automated Share/Export to file + GitHub Issue or Drive:** Add a one-tap `"Save Report (.txt)"` / `"Share"` button in the sample app (or save directly to `Downloads/water-report-<version>.txt`) so you don't have to copy-paste huge walls of text into chat.
2. **Add `summary.graphics` vs `native` PSS split (Brick 5 above):** Tells us immediately whether a leak is **Skia/HWUI GPU textures**, **`Bitmap`s**, or **`Typeface`s**.
3. **Add AndroidX Macrobenchmark + Baseline Profile (`:macrobenchmark` module):** Runs the exact same user journeys on a device/emulator via Perfetto traces (`gfxinfo`, `frameTimeline`, `hwui`, `memory`) and generates a **Baseline Profile** (which alone cuts cold-start and first-frame Compose layout/shader-init jank by 20–40% in release builds!).
4. **Fix leaks FIRST, then frame times:** A 420 MB native heap leak triggers **17 GCs / 1.46 seconds of stop-the-world pauses**, which completely poisons p95/p99 frame metrics across every screen. Once `touch_menus_all` and `touch_messages_all` stop leaking, real GPU/shader bottlenecks stand out cleanly.
