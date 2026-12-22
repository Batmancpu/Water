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
        "Controls:Segment:DayWeekMonth",
        "Controls:Segment:MutedLowMediumHigh",
        "Controls:Segment:NoiseControl",
        "Controls:ColorPickerBtn",
        "Controls:ContinueBtn",
        "Controls:SizeSmall",
        "Controls:SizeMedium",
        "Controls:SizeLarge",
        "Controls:DeleteBtn",
        "Controls:DeleteProminentBtn",
        // Materials
        "Materials:GlassBtn",
        "Materials:GlassProminentBtn",
        // Typography
        "Typography:SizeButton",
        // Text Editing
        "TextEdit:Editor",
        // Messages
        "Messages:Bubble0",
        // Theme & Settings
        "Global:Theme:DarkLight",
    )

    fun formatCoverage(touched: Set<String>): String {
        val missed = plannedTargets.filter { it !in touched }
        return buildString {
            appendLine("BENCHMARK COVERAGE")
            appendLine("planned_targets=${plannedTargets.size} touched_targets=${touched.size} missed_targets=${missed.size}")
            if (missed.isNotEmpty()) {
                appendLine("missed=${missed.joinToString(",")}")
            }
        }.trimEnd()
    }
}
