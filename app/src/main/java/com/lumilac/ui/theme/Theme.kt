package com.lumilac.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage

private val LightColorScheme = lightColorScheme(
    primary = NavyBrand,
    onPrimary = Color.White,
    primaryContainer = NavyBrandSoft,
    onPrimaryContainer = NavyBrandDeep,
    secondary = GoldAccentDark,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = GoldAccentDark,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = NavyBrand,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = GlowingRedAlert,
    onError = Color.White,
    errorContainer = AlertContainerLight,
    onErrorContainer = GlowingRedAlert
)

private val DarkColorScheme = darkColorScheme(
    primary = GoldAccentSoft,
    onPrimary = NavyBrandDeep,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldAccentSoft,
    secondary = NavyBrandSoft,
    onSecondary = NavyBrandDeep,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = GoldAccentSoft,
    onTertiary = NavyBrandDeep,
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = GoldAccentSoft,
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = GlowingRedAlert,
    onError = Color.White,
    errorContainer = AlertContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

val LumilacShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun FaceRecognitionTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val currentLang = LocalAppLanguage.current
    val typography = lumilacTypography(isArabic = currentLang == AppLanguage.ARABIC)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let { win ->
                val insetsController = WindowCompat.getInsetsController(win, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = LumilacShapes,
            content = content
        )
    }
}

/**
 * Refined tonal shadow inspired by Apple / Stripe UI:
 * restrained blur and low-opacity tint for subtle depth without muddy halo artifacts.
 */
fun Modifier.coloredShadow(
    color: Color,
    elevation: Dp = 6.dp,
    shape: Shape = RoundedCornerShape(18.dp)
): Modifier = this.shadow(
    elevation = elevation.coerceAtMost(8.dp),
    shape = shape,
    clip = false,
    ambientColor = color.copy(alpha = 0.08f),
    spotColor = color.copy(alpha = 0.14f)
)
