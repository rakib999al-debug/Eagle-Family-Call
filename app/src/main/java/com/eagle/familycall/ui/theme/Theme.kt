package com.eagle.familycall.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val EagleLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlueSoft,
    onPrimaryContainer = EagleNavy,
    secondary = EagleNavy,
    onSecondary = PureWhite,
    secondaryContainer = SkySilver,
    onSecondaryContainer = EagleNavy,
    background = PureWhite,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = SoftMistBackground,
    onSurfaceVariant = SlateGray,
    outline = GlassBorderSilver,
    error = CrimsonRed,
    onError = PureWhite,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonRed
)

@Composable
fun EagleFamilyCallTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = EagleLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = PureWhite.toArgb()
                window.navigationBarColor = PureWhite.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
