package com.rishabh.holodash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Factory Catalog Black for the setup screen and the settings dialog: Material 3 components themed into the
 * HUD's world. Black ground, white hairlines, light exact type, letterspaced caps labels at about 60%, and one
 * coded colour block for state, always next to a word. Corners are square, like a printed sleeve.
 */

/** Ink at a given intensity, flattened onto the black ground so hairlines and text stay opaque. */
fun ink(intensity: Float): Color = lerp(Factory.ground, Factory.ink, intensity)

private val SquareCorners = RoundedCornerShape(0.dp)

/** Fixed size text in Archivo Expanded; ignores the system font scale like the rest of HoloDash. */
@Composable
fun factoryText(size: Float, weight: Int = 300, color: Color = Factory.ink, tracking: Float = 0f, lineHeight: Float = 0f): TextStyle =
    TextStyle(
        fontFamily = FactoryType.expanded,
        fontWeight = FontWeight(weight),
        fontSize = fsp(size),
        letterSpacing = fsp(tracking),
        lineHeight = if (lineHeight > 0f) fsp(lineHeight) else TextStyle.Default.lineHeight,
        color = color,
    )

@Composable
private fun factoryTypography(): Typography = Typography(
    titleLarge = factoryText(22f, 300),
    titleMedium = factoryText(16f, 400),
    bodyLarge = factoryText(15f, 300, lineHeight = 22f),
    bodyMedium = factoryText(14f, 300, lineHeight = 20f),
    bodySmall = factoryText(12f, 300, lineHeight = 18f),
    labelLarge = factoryText(13f, 400, tracking = 0.4f),
    labelMedium = factoryText(11f, 500, tracking = 1.5f),
    labelSmall = factoryText(10f, 500, tracking = 2f),
)

// A getter, so the debug-only paper palette (Factory.paper) applies too.
private val FactoryColors get() = darkColorScheme(
    primary = Factory.ink,
    onPrimary = Factory.ground,
    primaryContainer = ink(0.14f),
    onPrimaryContainer = Factory.ink,
    secondary = Factory.ink,
    onSecondary = Factory.ground,
    secondaryContainer = ink(0.14f),
    onSecondaryContainer = Factory.ink,
    tertiary = Factory.within,
    onTertiary = Factory.ground,
    background = Factory.ground,
    onBackground = Factory.ink,
    surface = Factory.ground,
    onSurface = Factory.ink,
    surfaceVariant = Factory.ground,
    onSurfaceVariant = ink(Factory.labelAlpha),
    surfaceTint = Factory.ground,
    surfaceBright = Factory.ground,
    surfaceDim = Factory.ground,
    surfaceContainerLowest = Factory.ground,
    surfaceContainerLow = Factory.ground,
    surfaceContainer = Factory.ground,
    surfaceContainerHigh = Factory.ground,
    surfaceContainerHighest = Factory.ground,
    inverseSurface = Factory.ink,
    inverseOnSurface = Factory.ground,
    outline = ink(Factory.contextAlpha),
    outlineVariant = ink(0.16f),
    error = Factory.over,
    onError = Factory.ground,
    scrim = Color.Black,
)

/** Material 3 theme for the setup and settings screens. */
@Composable
fun FactoryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FactoryColors,
        typography = factoryTypography(),
        shapes = Shapes(SquareCorners, SquareCorners, SquareCorners, SquareCorners, SquareCorners),
        content = content,
    )
}

/** Small letterspaced caps at about 60%, the label voice of the sleeve. */
@Composable
fun FactoryLabel(text: String, modifier: Modifier = Modifier, color: Color = ink(Factory.labelAlpha)) {
    Text(text.uppercase(), modifier, style = factoryText(10.5f, 500, color, tracking = 2.6f))
}

/** A white hairline rule. */
@Composable
fun Hairline(modifier: Modifier = Modifier, intensity: Float = Factory.contextAlpha) =
    HorizontalDivider(modifier, thickness = 1.dp, color = ink(intensity))

/** The one coded colour block, always paired with its word. */
@Composable
fun StateTag(word: String, colour: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(24.dp, 7.dp).background(colour))
        FactoryLabel(word, color = colour)
    }
}

/**
 * One catalogue entry: a caps label in a narrow left column and its content on the right, under a hairline.
 * Both the setup screen and settings use it, so the two screens read as one sleeve.
 */
@Composable
fun CatalogEntry(
    label: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 148.dp,
    labelTop: Dp = 20.dp,
    rule: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (rule) Hairline()
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)) {
            FactoryLabel(label, Modifier.width(labelWidth).padding(top = labelTop, end = 16.dp))
            Column(Modifier.weight(1f), content = content)
        }
    }
}

object FactoryControls {
    val square = SquareCorners

    @Composable
    fun outline(strong: Boolean) = BorderStroke(1.dp, if (strong) Factory.ink else ink(Factory.contextAlpha))

    @Composable
    fun outlinedButtonColors() = ButtonDefaults.outlinedButtonColors(
        containerColor = Color.Transparent,
        contentColor = Factory.ink,
        disabledContentColor = ink(Factory.quietAlpha),
    )

    @Composable
    fun switchColors() = SwitchDefaults.colors(
        checkedThumbColor = Factory.ground,
        checkedTrackColor = Factory.ink,
        checkedBorderColor = Factory.ink,
        checkedIconColor = Factory.ink,
        uncheckedThumbColor = ink(Factory.labelAlpha),
        uncheckedTrackColor = Factory.ground,
        uncheckedBorderColor = ink(Factory.contextAlpha),
        uncheckedIconColor = Factory.ground,
    )

    @Composable
    fun segmentedColors() = SegmentedButtonDefaults.colors(
        activeContainerColor = ink(0.14f),
        activeContentColor = Factory.ink,
        activeBorderColor = Factory.ink,
        inactiveContainerColor = Factory.ground,
        inactiveContentColor = ink(Factory.labelAlpha),
        inactiveBorderColor = ink(Factory.contextAlpha),
    )

    @Composable
    fun sliderColors() = SliderDefaults.colors(
        thumbColor = Factory.ink,
        activeTrackColor = Factory.ink,
        activeTickColor = Factory.ground,
        inactiveTrackColor = ink(0.16f),
        inactiveTickColor = ink(Factory.labelAlpha),
    )
}
