package com.editordocs.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.editordocs.app.R

// ---------- Culorile logo-ului ----------

/** Albastrul din colțul de sus al logo-ului. */
val BrandBlue = Color(0xFF3B82F6)
/** Violetul din colțul de jos al logo-ului. */
val BrandViolet = Color(0xFF6D28D9)
/** Galbenul accentului de pe „é”. */
val BrandYellow = Color(0xFFFDE047)

/** Degradeul logo-ului (albastru → violet, pe diagonală). */
val BrandGradient = Brush.linearGradient(listOf(BrandBlue, BrandViolet))

/** Fontul interfeței (Inter, inclus în aplicație), ca aplicația să nu depindă de fontul temei telefonului. */
val UiFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFFA16207),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF9C3),
    onTertiaryContainer = Color(0xFF422006),
    background = Color(0xFFF8F8FC),
    onBackground = Color(0xFF14151A),
    surface = Color(0xFFF8F8FC),
    onSurface = Color(0xFF14151A),
    surfaceVariant = Color(0xFFE4E4EE),
    onSurfaceVariant = Color(0xFF55576A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F2F8),
    surfaceContainer = Color(0xFFECECF4),
    surfaceContainerHigh = Color(0xFFE6E6F0),
    surfaceContainerHighest = Color(0xFFE0E0EB),
    outline = Color(0xFF8A8CA0),
    outlineVariant = Color(0xFFCFD0DD),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF2E1065),
    secondaryContainer = Color(0xFF4C1D95),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandYellow,
    onTertiary = Color(0xFF422006),
    tertiaryContainer = Color(0xFF713F12),
    onTertiaryContainer = Color(0xFFFEF9C3),
    background = Color(0xFF0F1117),
    onBackground = Color(0xFFE6E7EE),
    surface = Color(0xFF0F1117),
    onSurface = Color(0xFFE6E7EE),
    surfaceVariant = Color(0xFF2A2D3A),
    onSurfaceVariant = Color(0xFFA9ACBD),
    surfaceContainerLowest = Color(0xFF0A0C11),
    surfaceContainerLow = Color(0xFF14171F),
    surfaceContainer = Color(0xFF181B24),
    surfaceContainerHigh = Color(0xFF20232E),
    surfaceContainerHighest = Color(0xFF292C38),
    outline = Color(0xFF6E7183),
    outlineVariant = Color(0xFF353849),
)

private val AppTypography: Typography = Typography().let { t ->
    fun TextStyle.ui() = copy(fontFamily = UiFont)
    Typography(
        displayLarge = t.displayLarge.ui(),
        displayMedium = t.displayMedium.ui(),
        displaySmall = t.displaySmall.ui(),
        headlineLarge = t.headlineLarge.ui(),
        headlineMedium = t.headlineMedium.ui(),
        headlineSmall = t.headlineSmall.ui(),
        titleLarge = t.titleLarge.ui(),
        titleMedium = t.titleMedium.ui(),
        titleSmall = t.titleSmall.ui(),
        bodyLarge = t.bodyLarge.ui(),
        bodyMedium = t.bodyMedium.ui(),
        bodySmall = t.bodySmall.ui(),
        labelLarge = t.labelLarge.ui(),
        labelMedium = t.labelMedium.ui(),
        labelSmall = t.labelSmall.ui(),
    )
}

/** Tema aplicației: culorile logo-ului (nu cele din imaginea de fundal a telefonului). */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
