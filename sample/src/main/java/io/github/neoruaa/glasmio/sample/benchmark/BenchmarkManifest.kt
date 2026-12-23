package io.github.neoruaa.glasmio.sample.benchmark

/**
 * Static checked-in manifest of planned benchmark target IDs.
 * Used to compute exact `touched / planned` coverage and list every missed target in reports.
 */
internal object BenchmarkManifest {
    val plannedTargets: List<String> = listOf(
        // Controls
        "Controls:MasterEnabled",
        "Controls:Switch",
        "Controls:Stepper",
        "Controls:TextField",
        "Controls:Slider:Continuous",
        "Controls:Slider:ContinuousIcons",
        "Controls:Slider:Stepped",
        "Controls:Slider:SteppedIcons",
        "Controls:Slider:Ticks",
        "Controls:Slider:Balance",
        "Controls:Slider:Volume",
        "Controls:Slider:Adaptive",
        "Controls:Segment:DayWeekMonth",
        "Controls:Segment:MutedLowMediumHigh",
        "Controls:Segment:NoiseControl",
        "Controls:ColorPickerBtn",
        "Controls:ColorWell",
        "ColorPicker:ModeSegment",
        "ColorPicker:Eyedropper",
        "ColorPicker:Close",
        "Controls:ContinueBtn",
        "Controls:SizeSmall",
        "Controls:SizeMedium",
        "Controls:SizeLarge",
        "Controls:DeleteBtn",
        "Controls:DeleteProminentBtn",
        // Materials
        "Materials:GlassBtn",
        "Materials:GlassProminentBtn",
        "Materials:Add",
        "Materials:Reset",
        "Materials:Like",
        "Materials:MenuBtn",
        "Materials:PopoverBtn",
        // Menus: Pop-up, Alert, InputAlert, Cascading header actions, top items, submenu, sub-submenu
        "Menus:PopUpButton",
        "Menus:AlertRow",
        "Menus:InputAlertRow",
        "AlertBtn:Cancel",
        "MenuHeader:Download",
        "MenuHeader:Favorite",
        "MenuHeader:Share",
        "MenuItem:Sort By",
        "MenuItem:Favorite",
        "SubMenuItem:1:Name",
        "SubMenuItem:1:Recent",
        "SubMenuItem:1:Date Added",
        "SubMenuItem:2:Newest First",
        "SubMenuItem:2:Oldest First",
        // Menus: Popover subcontrols
        "Menus:Popover:DarkMode",
        "Menus:Popover:NoteField",
        // Typography
        "Typography:SizeButton",
        // Text Editing
        "TextEdit:Editor",
        // Messages: Bubbles, Tapback reactions, More reactions, and context menu actions
        "Messages:Bubble0",
        "Messages:Bubble1",
        "MsgReaction:love",
        "MsgReaction:like",
        "MsgReaction:dislike",
        "MsgReaction:laugh",
        "MsgReaction:emphasize",
        "MsgReaction:question",
        "MsgReaction:star",
        "MsgReactionMore",
        "MsgAction:Reply",
        "MsgAction:Edit",
        "MsgAction:Copy",
        "MsgAction:Pin",
        "MsgAction:Delete",
        "Messages:Reset",
        // Theme & Settings
        "Global:Theme:DarkLight",
    )

    fun formatCoverage(touched: Set<String>): String {
        val missed = plannedTargets.filter { it !in touched }
        return buildString {
            appendLine("BENCHMARK COVERAGE")
            appendLine("planned_targets=${plannedTargets.size} touched_targets=${plannedTargets.count { it in touched }} extra_targets=${touched.count { it !in plannedTargets }} missed_targets=${missed.size}")
            if (missed.isNotEmpty()) {
                appendLine("missed=${missed.joinToString(",")}")
            }
        }.trimEnd()
    }
}
