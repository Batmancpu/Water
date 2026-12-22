# Water • Unified One-Button Full Benchmark & Performance Plan (Brick-Laying Spec)

> **Status**: PLANNING ONLY · base commit `2c583b9` (v0.2.116) · **Do NOT execute until owner says GO.**
> **Execution target**: A lower-cost AI agent must be able to execute every numbered brick below literally, without guessing or redesigning.
> **Companion docs**: [`AGENTS.md`](../AGENTS.md), [`docs/WATER_MASTER_PLAN.md`](WATER_MASTER_PLAN.md), [`docs/PLAYER_INTEGRATION.md`](PLAYER_INTEGRATION.md), [`docs/WATER_FULL_BENCHMARK_PLAN.md`](WATER_FULL_BENCHMARK_PLAN.md).

---

## 0. Current Measured Baseline (v0.2.116 on OPPO CPH2531, Android 15, 60 Hz, Release)

| Metric | v0.2.111 | v0.2.114 | v0.2.116 | Note |
|---|---:|---:|---:|---|
| Deadline miss % | 28.43% | 14.68% | 15.37% | Needs <1% on active gestures |
| Active p50 / p95 / p99 (ms) | 16.67 / 55.78 / 95.26 | 16.67 / 25.87 / 49.53 | 16.67 / 25.38 / 43.90 | Big win on switch/cascade |
| `Touch switch hold` GPU p95 | 97.33 ms | 13.24 ms | 13.47 ms | Fixed by 0.25× blurScale |
| `Touch switch drag+reversal` | n/a | 0/208 late | 0/208 late | Clean |
| `Touch Cascade/activity` anim p95 | 58.43 ms | 8.29 ms | 11.87 ms | Fixed by quantized font cache |
| `targets_touched` | 0 | 0 | **1** | **BUG: only `Controls:Switch` registered** |
| `longest_late_streak` | n/a | 15 | **25** | `Touch Materials scroll/activity` 25/25 late |
| Worst `sum_overrun_ms` #1 | n/a | Controls 784.1 ms | **Controls scroll 622.9 ms** | `worst commands=304.05 ms` |
| Worst `sum_overrun_ms` #2 | n/a | Materials 687.1 ms | **Back 570.7 ms** | `106/394 late` |
| Worst `sum_overrun_ms` #3 | n/a | Alert 395.9 ms | **Materials scroll 444.7 ms** | `25/25 late`, `commands p95=46.93 ms` |
| Worst `sum_overrun_ms` #4 | n/a | Menu 313.4 ms | **Menu 295.9 ms** | `worst raw=264.38 ms` |

**Why the owner rejected v0.2.116**:
1. Settings → Diagnostics had **two** benchmark rows (`Run real-touch stress benchmark` and `Run scripted benchmark (Compare 110)`). There must be **EXACTLY ONE** row: **`Run full benchmark`**.
2. `targets_touched=1` — only `Controls:Switch` was registered in `BenchmarkTargetRegistry`. Every other control, button, slider, segmented control, menu, submenu, sheet, alert, popover, picker, typography size, text field, list swipe, reorder, search, indicator, message bubble, and settings toggle was **never touched**.
3. It did **not** test Dark Mode ↔ Light Mode rapid toggling, typing real text character-by-character, slow-then-rapid passes, or per-control coverage reporting.
4. `Materials scroll` (25/25 late), `Controls scroll` (304 ms command spike), `Back` (106/394 late), and `Menu` (264 ms spike) still lag.

---

## 1. Non-Negotiable Architecture Rules

1. **Single benchmark button**: In `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticReportRow.kt`, delete both existing benchmark rows and expose **one** row:
   - Title: `"Run full benchmark"`
   - Subtitle: `"In-app touch & state stress · Light + Dark · Slow + Rapid · every control · local report"`
