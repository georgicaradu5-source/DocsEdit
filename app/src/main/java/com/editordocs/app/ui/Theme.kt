package com.editordocs.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.editordocs.app.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Blue = Color(0xFF1E5EB8)

/** Fontul interfeței (Inter, inclus în aplicație), ca aplicația să nu depindă de fontul temei telefonului. */
val UiFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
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

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFF9DC1FF))
        else -> lightColorScheme(primary = Blue)
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}
