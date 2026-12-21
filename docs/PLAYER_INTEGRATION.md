# Water and Player integration contract v1 | 2026-12-21

Applies to [Water](https://github.com/Batmancpu/Water/blob/main/docs/WATER_MASTER_PLAN.md) and [Player](https://github.com/Batmancpu/Player/tree/main/docs/player-quality). Keep [Water copy](https://github.com/Batmancpu/Water/blob/main/docs/PLAYER_INTEGRATION.md) and [Player copy](https://github.com/Batmancpu/Player/blob/main/docs/player-quality/WATER.md) identical. Update both on contract changes. Current stage is independent development. This contract authorizes no implementation, dependency installation, publication or merger.

## Ownership now

| Boundary | Player quality work | Water optimization work |
|---|---|---|
| Data | SAF, scan, identity, watch state, ratings, metadata, art, consent, diagnostics | No library data, providers or media logic |
| Content | Actual picture, title mark, crop, synopsis, episode facts, poster continuity, static image extension, subtitle rendering | Generic slots, theme, typography, symbols, spacing and accessibility defaults |
| Playback | Media3, audio focus, tracks, seek math, preview eligibility, surface lifetime and protected content | Generic button, slider, progress, feedback, menu and overlay behavior |
| Navigation | Route, selected ID, history, logical scroll anchor, Back outcomes | Navigation chrome, collapse, drag, fling, overscroll, scroll feel, transitions and motion |
| Material | Existing renderer and fallback frozen | Blur, refraction, lens, shadow, tint, optical effects, animation, haptics and low-cost fallback |
| Distribution | Player app ID, signer, data, existing limited provider access | Offline reusable libraries, independent demo APK, sample-only diagnostics and stress runner |

Do not add Mango work, build a second temporary glass layer, copy Water controls into Player, import Player into Water or include Water's sample application in Player. Keep existing Mango modules and pins intact until a separately approved migration proves rollback. No tuning control appearance, springs, gestures or scrolling in Player now. Test those surfaces for functional regressions. Preserve Water's current upstream relationship, license and notices. Water agents continue their assigned optimization independently.

## Preparation inside Player during Q0–Q5

1. For each touched feature place decisions in testable Kotlin policies. Supply immutable display values and named actions to current call sites. No Glasmio, Mango, shader, Context, player instance or storage handle in the new shared content models. Keep actual renderers at the outer Compose boundary. No speculative UI framework or generic wrapper per widget.
2. Record an inventory with source file, action, current rendering call, semantic ID, state owner, focus/Back owner and intended Water family. Start with Cinema.kt, CinemaPresentation.kt, CinemaDock.kt, MangoCinemaDock.kt, CinemaSettingsControls.kt, CinemaEditionPicker.kt, EpisodeCard.kt, PlayerTrackSelectionSheet.kt and remaining player overlay callers found by search. Include empty/error states and accessibility alternatives.
3. Keep title facts, artwork specification, preview state, selected route and playback values independent. Use stable opaque keys. Pass current position updates only to the timeline consumer. Drag progress stays transient. Commit seek once per completed gesture. Controller validates generation, bounds and entitlement to act. Cancel and restart must not duplicate callbacks.
4. Keep existing navigation/saveable state outside replaceable chrome. Model route + selected item + anchor separately from pixel velocity. Enforce one nested-scroll owner and one Back consumer per active layer. Test Back closes the top layer before navigating. Record existing touch targets, test tags, spoken labels, keyboard/DPAD focus and accessibility range actions.
5. Reserve three conceptual places in the inventory only: sampled art or ordinary content, independent video surface, and overlay controls. No new host in this phase. Track safe drawing bounds, caption clearance, window insets and IME. Never sample an overlay from its own recording or capture a protected surface.

## Water readiness work under its own authorization

- [ ] W01 Record pinned commit, upstream delta, module API signatures, Maven coordinates if used, dependency locks, licenses, native ABI matrix, release flags and checksums. Inspect build.gradle.kts, settings.gradle.kts, docs/components.md and docs/backdrop.md at that commit. Never export sample package, assets, report collector or test hooks.
- [ ] W02 Verify actual graph. At da623a0 scaffold and preference depend on ui, ui exposes glass, glass exposes core and icons. Keep six reusable modules separable. Compile a minimal offline consumer using only public APIs. Confirm no sample Activity, network permission, telemetry, device identifiers, analytics or app signer dependency in artifacts.
- [ ] W03 Verify externally hoisted values, enabled state, accessibility, interruption, cancellation, rapid changes, system Back, theme, reduce motion/transparency, RTL and short landscape window on every exported family. Test both Horizontal and adaptive navigation. Avoid Player-specific types or route names in libraries.
- [ ] W04 Exercise realistic synthetic content in the sample only. Use generated posters, long labels, changing progress, a separate local moving surface, large shelves and modals. Extend current scripted scenarios and ComponentBehaviorTest. Measure input-to-display and deadlines for individual actions. Preserve existing visuals. No live service, remote art or user media required.
- [ ] W05 Resolve compatibility before integration. Player at 456483b has minSdk 29, compile 37.2, AGP 9.3.1. Water has minSdk 31, compile 37.1, AGP 9.4.1. Both declare Kotlin Compose plugin 2.4.21. Recheck Compose BOM, AGP metadata, Gradle/JDK, transitive Backdrop, resources, native alignment and shrinker rules. Do not blindly align or upgrade everything.
- [ ] W06 Preferred path is audited API 29-compatible library variants with API 31+ effects isolated behind guarded implementations and an accessible solid fallback. Audit every 31+ class reference and dependency. Run lint and install/launch on 29, 30, 31 and 35. A runtime if alone cannot fix a manifest floor. No overrideLibrary, silent minSdk increase or accidental exclusion of existing users. If compatibility cannot be proven, keep the existing Player build and report the blocker.
- [ ] W07 Publish a readiness record in Water docs only after the following measurements. Include revisions, module hashes, conditions, counts, missed frames, p50/p95/p99, worst stall, memory trend, visual comparisons, known gaps and reproducible consumer commands. Link sanitized evidence. No automatic merge.

## Proposed stable 60 FPS gate

Use [Water Full benchmark](https://github.com/Batmancpu/Water/blob/main/docs/WATER_FULL_BENCHMARK_PLAN.md) at b906889 or its current successor. Preserve Compare 110 and the one-tap runner. The v110 report recorded 22.74% late across combined window samples. That figure cannot establish display FPS. Keep per-window deadline results separate from presentation evidence. Apply stricter current Water targets where applicable.

Reference phone OPPO Reno10 5G CPH2531, Android 15 ColorOS, Dimensity 7050, fixed and observed 60 Hz. Record build, display mode, brightness, thermal and battery state, diagnostics overhead and reduced-effects flags. Use production-equivalent optimized binaries and normal full effects. Optional 120 Hz measurements are separate.

1. Run cold first-use separately, then two warm-ups and three measured rounds of at least 30 seconds of continuous interaction per family. Loop tab switch and hold, fast list/grid fling and reversal, search/IME, nested sheet drag, menus, slider scrub, switches, Back interruption and simultaneous changing content. Repeat after 15 minutes of sustained use. Keep one trace per failing scenario.
2. Use FrameTimeline/Perfetto or equivalent real presentation evidence, compare application deadlines with displayed frame intervals. At 60 Hz a display period is about 16.67 ms. Count only active animation or continuous gesture windows. Exclude idle/static time explicitly. Never treat callback rate, average alone or emulator timing as proof.
3. Proposed acceptance per scenario and round: ≥59 presented FPS during continuous motion, ≥99% frames meeting their deadlines, p95 within deadline, p99 overrun ≤ one period, no consecutive misses, no unexplained continuous-motion gap >50 ms, no incorrect state, crash, input loss or effect removal. Record cold hitches separately and resolve repeatable first-use stalls. Missing data means pending. Check thermal drift and visual parity against the unoptimized reference.
4. Stable Water evidence plus explicit owner integration GO is required. A passing sample does not establish Player performance. Repeat these tests with decoding, artwork changes and captions in the integrated app before making it default.

## Future integration order only

| Slice | Public Water entry points to verify at pin | Player responsibility and exit test |
|---|---|---|
| I0 | Six modules via immutable versioned AARs plus dependency metadata, or reviewed pinned source modules if artifacts unavailable | Verify provenance, hashes, licenses, compatible minSdk and offline build. Compare APK size and dependency graph. Exclude sample, mutable versions and signing material |
| I1 | GlasmioTheme, GlasmioBackdropHost, GlasmioBackdropProvider | One internal renderer selection at composition root. sampledContent holds static source, overlayContent hosts controls. Verify no recursive RenderNode, black video, HDR capture or incorrect caption layering |
| I2 | GlasmioButton, GlasmioIconButton, GlasmioSwitch, GlasmioSlider, GlasmioGroupedList, preference module | Migrate one settings section, then all settings. Confirm persisted values, range actions and fallback |
| I3 | GlasmioMenu, GlasmioContextMenu, GlasmioBottomSheet, GlasmioAlertDialog, GlasmioActionSheet | Verify anchors, dismiss, focus return, IME, inset clearance and single execution |
| I4 | GlasmioNavigationScaffold, GlasmioNavigationBar, GlasmioSearchBar, GlasmioOverscrollHost, GlasmioPinnedPage | Preserve destination, scroll anchor, search and Back. Remove duplicate scroll handlers per migrated screen. Compare fling distance and settling against same Water scenario |
| I5 | GlasmioTopBar, GlasmioBottomToolbar, GlasmioVolumeSlider, GlasmioProgressView, segmented controls and icons | Playback overlays last. Test seek reversal, hold, TalkBack, captions, video and audio continuity. Missing generic primitives go upstream to Water |
| I6 | Entire interaction set | Compare legacy and Water with identical fixtures, upgrade and rollback. Switch default only after acceptance. Remove legacy modules separately after stabilization and notice audit |

At each slice keep the old renderer selectable in internal builds. Use the same Player state and actions for both. Revert the adapter or pin on regression without touching stored data. Never load dynamic code or download an engine at runtime. Do not start I0 from a quality-only GO.
