package io.github.neoruaa.glasmio.core

import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Canonical accent palette shared across themes.
 * Theme defaults use systemBlue; systemRed is preserved for destructive roles and legacy callers.
 */
object GlasmioSystemColors {
    val systemBlueLight = Color(0xFF0088FF)
    val systemBlueDark = Color(0xFF0091FF)
    val systemRedLight = Color(0xFFFF3B30)
    val systemRedDark = Color(0xFFFF4245)
    val systemGreenLight = Color(0xFF34C759)
    val systemGreenDark = Color(0xFF30D158)
    val systemOrangeLight = Color(0xFFFF9500)
    val systemOrangeDark = Color(0xFFFF9F0A)
    val separatorLight = Color(0x2E3C3C43)
    val separatorDark = Color(0x3DFFFFFF)
    val secondaryFillLight = Color(0x28787880)
    val secondaryFillDark = Color(0x52787880)
    val tertiaryLabelLight = Color(0x4D3C3C43)
    val tertiaryLabelDark = Color(0x4DEBEBF5)
}

@Immutable
data class GlasmioButtonSpec(
    val height: Dp,
    val minWidth: Dp,
    val minTouchTarget: Dp = 48.dp,
    val horizontalPadding: Dp,
    val iconSpacing: Dp,
    val iconSize: Dp,
    val fontSize: TextUnit,
    val fontWeight: FontWeight,
    val maxAspectRatio: Float? = null,
    val cornerRadius: Dp? = null,
)

object GlasmioButtonTokens {
    val Small = GlasmioButtonSpec(
        height = 28.dp,
        minWidth = 56.dp,
        minTouchTarget = 48.dp,
        horizontalPadding = 10.dp,
        iconSpacing = 4.dp,
        iconSize = 15.dp,
        fontSize = 15.sp,
        fontWeight = FontWeight(510),
    )
    val Medium = GlasmioButtonSpec(
        height = 34.dp,
        minWidth = 68.dp,
        minTouchTarget = 48.dp,
        horizontalPadding = 12.dp,
        iconSpacing = 4.dp,
        iconSize = 15.dp,
        fontSize = 15.sp,
        fontWeight = FontWeight(510),
    )
    val Large = GlasmioButtonSpec(
        height = 50.dp,
        minWidth = 88.dp,
        minTouchTarget = 50.dp,
        horizontalPadding = 20.dp,
        iconSpacing = 4.dp,
        iconSize = 17.dp,
        fontSize = 17.sp,
        fontWeight = FontWeight(510),
    )
    val ProminentHorizontalPadding: Dp = 16.dp
    val IconButtonSize: Dp = 44.dp
    val IconButtonMinTouchTarget: Dp = 48.dp
}

object GlasmioRadii {
    val extraSmall: Dp = 8.dp
    val small: Dp = 16.dp
    val medium: Dp = 26.dp
    val floating: Dp = 32.dp
    val large: Dp = 38.dp
    val extraLarge: Dp = 44.dp
}

object GlasmioIconTokens {
    val compact: Dp = 16.dp
    val toolbar: Dp = 17.dp
    val regular: Dp = 20.dp
    val rowSlot: Dp = 24.dp
    val prominent: Dp = 28.dp
    val checkmark: Dp = 17.dp
    val defaultStroke: Dp = 1.5.dp
}

object GlasmioStrokeTokens {
    val hairline: Dp = 0.5.dp
    val subtle: Dp = 0.75.dp
    val regular: Dp = 1.dp
    val focus: Dp = 2.dp
}

@Immutable
data class GlasmioShadowSpec(
    val radius: Dp,
    val offsetY: Dp,
    val alpha: Float,
)

object GlasmioElevationTokens {
    val Subtle = GlasmioShadowSpec(radius = 8.dp, offsetY = 2.dp, alpha = 0.04f)
    val NavEdge = GlasmioShadowSpec(radius = 12.dp, offsetY = (-3).dp, alpha = 0.04f)
    val Floating = GlasmioShadowSpec(radius = 18.dp, offsetY = 6.dp, alpha = 0.10f)
    val Sheet = GlasmioShadowSpec(radius = 28.dp, offsetY = 8.dp, alpha = 0.16f)
}

object GlasmioSurfaceTokens {
    val topBarHeight: Dp = 62.dp
    val toolbarControlHeight: Dp = 44.dp
    val toolbarActionGap: Dp = 8.dp
    val floatingSearchPadding: Dp = 10.dp
    val listRowHeight: Dp = 52.dp
    val listRowSubtitleHeight: Dp = 68.dp
    val bottomBarHeight: Dp = 64.dp
}

object GlasmioMotionPresets {
    fun <T> controlLift(): SpringSpec<T> = spring(dampingRatio = 0.625f, stiffness = Spring.StiffnessMedium)
    fun <T> sheetPresent(): SpringSpec<T> = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    fun <T> alertPresent(): SpringSpec<T> = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    fun <T> menuPanel(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    fun <T> tabSwitch(): SpringSpec<T> = spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium)
}

/**
 * Host-supplied font bundle for reusable Glasmio libraries.
 * Published library AARs intentionally exclude bundled `.ttf`/`.otf` font files.
 */
@Immutable
data class GlasmioFontConfig(
    val bodyFamily: FontFamily = FontFamily.Default,
    val italicFamily: FontFamily? = null,
    val symbolTypeface: Typeface? = null,
)
