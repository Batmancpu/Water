# Water benchmark implementation ledger

Directive: `docs/WATER_FULL_BENCHMARK_PLAN.md` on `main` at `b906889f5cf570d35bae5c078fecc4148678265f`.
Baseline checkout: `6bad8ec8fa42a270bdfb027e07b1e81bc306550d`.

| Phase | Scope | State | Verification / remaining |
|---|---|---|---|
| A | Inventory, stable scenario model, theme/profile expansion | In progress | 34 group definitions and unit tests added. Build not yet run. No runtime execution evidence. |
| B | Isolated production-path interaction runner | Not started | Existing WaterExercise still runs the historical scripted tour. |
| C | Complete 34-group interactions and fixtures | Not started | Matrix currently defines high-level targets and actions only. |
| D | Window-aware diagnostics v3, report and lifecycle | Not started | Existing FrameDiagnostics remains unchanged. |
| E | Trace-led fidelity-preserving optimization | Not started | No performance code changed. |
| F | Unit, instrumentation, emulator and paired-device validation | Not started | Local Gradle wrapper cannot download Gradle because network is unavailable. |
| G | Verified release and final handoff | Not started | No APK built or released. |

Do not mark a matrix case covered until runtime observation confirms the required target, action, callback/state change and resulting draw. Manifest expansion is planned coverage only. No on-device performance result is available.
