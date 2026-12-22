## 2026-12-21 · Future Player consumer

Read [the shared integration contract](docs/PLAYER_INTEGRATION.md) alongside [the Water plan](docs/WATER_MASTER_PLAN.md). Continue independently authorized Water optimization. Keep the six libraries reusable and the sample separate. No Player integration or dependency changes from this planning note.

# Adaptive navigation terminology

- Use `Horizontal` for the bottom bar style and “short landscape window” when
  describing the adaptive window policy. Follow this convention in API names,
  tests, and documentation.

# Research artifacts

- Store reusable native analysis, design inspection, probe sources, frame captures,
  and device-validation evidence under `.local-research/` in this workspace.
  Do not use `/tmp` as the only copy of reusable research.
- Keep `.local-research/` ignored by Git. Do not commit extracted Apple binaries,
  IDA databases, local screenshots, generated probes, or raw tool responses.
- Keep concise implementation references intended for contributors in `docs/`.
  Link their supporting local evidence using workspace-relative paths.
- Write new research scripts and probes to `.local-research/` from the start;
  keep disposable build products separate from source and evidence.

# Brick-laying plan standard

Whenever writing an implementation plan saved in this repository (e.g., under `docs/`):
- Do **all** architecture, reasoning, edge-case discovery, and blind-spot analysis during the planning phase.
- Write every step in a concrete, sequential **brick-laying** format so a lower-cost or less-capable AI agent can execute it mechanically without re-reasoning:
  - Name the **exact** file paths, line ranges, class/function/parameter names, and target modifiers.
  - Specify **exact** data structures, state transitions, timing constants, bounds checks, fallback paths, and restoration logic (`finally` blocks).
  - Enumerate **every** concrete control/variant/route explicitly — never write vague phrases like "etc.", "and other controls", or "test all menus".
  - Include **exact** verification commands, pass/fail acceptance criteria, and commit/release instructions.
- Clearly separate **planning commits** (`[skip ci]`) from **implementation commits** (which must pass CI and publish an APK on `main` Releases).

