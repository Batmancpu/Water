# Consuming the Water / Glasmio Libraries

This repository ships six reusable library modules separate from the `:sample` demo app (`com.mangoloads.water`):

- `:glasmio-core` — colors, typography, spacing, radii, icon/stroke/elevation/motion tokens, `GlasmioFontConfig`
- `:glasmio-icons` — 4-tier offline symbol rendering and catalog
- `:glasmio-glass` — optical blur, refraction, lens, shadow, and morph rendering
- `:glasmio-ui` — controls, menus, sheets, alerts, color picker, message bubbles
- `:glasmio-preference` — settings rows and grouped preference lists
- `:glasmio-scaffold` — adaptive navigation (`Horizontal` bottom bar style and “short landscape window” policy)

## 1. Host Fonts (`GlasmioFontConfig`)

Published library AARs contain **zero** `.ttf`/`.otf` font files. Host apps supply their own licensed fonts via `GlasmioFontConfig` / `LocalGlasmioSymbolTypeface`.

## 2. 4-Tier Icon Resolution (`SfSymbol.kt`)

1. Host `LocalGlasmioSymbolTypeface` (if `hasGlyph`)
2. Custom `LocalGlasmioIconResolver`
3. Bundled offline `SFCompose` vector assets (`assets/glasmio/sfcompose/`)
4. `MaterialGlasmioIconResolver` fallback (`material-icons-extended`)

### Subsetting Icons for Smaller APKs

Set Gradle properties `glasmio.sfcompose.sourceRoots` and `glasmio.sfcompose.keep` in consumer builds to keep only referenced symbols instead of all 8,087 canonical symbols. Note that `:glasmio-icons` pins `io.github.nevodev:sfcompose:0.1.2`.

## 3. SDK Compatibility & Baseline Profile Roadmap

- Current floor: `minSdk = 31`, `compileSdk = 37.1`, AGP `9.4.1`, Kotlin Compose `2.4.21`.
- Future Player alignment (see `PLAYER_INTEGRATION.md` W05–W06) requires audited API-29 variants with API 31+ effects guarded behind runtime checks (no `overrideLibrary`) — or an explicit decision by the Player owner to raise Player `minSdk` to `31`.
- Future `:baselineprofile` module should target `com.mangoloads.water` and warm `MainActivity`, `Controls` switch/slider lift, `Fixed` sheet open, `GlasmioCascadingMenu` open, `Materials` scroll, and `ColorPicker` open/close.

## 4. Consumer Migration Reference (`Batmancpu/Player`)

Keep the six `glasmio-*` library modules free of Player-specific imports and completely independent from `:sample` (`com.mangoloads.water`). When replacing a legacy consumer's copied/vendored glass layers with these real modules:

