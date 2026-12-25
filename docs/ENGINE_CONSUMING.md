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
- Future Player alignment (see `PLAYER_INTEGRATION.md` W05–W06) requires audited API-29 variants with API 31+ effects guarded behind runtime checks (no `overrideLibrary`).
- Future `:baselineprofile` module should target `com.mangoloads.water` and warm `MainActivity`, `Controls` switch/slider lift, `Fixed` sheet open, `GlasmioCascadingMenu` open, `Materials` scroll, and `ColorPicker` open/close.