2. **No Accessibility Service, no root, no ADB, no permissions**: All touch events go through `InAppTouchDriver` (`MotionEvent.obtain` with `InputDevice.SOURCE_TOUCHSCREEN` dispatched to the **owning window's `decorView`** on the main thread, recycled in `finally`).
3. **Mutually exclusive UI tree**: When `lab.running == true`, the normal `SampleNavigation` is NOT composed (already gated by `if (!lab.running)` in `MainActivity.kt:276`).
4. **In-memory settings sandbox (zero disk corruption)**:
   - Before starting, snapshot the live `DemoPreferences` (or the 8 booleans/floats: `dark`, `reduceTransparency`, `glassDiffusion`, `rtl`, `hdrEffects`, `fpsCounter`, `separateNavigationItem`, `alwaysExpandNavigationBar`).
   - During the run, mutate **only an in-memory benchmark override state** passed into `MainActivity`'s theme/provider tree so user preferences on disk are **never** overwritten even if the process dies.
   - Restore everything inside `finally` and on `ON_PAUSE` / `Back` / Stop pill tap.
5. **Two-speed discipline for every interactive group**:
   - **SLOW (Normal)** pass: let screen load completely (2 stable frames + settle delay), perform ordinary human-paced tap/hold/drag (`hold=650ms`, `drag=700ms`, `gap=300ms`) so cold/warm loading stalls and steady FPS drops are clearly isolated.
   - **RAPID (Stress)** pass: fast taps (`55ms`), rapid reversals (`160ms` legs × 3), quick open/close interruptions (`220ms` gaps), rapid Light↔Dark flips, rapid scroll flings (`200ms`).
6. **Exact coverage denominator in the report**:
   - Print `planned_targets=<P> touched_targets=<T> missed_targets=<P-T>` plus a list of any `missed=<id1>,<id2>,...` so a silent skip is **impossible**.
7. **Every push to `main` publishes an APK to GitHub Releases**:
   - Do NOT commit broken code to `main`. Verify changes carefully, push to `main` so `.github/workflows/demo.yml` builds, verifies privacy, signs, and publishes `Water-demo.apk` to Releases.
8. **Zero network, zero telemetry**: `scripts/verify_privacy.py` must continue to pass for both `debug` and `demo`.
9. **Keep libraries clean**: All benchmark orchestration, registries, and touch drivers live strictly inside `sample/src/main/java/io/github/neoruaa/glasmio/sample/benchmark/`. Do not add test hooks or dependencies to the six `glasmio-*` libraries unless a private internal cannot be reached otherwise (and if so, keep it minimal and opt-in).

---

## 2. File Layout to Create / Modify

Create these focused files under `sample/src/main/java/io/github/neoruaa/glasmio/sample/benchmark/`:

| File | Responsibility |
|---|---|
| `BenchmarkTargetRegistry.kt` *(modify)* | Keep `Modifier.benchmarkTarget(id, action, order, windowRole)`. Add `windowBounds: Rect`, `isDialog: Boolean`, `awaitTarget(id, timeoutMs)`, `clearByPrefix(prefix)`. Store `WeakReference<View>` to avoid leaking detached dialog views. |
| `InAppTouchDriver.kt` *(modify)* | Add `doubleTap`, `longPress`, `dragVertical`, `scrollIntoView(listView, targetId, maxScrolls)`, `typeTextCharacterByCharacter(state, text, charDelayMs)`, `sweepSliderEndpointsAndTicks(target)`. Always check `event.recycle()` in `finally`. Always skip coordinates inside the Stop pill rect. |
| `BenchmarkRunner.kt` *(new)* | Owns the complete sequential state machine: `Idle → Prepare → ThemePass(Light) → ThemePass(Dark) → ThemeFlipStress → SettingsToggles → Finalize → Report`. Tracks `plannedIds`, `touchedIds`, `failedIds`, per-group `slow` vs `rapid` stage names, CPU/GC/PSS/thermal checkpoints, and `finally` cleanup. |
| `BenchmarkTextDriver.kt` *(new)* | Drives `MutableState<TextFieldValue>` for `TextEditingDemo` (types full multi-line sentence char-by-char, deletes chars, moves selection, selects all, toggles toolbar actions `Replace → Hello/Welcome`, `Writing Tools → UPPERCASE/lowercase`, `Add Link` open+cancel, `AutoFill` stub) — explicitly tagged `driver=text_state` vs `driver=touch`. |
| `BenchmarkManifest.kt` *(new)* | Static checked-in list of every expected `targetId` grouped by route so the report computes exact `touched / planned` and prints every missed ID. |

Modify these existing files:

| File | Exact Change |
|---|---|
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticReportRow.kt` | Replace the 2 benchmark rows (lines 26–47) with **1** row: `"Run full benchmark"`. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt` | Add in-memory `BenchmarkPrefsOverride` on `WaterLab`; register every control in every demo with `Modifier.benchmarkTarget(...)`; delegate `LaunchedEffect(lab)` in `WaterExercise` to `BenchmarkRunner.run(...)`; keep Stop pill outside all gesture paths. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/TypographyDemo.kt` | Attach `benchmarkTarget("Typography:SizeButton", TAP)` to the `GlasmioPopUpButton` (line 46) and expose a benchmark hook to cycle all 12 `IosDynamicTypeSize.entries`. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/TextEditingDemo.kt` | Attach `benchmarkTarget("TextEdit:Editor", TAP)` to `GlasmioEditableText` (line 48) and pass `value` into `BenchmarkTextDriver`. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/MessageBubblesDemo.kt` | Attach `benchmarkTarget` to incoming/outgoing/multiline bubbles (long-press), reaction bar items, and `Reset Messages` button. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/LiquidGlassDemo.kt` | Attach `benchmarkTarget` to Clear/Default/Tinted detents and the diffusion slider (`DRAG_HORIZONTAL` + `DRAG_REVERSAL`). |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/FrameDiagnostics.kt` | Increase `CAPACITY` check / ensure all stages survive (if total frames exceed 24,000, add summary-folding or raise ring to 36,000 primitive slots — ~2.5 MB extra). Add `actionStartMs` → `firstChangedDrawMs` tracking helper if missing. |
| `sample/src/main/java/io/github/neoruaa/glasmio/sample/DiagnosticReport.kt` | Add `BENCHMARK COVERAGE` section printing `planned`, `touched`, `missed`, `driver_breakdown` (`touch` vs `state`), and `theme_passes`. |

---

## 3. Exact Brick-by-Brick Target Inventory (Every Single Control)

Every single target below MUST be registered with `Modifier.benchmarkTarget(id, action, order)` in the exact file listed, AND listed in `BenchmarkManifest.kt`.

### Group A — Theme & Global Chrome (`MainActivity.kt` lines 240–299, 2190–2255)
1. `Global:Theme:DarkLight` — Toggle Light → Dark → Light **slowly** (3 cycles, wait 600ms settle each) then **rapidly** (12 flips, 90ms apart). Measure `ThemeFlip:Slow` and `ThemeFlip:Rapid`.
2. `Tab:Home`, `Tab:MaterialTab`, `Tab:SettingsTab`, `Tab:About`, `Tab:SearchTab` — Tap each individually (slow), then drag across bottom bar left→right→left (rapid reversal).
3. `Settings:ReduceTransparency` — Toggle ON → wait 400ms → OFF (measure fallback vs refraction transition).
4. `Settings:HdrEffects` — Toggle ON → wait 400ms → OFF.
5. `Settings:Rtl` — Toggle ON → wait 500ms → scroll Home → OFF.
6. `Settings:SeparateNavItem` — Toggle ON → wait 400ms → OFF.
7. `Settings:AlwaysExpandNavBar` — Toggle ON → wait 400ms → OFF.
8. `Settings:FpsCounter` — Toggle ON → wait 300ms → restore original.
9. `Nav:BackHeader` — Real touch on header back button.
10. `Nav:SwipeBackCancel` — Real edge drag `x=4dp → 30% width` then release (must NOT pop).
11. `Nav:SwipeBackFinish` — Real edge drag `x=4dp → 82% width` then release (must pop).

### Group B — Materials & Adaptive Glass (`MainActivity.kt:1151–1360`, `LiquidGlassDemo.kt:159–500`)
12. `Materials:RegularSmall`, `Materials:RegularMedium`, `Materials:RegularLarge`, `Materials:Clear` — Tap & hold each, scroll slowly across light/dark/grid backgrounds, then fling rapidly both directions.
13. `Materials:GlassBtn`, `Materials:GlassProminentBtn` — Tap & hold each.
14. `Materials:SeparateActionsToggle`, `Materials:GlassFusionToggle` — Exercise **all 4 boolean pairs**: `(F,F)`, `(T,F)`, `(F,T)`, `(T,T)` slowly, then toggle rapidly 6×.
15. `Materials:ActionAdd`, `Materials:ActionReset`, `Materials:ActionLike`, `Materials:ActionEllipsis`, `Materials:PopoverBtn` — Tap each; dismiss popover.
16. `Materials:AdaptiveGlassDemo` — Open route; drag `adaptive-glass-block` across 4 corners, center, diagonals, and rapid reversal across luminance edge.
17. `LiquidGlass:ClearDetent`, `LiquidGlass:DefaultDetent`, `LiquidGlass:TintedDetent`, `LiquidGlass:DiffusionSlider` — Tap each detent; sweep slider `0→0.25→0.5→0.75→1→0` slowly, then rapid reversal.

### Group C — Controls (`MainActivity.kt:1373–1678`)
18. `Controls:MasterEnabled` — Toggle OFF (verify disabled switch ignores touch) → back ON.
19. `Controls:Switch` — Hold (650ms) × 4 each direction, tap × 4, horizontal drag+reversal × 4, diagonal cancel × 2.
20. `Controls:StepperPlus`, `Controls:StepperMinus` — Tap + to max (10), − to min (0).
21. `Controls:TextField` — Tap to focus, type `"Hello Water 123"` char-by-char via `BenchmarkTextDriver`, delete 5 chars, clear.
22. `Controls:Slider:Continuous`, `Controls:Slider:ContinuousIcons`, `Controls:Slider:Stepped`, `Controls:Slider:SteppedIcons`, `Controls:Slider:Ticks`, `Controls:Slider:Balance`, `Controls:Slider:Volume`, `Controls:Slider:Adaptive` — For **each of the 8 sliders**: slow drag `0→1→0`, then rapid 3-leg reversal drag!
23. `Controls:Segment:DayWeekMonth` — Tap each segment, then drag across all 3 and reverse.
24. `Controls:Segment:MutedLowMediumHigh` — Tap each segment, then drag across all 4 and reverse.
25. `Controls:Segment:NoiseControl` — Tap `Off`, `Transparency`, `Adaptive`, `Noise Cancellation`; inside `Adaptive`, drag slider left/center/right.
26. `Controls:ColorPickerBtn` — Open picker → see Group D.
27. `Controls:ContinueBtn` (loading state), `Controls:DisabledBtn` (negative tap test), `Controls:SizeSmall`, `Controls:SizeMedium`, `Controls:SizeLarge`, `Controls:DeleteBtn`, `Controls:DeleteProminentBtn`.
28. `Controls:PrefSwitch`, `Controls:PrefName`, `Controls:PrefChoice` — Tap each; confirm/cancel dialogs.

### Group D — Color Picker (`IosColorPicker.kt:140–801`)
29. `ColorPicker:TabGrid`, `ColorPicker:TabSpectrum`, `ColorPicker:TabSliders` — Switch both directions slowly and rapidly.
30. `ColorPicker:Grid` — Touch corners `(0,0)`, `(0,11)`, `(9,0)`, `(9,11)`, center `(4,5)`, and drag across rows & columns (nested sweep).
31. `ColorPicker:Spectrum` — Slow diagonal drag, perimeter loop, then rapid zigzag reversal.
32. `ColorPicker:SliderRed`, `ColorPicker:SliderGreen`, `ColorPicker:SliderBlue`, `ColorPicker:SliderOpacity` — Drag each slow + rapid reversal.
33. `ColorPicker:QuickSwatch0..8` — Tap each swatch; tap add favorite; tap close (`ColorPicker:Close`).
34. `ColorPicker:Eyedropper` — Toggle eyedropper ON, drag across center/edge, toggle OFF.

### Group E — Navigation (`MainActivity.kt:1857–1917`)
35. `Navigation:CompactTabSwitch` — Toggle ON → wait → OFF.
36. `Navigation:BadgeBtn` — Tap 5×.
37. `Navigation:Style:Default`, `CompactLargeTitle`, `LargeTitle`, `TwoLine`, `TwoLineLeading` — Select each style one by one.

### Group F — Lists (`MainActivity.kt:1919–2166`)
38. `Lists:ToggleGrid`, `Lists:ToggleList`, `Lists:ToolbarRefresh` — Tap each.
39. `Lists:ScrollSlow` — Smooth slow drag top→bottom→top.
40. `Lists:ScrollRapid` — Rapid fling down × 3, rapid fling up × 3.
41. `Lists:PullToRefresh` — Pull down past refresh threshold and release; wait for completion.
42. `Lists:SwipeRow:TravelPlans` — Partial swipe reveal right→left, close, full swipe reversal.
43. `Lists:ReorderFirst`, `Lists:ReorderSecond`, `Lists:ReorderThird` — Long-press drag reorder and release.

### Group G — Search (`MainActivity.kt` search screen)
44. `Search:Field` — Focus, type `"Mat"`, `"Controls"`, `"zzzz"` (empty state), clear, cancel.
45. `Search:FilterAll`, `Search:FilterTitles` — Tap each.
46. `Search:SectionIndex` — Vertical drag across section index letters.

### Group H — Menus, Cascading Submenus, Popovers, Alerts (`MainActivity.kt:2332–2477`)
47. `Menus:ToolbarMenuBtn` — Open slowly (hold 700ms), dismiss; then rapid open/close × 4.
48. `Menus:PopUpBtn` — Open, select `Default` / `Recent` / `Name`.
49. `Menus:CascadeBtn` — Open root menu → tap `Sort By` → tap `Date Added` (2nd level) → navigate back 1 level → dismiss. Repeat **slow** (measure each open/close spring) and **rapid** (3× quick open/back/dismiss).
50. `Menus:TooltipBtn`, `Menus:PopoverBtn`, `Menus:NoteAlertBtn`, `Menus:SaveAlertBtn` (Cancel + Save), `Menus:NameInputAlertBtn` (type name + Cancel + Done).

### Group I — Sheets (`MainActivity.kt:2479–2613`)
51. `Sheets:DetentSheet` — Open (medium) → drag to large → scroll body → drag back to medium → dismiss. Repeat slow + rapid.
52. `Sheets:FullSheet` — Open → scroll → close.
53. `Sheets:NonDraggableSheet` — Open → attempt forbidden vertical drag on chrome → toggle `Notifications` switch → close. Repeat 4×.
54. `Sheets:ActionSheet` — Open → tap `Cancel` / outside / back. Repeat 4× slow + 4× rapid.

### Group J — Typography (`TypographyDemo.kt:29–68`)
55. `Typography:SizeButton` — Cycle through **all 12** `IosDynamicTypeSize.entries` (`XSmall` through `AX5`). At `Small`, `Large`, `XXXLarge`, and `AX5`, scroll top→bottom through all text styles (`LargeTitle` → `Caption2`) and all variants.

### Group K — Text Editing (`TextEditingDemo.kt:41–134`)
56. `TextEdit:Editor` — Focus → type `"The quick brown fox jumps over liquid glass 0123456789\nLine two with emojis & symbols!"` char-by-char (slow 45ms/char then burst 16ms/char) → select word → delete → move cursor.
57. `TextEdit:Menu:Replace` (`Hello`/`Welcome`), `WritingTools` (`UPPERCASE`/`lowercase`), `AddLink` (open + cancel), `AutoFill` (`Name`/`Email`). **NO real clipboard or external URL launches.**

### Group L — Message Bubbles (`MessageBubblesDemo.kt:79–210`)
58. `Messages:BubbleIncoming`, `Messages:BubbleOutgoing`, `Messages:BubbleMultiline`, `Messages:BubblePlaylist` — Long-press each → drag across reaction bar → dismiss.
59. `Messages:ResetBtn` — Tap to restore state.

### Group M — Indicators (`MainActivity.kt:1695–1786`)
60. `Indicators:Pager` — Horizontal swipe across `Photos` → `Music` → `Books` → `Maps` → reverse.
61. `Indicators:SyncBtn`, `Indicators:SyncAgainBtn`, `Indicators:RefreshBtn`.

### Group N — Pickers (`MainActivity.kt:1788–1855`)
62. `Pickers:WheelHours`, `Pickers:WheelMinutes` — Slow vertical drag + rapid fling + reverse mid-fling.
63. `Pickers:DateCompact`, `Pickers:CalendarInline` (tap 3 dates), `Pickers:CountdownWheel`.

### Group O — Cross-Screen Rapid Interruption Stress
64. 3 seeded rounds cycling `Controls → Back → Menus → Cascade → Back → Sheets → Back → Materials → Scroll → Back → Lists → Fling → Back` with `250ms` waits and **Light/Dark flip** between rounds.

---

## 4. Runner Execution Sequence (Single Tap Flow)

```text
1. Snapshot original DemoPreferences into in-memory BenchmarkPrefsBackup (never write to disk).
2. Reset FrameDiagnostics (CAPACITY = 36_000, stage = "Idle"), wait 1500ms.
3. Checkpoint("start") -> CPU, GC count/time, PSS, native heap, thermal, battery.
4. THEME PASS 1 (Light):
   - Run Groups A..N in order: each group executes SLOW pass first, then RAPID pass.
   - Checkpoint("light_done").
5. THEME FLIP STRESS:
   - Light <-> Dark: 3 slow flips (600ms), then 12 rapid flips (90ms).
   - Checkpoint("theme_flip_done").
6. THEME PASS 2 (Dark):
   - Run Groups A..N in order (SLOW + RAPID).
   - Checkpoint("dark_done").
7. SETTINGS TOGGLE STRESS:
   - Reduce Transparency ON/OFF, HDR ON/OFF, RTL ON/OFF, Separate Nav ON/OFF, Always Expand ON/OFF.
   - Checkpoint("settings_done").
8. GROUP O (Cross-screen rapid interruption stress, 3 rounds).
   - Checkpoint("finish").
9. finally:
   - Cancel any in-flight MotionEvent (ACTION_CANCEL).
   - Disable BenchmarkTargetRegistry and clear all WeakReferences.
   - Restore original DemoPreferences snapshot, route = Settings, keepScreenOn = original.
   - Build UTF-8 Diagnostic Report v3 with BENCHMARK COVERAGE (planned/touched/missed) + phase tables sorted by sum_overrun_ms.
   - Show WaterReportDialog (never auto-upload).
```

---

## 5. Blind-Spot Safeguards (Must Implement)

1. **Stop pill exclusion**: `InAppTouchDriver.exerciseTarget` must skip/clamp any coordinate overlapping the Stop pill rect so the benchmark cannot accidentally stop itself.
2. **Scroll-into-view before giving up**: Before marking an off-screen target as missed, call `scrollVertical(...)` up to 8 times inside the current page's scroll container, re-querying `BenchmarkTargetRegistry` after each frame settle.
3. **Dialog window targeting**: Targets inside `Dialog` / `Popup` (sheets, color picker, cascading menu, alerts) MUST pass their **own** `LocalView.current.rootView` into `BenchmarkTarget.view` — dispatching to the Activity's decorView will miss the dialog completely!
4. **Detached view safety**: Store `WeakReference<View>` in `BenchmarkTarget`; skip if `view == null || !view.isAttachedToWindow`.
5. **No infinite waits**: Every `awaitTarget` has a hard `4000ms` timeout. On timeout, record `failedIds.add(id)` and continue to the next target.
6. **Prevent `Lost callbacks`**: Keep `FrameDiagnostics` ring operations strictly lock-minimized and primitive-only (already done in v3).
7. **Frame ring capacity**: With Light + Dark + Slow + Rapid (~3–5 min at 60 Hz ≈ 12k–18k active frames), set `CAPACITY = 36_000` so `overwritten=0` holds for the entire run.
8. **Report Dialog intent size**: Keep report text concise (top 30 worst offenders + full missed IDs list + compact summary) so `Intent.ACTION_SEND` never throws `TransactionTooLargeException`.

---

## 6. Performance Hotspots to Fix Right After (from v0.2.116 Report)

Once the unified benchmark confirms per-control numbers, target these measured v0.2.116 offenders in strict order:

1. **`Materials scroll/activity` (`25/25 late`, `longest_late_streak=25`, `commands p95=46.93 ms`, `gpu p95=15.57 ms`)**:
   - Inspect `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlassButtons.kt` and `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/` for redundant per-frame `RenderNode` / backdrop walks inside `MaterialsDemo` (`MainActivity.kt:1151–1264`).
   - Check why `commands p95` hits 47 ms even during plain scroll.
2. **`Controls scroll/activity` (`sum_overrun_ms=622.9`, `worst commands=304.05 ms`)**:
   - Inspect `ControlsDemo` (`MainActivity.kt:1373–1678`): multiple `GlasmioSlider`s, `GlasmioSegmentedControl`s, `GlasmioButton`s all referencing the full page backdrop during scroll.
   - Verify resting sliders/switches are NOT triggering `layerBackdrop` or shader rebuilds on scroll.
3. **`Back/activity` (`106/394 late`, `sum_overrun_ms=570.7`)**:
   - Profile pop transition in `glasmio-scaffold/src/main/java/io/github/neoruaa/glasmio/scaffold/navigation/` for header/tab bar shader recreation on every pop.
4. **`Menu/activity` (`worst raw=264.38 ms`)**:
   - Trace first-open shader compilation vs `TextMeasurer` layout spikes in `IosMenus.kt` / `IosCascadingMenu.kt`.

---

## 7. Verification & Release Gate (When Owner Says GO)

1. Verify `DiagnosticReportRow.kt` has **exactly 1** benchmark row (`"Run full benchmark"`).
2. Check every import in modified Kotlin files (zero invalid package-qualified `run` blocks).
3. Push to `main` (per owner rule: every APK change publishes to GitHub Releases).
4. Wait for BOTH GitHub Actions workflows to report `success`:
   - `Build` (unit tests, lint, debug/androidTest build, privacy audit, emulator tests)
   - `Demo` (optimized APK build, zipalign, apksigner verify, privacy audit, release upload)
5. Link the release run and summarize exact `planned / touched / missed` target count expectations for the owner's CPH2531 run.
