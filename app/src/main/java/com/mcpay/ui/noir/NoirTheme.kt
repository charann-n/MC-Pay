package com.mcpay.ui.noir

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mcpay.R

// ── 1. Color Tokens (UI_REDESIGN_SPEC.md §3) ──────────────────────
val NoirBg = Color(0xFF0B0B0D)
val NoirCard = Color(0xFF141416)
val NoirCardHigh = Color(0xFF232328)
val NoirBorder = Color(0xFF2A2A2F)
val NoirBorderInput = Color(0xFF2C2C31)
val NoirDashed = Color(0xFF2E2E34)
val NoirText = Color(0xFFFFFFFF)
val NoirMuted = Color(0xFF8B8B93)
val NoirMutedDim = Color(0xFF6E6E76)

// Signatures / Blocks
val NoirLavender = Color(0xFFB9A7FF)
val NoirLavenderEdge = Color(0xFF5A44C9)
val NoirContactsGreen = Color(0xFFC1FF72)

val NoirWhiteFace = Color(0xFFFFFFFF)
val NoirWhiteSecondaryFace = Color(0xFFEAEAEE)
val NoirWhiteEdge = Color(0xFF8E8E96)

val NoirTanFace = Color(0xFFE9BE8C)
val NoirTanEdge = Color(0xFF8F6330)

val NoirHeroFace = Color(0xFF141416)
val NoirHeroEdge = Color(0xFF34343B)

// Statuses
val NoirStatusSent = Color(0xFF7CF2B0)
val NoirStatusPending = Color(0xFFFFD36B)
val NoirStatusCancelled = Color(0xFF8A918B)

// ── 2. Fonts & Fallbacks (UI_REDESIGN_SPEC.md §3) ────────────────
val InstrumentSerif = FontFamily(
    Font(R.font.instrument_serif_regular, weight = FontWeight.Normal),
    Font(R.font.instrument_serif_italic, weight = FontWeight.Normal, style = FontStyle.Italic)
)

@OptIn(ExperimentalTextApi::class)
val Sora = FontFamily(
    Font(
        resId = R.font.sora,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.sora,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.sora,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

// ── 3. Shapes ────────────────────────────────────────────────────
val NoirCorner = 6.dp
val NoirSheetCorner = 14.dp
val NoirShape = RoundedCornerShape(NoirCorner)
val NoirSheetShape = RoundedCornerShape(topStart = NoirSheetCorner, topEnd = NoirSheetCorner)

// ── 4. Type Scale Styles ─────────────────────────────────────────
object NoirTypography {
    val screenTitle = TextStyle(
        fontFamily = InstrumentSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        color = NoirText
    )

    val heroLine = TextStyle(
        fontFamily = InstrumentSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 38.sp,
        color = NoirText
    )

    val bigAmount = TextStyle(
        fontFamily = InstrumentSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 64.sp,
        color = NoirText
    )

    val blockTitle = TextStyle(
        fontFamily = InstrumentSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        color = NoirText
    )

    val label = TextStyle(
        fontFamily = Sora,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        letterSpacing = 2.2.sp,
        color = NoirMuted
    )

    val bodyName = TextStyle(
        fontFamily = Sora,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = NoirText
    )

    val bodySecondary = TextStyle(
        fontFamily = Sora,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        color = NoirMuted
    )

    val keypadDigit = TextStyle(
        fontFamily = InstrumentSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        color = NoirText
    )
}

// ── 5. NoirTheme Composable ──────────────────────────────────────
@Composable
fun NoirTheme(content: @Composable () -> Unit) {
    val noirColorScheme = darkColorScheme(
        primary = NoirLavender,
        onPrimary = NoirBg,
        surface = NoirCard,
        onSurface = NoirText,
        background = NoirBg,
        onBackground = NoirText,
        outline = NoirBorder,
    )

    MaterialTheme(
        colorScheme = noirColorScheme,
        content = content
    )
}
