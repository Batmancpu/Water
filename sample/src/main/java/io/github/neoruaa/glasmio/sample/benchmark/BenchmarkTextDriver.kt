package io.github.neoruaa.glasmio.sample.benchmark

import androidx.compose.runtime.MutableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.delay

/**
 * Drives synthetic character-by-character typing, deletion, selection, and replacement
 * through Compose's [TextFieldValue] pipeline without touching the OS clipboard or keyboard.
 */
internal object BenchmarkTextDriver {
    suspend fun exerciseEditor(
        state: MutableState<TextFieldValue>,
        sampleText: String = "The quick brown fox jumps over liquid glass 0123456789!\nLine two.",
        charDelayMs: Long = 20L,
        rapidBurst: Boolean = false,
    ) {
        val original = state.value
        try {
            val stepDelay = if (rapidBurst) 8L else charDelayMs
            var builder = StringBuilder()
            for (ch in sampleText) {
                builder.append(ch)
                state.value = TextFieldValue(builder.toString(), TextRange(builder.length))
                delay(stepDelay)
            }
            // Select a word
            val selEnd = builder.length.coerceAtMost(15)
            state.value = TextFieldValue(builder.toString(), TextRange(4, selEnd))
            delay(if (rapidBurst) 40L else 120L)
            // Backspace 8 characters
            repeat(8.coerceAtMost(builder.length)) {
                builder.deleteCharAt(builder.length - 1)
                state.value = TextFieldValue(builder.toString(), TextRange(builder.length))
                delay(stepDelay)
            }
        } finally {
            state.value = TextFieldValue(AnnotatedString(original.text), original.selection)
        }
    }
}
