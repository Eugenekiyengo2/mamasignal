package org.mamasignal.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.mamasignal.app.R

/**
 * The app carries its own fonts, so it looks the same on every phone whatever font the phone is set to
 * (some phones are set to handwriting styles). Inter for reading, DM Sans for titles. Both under the
 * SIL Open Font License (assets/licence_*.txt).
 */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val DmSans = FontFamily(
    Font(R.font.dmsans_semibold, FontWeight.SemiBold),
    Font(R.font.dmsans_bold, FontWeight.Bold),
)

// Neutrals with a hint of the brand, so greys never look cold next to berry.
val Ink = Color(0xFF231A1F)
val InkMuted = Color(0xFF6E5F67)
val LineColor = Color(0xFFE6DCE0)
val CanvasBg = Color(0xFFFAF7F8)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, track: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp)
private fun title(size: Int, line: Int, weight: FontWeight = FontWeight.Bold, track: Double = -0.2) =
    TextStyle(fontFamily = DmSans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp)

val MamaTypography = Typography(
    displaySmall = title(34, 40),
    headlineLarge = title(30, 36),
    headlineMedium = title(26, 32),
    headlineSmall = title(22, 28),
    titleLarge = title(21, 28),
    titleMedium = body(16, 22, FontWeight.SemiBold),
    titleSmall = body(14, 20, FontWeight.SemiBold),
    bodyLarge = body(16, 24),
    bodyMedium = body(14, 20),
    bodySmall = body(12, 16),
    labelLarge = body(14, 20, FontWeight.SemiBold, 0.1),
    labelMedium = body(12, 16, FontWeight.Medium, 0.2),
    labelSmall = body(11, 16, FontWeight.Medium, 0.4),
)

val MamaShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), // text fields
    small = RoundedCornerShape(12.dp),      // chips, menus
    medium = RoundedCornerShape(16.dp),     // cards
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp), // dialogs
)

@Composable
fun MamaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Berry, onPrimary = Color.White,
            primaryContainer = Blush, onPrimaryContainer = Color(0xFF5E0F30),
            secondary = Color(0xFF7A5866), onSecondary = Color.White,
            secondaryContainer = Color(0xFFF3E6EB), onSecondaryContainer = Color(0xFF3A1F2B),
            tertiary = Green, onTertiary = Color.White,
            error = Red, onError = Color.White,
            background = CanvasBg, onBackground = Ink,
            surface = Color.White, onSurface = Ink,
            surfaceVariant = Color(0xFFF4EEF1), onSurfaceVariant = InkMuted,
            surfaceTint = Color.White,
            outline = Color(0xFFCDBFC5), outlineVariant = LineColor,
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCFAFB),
            surfaceContainer = Color(0xFFF8F3F5), surfaceContainerHigh = Color(0xFFF4EEF1), surfaceContainerHighest = Color(0xFFF0E9EC),
        ),
        typography = MamaTypography,
        shapes = MamaShapes,
        content = content,
    )
}
