# Water / Glasmio Owner Plan

Status: active
Repository: https://github.com/Batmancpu/Water
Upstream: https://github.com/NEORUAA/Glasmio
Target device: OPPO Reno10 5G (CPH2531, Dimensity 7050, ColorOS 15 / Android 15)
Current fork baseline: main, upstream snapshot version 0.1.7, versionCode 8
Scope: make this fork a privacy-first, offline-capable, reusable Liquid Glass engine and an instrumented demo for measuring and improving performance on the owner's phone.

## Product contract

- Keep the upstream fork relationship and preserve upstream attribution, Apache-2.0 notices, and third-party licenses. Upstream changes remain reviewable and can be merged deliberately.
- Treat the six Glasmio modules as the reusable product. The sample is a showcase, diagnostics harness, and release APK target.
- No runtime internet access or telemetry. The final merged manifest must omit INTERNET and all code/dependencies must be audited for network clients, analytics, crash upload, remote configuration, and background egress. Build-time dependency downloads and GitHub Actions remain build infrastructure, not app runtime behavior.
- Diagnostics are opt-in, collected locally, bounded, redacted, and exported only after an explicit user action. Never upload reports automatically. Exclude account identifiers, serial/IMEI, installed-app lists, user content, audio, clipboard, URLs, signing material, and persistent hardware IDs.
- Prefer APK size reductions that preserve the library/API, visual fidelity, offline operation, and diagnostics. Measure before/after APK size and explain each material tradeoff.
- Do not claim Apple implementation identity or guaranteed one-to-one parity. Verify observable behavior against supplied reference captures and state precisely what was tested.

## Batch plan and completion gates

### W0 — Establish source and release baseline
- Read repository instructions, handoff documents, release docs, full module graph, manifests, workflows, recent commits/tags, and upstream relationship.
- Record current fork head, app ID, version, SDK/NDK/JDK requirements, native renderer paths, tests, demo assets, and release/signing route.
- Audit the source and merged manifest for permissions, network-capable code, analytics, crash reporting, and dependency sources.
- Establish reproducible baseline test/build outputs and APK size from GitHub Actions. Record checksums and manifest data.
- Gate: baseline is recorded, no unreviewed signing identity or network path is assumed, and all planned changes have an affected-file map.

### W1 — Privacy and offline boundary
- Remove app runtime Internet permission if present and prove it is absent from the merged release/demo manifest.
- Remove or disable telemetry, analytics, remote configuration, and automatic crash/network reporting if present. Keep only build-time dependency resolution.
- Add static checks for forbidden permission/API/dependency regressions and tests for report redaction and explicit export.
- Gate: source scan, dependency graph review, merged-manifest inspection, and packaged APK network permission inspection pass.

### W2 — Diagnostics design and baseline report
- Add a versioned, explicit diagnostic report action to the sample. It reports app/build/version, API and OS build family, ABI, display dimensions/density/refresh capability, renderer/API feature capability, memory class and process PSS, heap state, battery/thermal state when Android exposes it, app permissions, library feature flags, bounded FPS/frame-time/jank summaries, and test scenario/build identifiers.
- Report unavailable/inaccessible values as unavailable; never infer them. Do not gather stable unique device identifiers or content.
- Keep event history bounded and aggregate counters. Add copy/save/share only after a user action, with a preview and redaction test.
- Include a short manual capture protocol so one baseline report covers idle, navigation/scroll, repeated glass interactions, and sustained motion.
- Gate: synthetic-secret redaction tests pass; export contains only allowlisted fields; no network upload exists; overhead is measured.

### W3 — Target-device performance and visual audit
- Use the report plus controlled scenarios on CPH2531 to distinguish compositor/GPU pressure, overdraw/backdrop sampling, shader cost, allocations/GC, thermal throttling, and OS scheduling.
- Compare cold/warm startup, steady idle, navigation, list scroll, sheets, menus, controls, and sustained material animation. Record frame pacing and jank percentiles, PSS, CPU/battery proxies, and thermal state where accessible.
- Compare static and animated reference frames/sequence timing against supplied Apple TV/phone captures. Mark any reference or physical-device data that has not been supplied as unverified.
- Gate: each optimization has before/after evidence on the same device, build type, display settings, and scenario; correctness and visual behavior remain intact.

