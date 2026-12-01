package com.rishabh.holodash

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * "Factory Catalog Black" (night redesign, 29 Nov 2026): vast unprinted black, white hairlines, numbers set
 * light and exact, one coded colour block for the limit state, always paired with a word. See DESIGN.md.
 */
object Factory {
    /**
     * Debug builds only: a light "paper" palette, used solely to take light screenshots for the portfolio's light theme
     * (launch extra --ez paper true). The app itself is always black: on the acrylic, black shows nothing.
     */
    var paper = false

    val ground: Color get() = if (paper) Color(0xFFFBF9F8) else Color(0xFF0A0A0A)
    val ink: Color get() = if (paper) Color(0xFF16141F) else Color(0xFFEDEDED)
    /** Limit state block: within the limit. */
    val within: Color get() = if (paper) Color(0xFF2E7287) else Color(0xFF4A90A4)
    /** Limit state block: over the limit. */
    val over: Color get() = if (paper) Color(0xFFC9381C) else Color(0xFFE04A2F)
    /** Context (other roads) sits at about 40% so the route alone reads at full intensity. */
    const val contextAlpha = 0.38f
    const val labelAlpha = 0.6f
    /** Disabled controls on the setup and settings screens. */
    const val quietAlpha = 0.35f
}

/** Archivo at width 125 (Expanded), the Factory face. OFL, in res/font. */
@OptIn(ExperimentalTextApi::class)
object FactoryType {
    private fun archivo(weight: Int) = Font(
        R.font.archivo,
        FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("wdth", 125f)),
    )
    val expanded = FontFamily(listOf(200, 300, 400, 500, 600).map(::archivo))
}

/** Fixed sizes in dp, so Android's font size setting doesn't break layouts built for the acrylic (Larger HUD text covers that need). */
@Composable
fun fsp(points: Float): TextUnit = (points / LocalDensity.current.fontScale).sp
