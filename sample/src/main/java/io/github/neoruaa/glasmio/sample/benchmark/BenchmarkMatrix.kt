package io.github.neoruaa.glasmio.sample.benchmark

/** Stable, auditable route coverage. These rows are planned work, never proof of execution. */
internal enum class BenchmarkTheme { Light, Dark }
internal enum class BenchmarkProfile { Normal, Stress }

internal data class BenchmarkGroup(
    val id: String,
    val route: String,
    val targets: List<String>,
    val actions: List<String>,
    val expectedEvidence: String,
) {
    init {
        require(id.matches(Regex("[A-Z][0-9]{2}"))) { "Invalid benchmark group id: $id" }
        require(route.isNotBlank() && targets.isNotEmpty() && actions.isNotEmpty())
        require(expectedEvidence.isNotBlank())
    }
}

internal data class BenchmarkCell(
    val groupId: String,
    val targetId: String,
    val theme: BenchmarkTheme,
    val profile: BenchmarkProfile,
)

internal object BenchmarkMatrix {
    val groups = listOf(
        group("H01", "Home", "catalog", "open every catalog destination", "exact route and visible destination draw"),
        group("H02", "Home", "tab.home", "select each tab; reselect; drag; hold; compact and expand", "selection and settled indicator"),
        group("H03", "Home", "header.large-title", "collapse; expand; overscroll; back gesture finish and cancel", "header progress and correct back stack"),
        group("M01", "Materials", "material.regular-small", "material.regular-medium", "material.regular-large", "material.clear", "press and move over contrast fixtures", "declared material rendered in each theme"),
        group("M02", "Materials", "glass.fusion", "separated/fused × fusion on/off; add; reset; favorite; menu; popover", "group topology and resulting state"),
        group("M03", "Adaptive Glass", "adaptive-glass-block", "drag corners, center, diagonals, luminance boundaries and clamp", "position, backdrop response and no navigation theft"),
        group("M04", "Liquid Glass", "diffusion", "clear/default/tinted; endpoints, midpoint and detent neighbors", "selected detent and rendered preview"),
        group("C01", "Controls", "switch.enabled", "tap both directions; hold; drag; reverse; cancel; vertical drift", "callback count, state and settled lens"),
        group("C02", "Controls", "stepper", "field", "button.small", "button.medium", "button.large", "button.disabled", "step bounds; edit; loading; destructive variants", "clamped values and enabled-state behavior"),
        group("C03", "Controls", "slider.continuous", "slider.icons", "slider.stepped", "slider.stepped-icons", "slider.ticks", "slider.balance", "slider.volume", "slider.adaptive", "0/.25/.5/.75/1 sweep; reverse; cancel; RTL", "mapping, detents, callbacks and settled thumb"),
        group("C04", "Controls", "segment.day-week-month", "segment.volume", "segment.adaptive", "select every item; drag and reverse; adaptive positions", "selection and adaptive position"),
        group("C05", "Controls", "preference.switch", "preference.edit", "preference.choice", "preference.disabled", "toggle, confirm/cancel, choose System/Light/Dark", "fixture state only and disabled invariance"),
        group("K01", "Controls", "picker.open-button", "picker.color-well", "open, switch mode, dismiss by close/back and reopen", "visible picker window and selection state"),
        group("K02", "Controls", "picker.grid", "picker.spectrum", "all grid row×column cells; spectrum grid, edges, diagonals, reverse", "each intended coordinate and selected result"),
        group("K03", "Controls", "picker.channels", "picker.opacity", "channels 0/1/127/254/255; invalid drafts; valid/partial hex", "validated value, alpha and no accidental dismissal"),
        group("K04", "Controls", "picker.swatch", "picker.favorite", "picker.eyedropper", "all swatches; add/duplicate/capacity; bundled-image sample", "favorite behavior and sampled fixture color"),
        group("N01", "Navigation", "compact-tab", "badge", "toolbar.style", "all tab and toolbar styles; badge action", "rendered selection, badge and toolbar mode"),
        group("L01", "Lists", "list.grid-toggle", "list.refresh", "list.scrollbar", "toggle; fling both ways; refresh threshold; drag scrollbar", "layout and single refresh completion"),
        group("L02", "Lists", "swipe.read", "swipe.flag", "swipe.archive", "swipe.delete", "partial reveal, action, reverse and vertical escape", "only selected row changes"),
        group("L03", "Lists", "reorder", "grouped-row", "flat-actions", "move, cancel, inspect every row variant and truncation", "order, row callback and clipping"),
        group("S01", "Search", "search.floating", "search.index", "search.scope", "search.token", "query titles/subtitles; scope/token; whitespace; no result; clear; reopen", "expected result IDs and empty state"),
        group("U01", "Menus", "menu.popup", "menu.popover", "menu.tooltip", "popup choices; open by press/drag; outside/back; dark mode", "anchor, selection callback and dismissal"),
        group("U02", "Menus", "menu.cascade", "all branches and leaves; traverse forward/back and dismiss", "exact submenu ancestry"),
        group("U03", "Menus", "alert.save", "alert.input", "tooltip", "popover", "cancel/save; valid/empty input; focus and dismiss", "result and overlay lifetime"),
        group("B01", "Sheets", "sheet.medium", "sheet.full", "sheet.drag", "detents, slow/fast drag, interrupt, scroll handoff, close/back", "detent and dismissal callback"),
        group("B02", "Sheets", "sheet.non-draggable", "edit", "notifications", "attempt forbidden drag; edit; toggle; repeat open/close", "position invariant and controls remain usable"),
        group("B03", "Sheets", "sheet.action", "share", "duplicate", "cancel", "tap each; outside/back; ten rapid cycles", "fixture action once and window/host timing"),
        group("T01", "Text Styles and Dynamic Type", "dynamic-type.size", "text-style.role", "text-style.variant", "all 12 sizes × 12 roles × declared variants", "draw, wrapping, baseline and clipping"),
        group("T02", "Text Editing", "editor.selection", "editor.loupe", "editor.menu", "insert/delete/select; handles; sandbox clipboard; menu leaves", "editor value and selection state"),
        group("G01", "Messages", "message.bubble", "message.reaction", "message.context", "all reactions; add/edit/reply/copy/pin/delete/reset fixture", "correct message and reaction state"),
        group("I01", "Indicators", "indicator.pager", "indicator.progress", "indicator.empty", "all pages; reverse swipe; complete/reset progress; refresh", "pager synchronization and expected state"),
        group("P01", "Pickers", "picker.wheel-hours", "picker.wheel-minutes", "picker.date", "picker.calendar", "picker.multi-date", "picker.countdown", "every wheel value; boundaries, leap day, year boundary", "independent snap and selected-date state"),
        group("X01", "Settings", "settings.dark", "settings.reduce-transparency", "settings.hdr", "settings.rtl", "settings.separate-navigation", "settings.expand-navigation", "settings.fps", "toggle one by one; verify and restore fixture", "effective value and restored owner settings"),
        group("X02", "Cross-screen stress", "navigation.cross-screen", "three seeded permutations; back at first draw; interrupt scroll/menu/slider/sheet/picker", "no stuck input, overlay, focus or missing transition"),
    )

    val expectedCells: List<BenchmarkCell> by lazy {
        groups.flatMap { group -> group.targets.flatMap { target ->
            BenchmarkTheme.entries.flatMap { theme -> BenchmarkProfile.entries.map { profile ->
                BenchmarkCell(group.id, target, theme, profile)
            } }
        } }
    }

    fun validate(): List<String> = buildList {
        if (groups.size != 34) add("Expected exactly 34 scenario groups, found ${groups.size}")
        groups.groupBy { it.id }.filterValues { it.size != 1 }.keys.forEach { add("Duplicate group $it") }
        groups.forEach { group ->
            group.targets.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
                add("Duplicate target ${group.id}/$it")
            }
            BenchmarkTheme.entries.forEach { theme ->
                BenchmarkProfile.entries.forEach { profile ->
                    if (expectedCells.none { it.groupId == group.id && it.theme == theme && it.profile == profile }) {
                        add("Missing planned cell ${group.id}/$theme/$profile")
                    }
                }
            }
        }
    }

    private fun group(id: String, route: String, vararg values: String): BenchmarkGroup {
        require(values.size >= 3)
        return BenchmarkGroup(id, route, values.dropLast(2), listOf(values[values.lastIndex - 1]), values.last())
    }
}