### W4 — Focused engine and rendering optimization
- Fix measured bottlenecks only: backdrop capture lifetime/size, invalidations, shader work, blur passes, offscreen layers, allocations, state stability, and animation scheduling.
- Preserve the intended refraction, highlight, tint, continuous geometry, gesture feel, interruption behavior, and Android fallback paths.
- Add regression coverage for rendering paths, component interactions, accessibility/reduced motion, and privacy.
- Gate: all affected tests pass; target-device comparisons show the recorded improvement with no material fidelity or stability regression.

### W5 — Demo APK size and packaging
- Measure APK contents by resource, native ABI, DEX, fonts/symbols, and assets. Remove only redundant or nonessential demo payloads, compress/re-encode assets where visual comparison passes, and use R8/resource shrinking where safe.
- Keep the reusable published library artifacts and their public APIs intact. Keep all demo content offline.
- Gate: APK size is lower or every rejected size change has a documented fidelity/API reason; installation, launch, and demo coverage pass.

### W6 — Release pipeline and artifact verification
- Build a release-optimized demo APK for the sample. Use a temporary CI signing key as authorized, clearly label it as non-upgrade-stable, and never publish the keystore or credentials.
- Run unit tests, lint, consumer compilation, and the relevant emulator interaction suite before release.
- Create a tagged GitHub Release and attach the APK plus checksum and a concise diagnostic/fidelity/known-limitations note.
- Verify downloaded asset size/hash, APK package/version/min SDK/ABI, Android signer verification, and clean installation. Verify in-place upgrade only if an earlier APK with the same certificate exists; otherwise state that upgrade continuity is unproven.
- Gate: release is non-draft, asset is downloadable, checks pass for the exact commit, and all signing/upgrade limitations are explicit.

### W7 — Upstream maintenance and final handoff
- Add a safe upstream sync process: compare upstream commits, review files/dependencies/manifests, run privacy/build/visual tests, then merge or document a deliberate exclusion.
- Keep a batch ledger with commit/run links, evidence, outcomes, and next checkpoint.
- Gate: docs explain how applications consume the modules, how to run/export diagnostics, privacy boundary, build/release process, and current measured limitations.

## Hard limits and evidence rules

- A non-root Android app cannot report every internal GPU counter, panel measurement, battery-cell state, or vendor thermal sensor. Report only documented values exposed to the app and explicitly mark unavailable fields.
- A single report can support a strong optimization pass, but it cannot guarantee performance will never regress after OS, dependency, device-temperature, or workload changes. Preserve automated regression checks and repeat the report after material renderer changes.
- Do not claim the owner's physical phone was tested unless a real device session or owner-provided report is available.
- Do not weaken tests or remove visual behavior to make a benchmark or release pass.

## Ledger

- W0: source confirmed as fork of NEORUAA/Glasmio; main baseline version 0.1.7 / versionCode 8. The fork source manifests had no INTERNET permission; no releases or workflow runs were present at inspection.
- W1: implemented source/dependency/merged-manifest privacy guard `scripts/verify_privacy.py`, wired into Build and Demo workflows, and changed the fork's Demo workflow to publish a rolling GitHub prerelease APK named `Water-demo.apk`. The sample manifest had no permissions at baseline. CI and packaged-APK verification remain unrun.
- W2: added a local report preview and explicit Android share-sheet action, device/API/ABI/display/memory/PSS/thermal/battery/permissions, and opt-in bounded Activity Window frame pacing percentiles from the FPS Counter. Added workload instructions and unit tests for report fields/redaction, bounded samples, and deadline misses. The report is not automatically uploaded and contains no unique device IDs. Compilation and tests remain unverified.
- W5: no APK size measurement or asset change yet; size optimization is pending evidence.
- W6: release path is prepared to use the workflow runner's temporary debug signing key on this fork. At current head `28d2bd0aba31bb02c034f4b5be53532718fe4bbe`, the GitHub API showed zero workflow runs and zero releases. The local workspace has no Gradle or adb executable. The browser Actions session showed no runs; its secure sign-in request did not proceed. No APK has been built or uploaded.
- W3/W4/W5/W6/W7: target-device performance profiling, visual comparison, measured optimization, final tests and release verification are still open. Do not claim Reno10 validation or provide a release download until the exact head has passed CI and its APK is verified.