### Legacy dependencies & directories to remove in Player
- `io.github.kyant0:backdrop-android:2.0.2` (`app/build.gradle.kts`)
- `vendor/mango-glass` (`:mango-glass`, `:mango-glass-compose` in `settings.gradle.kts` and `app/build.gradle.kts`, and all `io.github.batmancpu.mangoglass.*` imports)
- `app/src/main/java/com/mangoloads/player/ui/glass/donor/backdrop/**`
- `app/src/main/java/com/mangoloads/player/ui/glass/backdrop/**`
- `app/src/main/java/com/mangoloads/player/ui/glass/floatingtabbar/{DockMorphGeometry,DockMorphLayout,FloatingTabBar,GlassSelectionPill}.kt`
- `app/src/main/java/com/mangoloads/player/ui/glass/DockMetrics.kt` (legacy dock sizing differs from Water's `Horizontal` bottom bar tokens)
- `app/src/main/java/com/mangoloads/player/ui/glass/AnchoredLiquidMenu.kt`
- `app/src/main/java/com/mangoloads/player/ui/glass/{ConsumerGlassScene,DonorDockSurface,GlassJelly,GlassMaterials,GlassTokens,PlayerGlassDock,PlayerGlassSliderThumb,PlayerLiquidGlass}.kt`
- `app/src/main/java/com/mangoloads/player/ui/cinema/{MangoCinemaDock,MangoScrollEdge,MangoSearchField,MangoSettingsSwitch,AppToggleSwitch,SettingsSheetMotion}.kt`
- `app/src/main/java/com/mangoloads/player/ui/player/PlayerMenuMorph.kt`
- `app/src/main/java/com/mangoloads/player/ui/water/**` (static `SolidSkeletonSurfaceRenderer` / `PlayerVectorIconResolver` copy)

### Feature-to-module mapping

| Player surface | Real Water replacement | Module |
| --- | --- | --- |
| `PlayerTheme.kt` (`PlayerPalette`, `PlayerSpacing`, `PlayerCorners`, hardcoded `SansSerif`) | `GlasmioTheme`, `GlasmioFontConfig`, `GlasmioComponentTokens`, `GlasmioButtonDefaults` | `:glasmio-core` |
| `PlayerGlyphs.kt` / `WaterIcons.kt` static XMLs | `SfIcon` / `SfSymbol` 4-tier offline resolution (host font → custom resolver → SFCompose → Material fallback) | `:glasmio-icons` |
| Root scaffold, 4-tab dock (`CinemaDock` / `MangoCinemaDock` / `PlayerGlassDock`), predictive swipe back | `GlasmioBackdropHost` + `GlasmioAdaptiveNavigationScaffold` (`Horizontal` bottom bar style + short landscape window policy) + `GlasmioNavigationBar` + `GlasmioDecoratedNavDisplay` (includes `iosPredictivePopTransitionSpec` + retained-tab fix) | `:glasmio-scaffold` |
| `MangoSearchField` / `CinemaSearchField` | `GlasmioFloatingSearch` / `GlasmioSearchBar` (morphing pill search + IME clearance) | `:glasmio-ui` |
| `ConsumerAnchoredMenu`, `ProfileMenuHost`, `PlayerMenuMorphSurface`, `CinemaEditionPicker` | `GlasmioMenu` (`GlasmioMenuAnchorState` + `glasmioMenuAnchor` + `LiquidMenuMorphSurface` + `PassivePopupProperties`) and `GlasmioCascadingMenu` | `:glasmio-ui` / `:glasmio-glass` |
| `CinemaSynopsisSheet`, `RatingsDetailSheet`, `PlayerTrackSelectionSheet`, `PlayerCaptionSettingsSheet`, `CinemaConfirmEpisodeVersions` | `GlasmioBottomSheet` (`fitContent`, `mediumHeight`, `topBarBlurProgress`, `GlasmioSheetTopToolbar`) and `GlasmioActionSheet` | `:glasmio-ui` |
| `CinemaSettingsControls`, `AppearanceSettings`, `SubDlSettings`, `ImdbRatingsSettings`, `GeneratedCacheSettings`, `PortableBackupSettings`, `MangoSettingsSwitch` | `GlasmioSwitchPreference`, `GlasmioListRow`, `GlasmioGroupedList`, `GlasmioSectionHeader`, `GlasmioSlider`, `GlasmioSegmentedControl` | `:glasmio-preference` / `:glasmio-ui` |
| `PlaybackSideSlider`, `MediaVolumeDrag`, `LocalPlayerScreen` controls | `GlasmioSlider` / `GlasmioVolumeSlider` (keep `VideoSurface` / protected content separate from sampled backdrop per `PLAYER_INTEGRATION.md`) | `:glasmio-ui` |
| `ArtworkOverscroll`, `MangoScrollEdge`, `CinemaScrollEdge` | `GlasmioOverscrollHost` + `rememberGlasmioHeaderScrollEdge` + `rememberGlasmioFlingBehavior` | `:glasmio-scaffold` / `:glasmio-ui` |

Keep `vendor/nextlib`, `data/`, Room schemas, Media3 playback backend, and host privacy/diagnostic rules isolated when performing the migration.

