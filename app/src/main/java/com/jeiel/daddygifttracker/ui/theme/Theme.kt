package com.jeiel.daddygifttracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jeiel.daddygifttracker.R

/**
 * 장부의 색. 글과 단추는 먹색이고, 색은 돈의 방향에만 쓴다. 보낸 돈은 주홍, 받은 돈은 쪽빛.
 * 색만으로 뜻을 전하지 않도록 금액 옆에는 늘 '보냄'·'받음'을 적는다.
 */
@Immutable
data class Ink(
    val paper: Color,
    val sheet: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val fill: Color,
    val onInk: Color,
    val given: Color,
    val received: Color,
    val envelope: Color = Color(0xFFFBFAF6),
    val envelopeInk: Color = Color(0xFF1B1A18),
    val envelopeLine: Color = Color(0xFFD9D5CA),
)

private val Light = Ink(
    paper = Color(0xFFF3F5F3), sheet = Color(0xFFFFFFFF), ink = Color(0xFF17201D), soft = Color(0xFF59645F),
    line = Color(0xFFDCE1DD), fill = Color(0xFFE7EBE8), onInk = Color(0xFFFFFFFF),
    given = Color(0xFFB5401F), received = Color(0xFF1C5B7C),
)

private val Dark = Ink(
    paper = Color(0xFF111413), sheet = Color(0xFF1B1F1D), ink = Color(0xFFEDF0EE), soft = Color(0xFFA5AFAA),
    line = Color(0xFF2D3330), fill = Color(0xFF272C2A), onInk = Color(0xFF111413),
    given = Color(0xFFF3957A), received = Color(0xFF86C1E0),
    envelope = Color(0xFFEDEAE1), envelopeLine = Color(0xFFC9C4B6),
)

val LocalInk = staticCompositionLocalOf { Light }

val Sans = FontFamily(
    Font(R.font.sans_regular, FontWeight.Normal),
    Font(R.font.sans_bold, FontWeight.Bold),
)
val Serif = FontFamily(Font(R.font.serif_bold, FontWeight.Bold))

/** 숫자 폭을 같게 해 금액의 자릿수가 줄마다 맞는다. */
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Sans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "tnum")

private val Type = Typography(
    displaySmall = style(34, 42, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(23, 31, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(17, 24, FontWeight.Bold),
    titleSmall = style(15, 21, FontWeight.Bold),
    bodyLarge = style(17, 25),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 19),
    labelLarge = style(16, 22, FontWeight.Bold),
    labelMedium = style(13, 18, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

@Composable
fun GyeongjosaTheme(dark: Boolean, content: @Composable () -> Unit) {
    val ink = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = ink.ink, onPrimary = ink.onInk, primaryContainer = ink.fill, onPrimaryContainer = ink.ink,
        secondary = ink.ink, onSecondary = ink.onInk, secondaryContainer = ink.fill, onSecondaryContainer = ink.ink,
        tertiary = ink.received, onTertiary = ink.onInk,
        background = ink.paper, onBackground = ink.ink, surface = ink.sheet, onSurface = ink.ink,
        surfaceVariant = ink.fill, onSurfaceVariant = ink.soft, surfaceTint = ink.sheet,
        surfaceContainerLowest = ink.sheet, surfaceContainerLow = ink.sheet, surfaceContainer = ink.sheet,
        surfaceContainerHigh = ink.sheet, surfaceContainerHighest = ink.fill,
        inverseSurface = ink.ink, inverseOnSurface = ink.onInk, inversePrimary = ink.onInk,
        outline = ink.soft, outlineVariant = ink.line, error = ink.given, onError = ink.onInk,
    )
    CompositionLocalProvider(LocalInk provides ink) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
