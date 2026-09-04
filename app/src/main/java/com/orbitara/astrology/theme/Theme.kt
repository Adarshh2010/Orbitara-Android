package com.orbitara.astrology.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import com.orbitara.astrology.utils.LocalDeviceTier
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberDeviceTier
import com.orbitara.astrology.utils.rememberMotionPolicy
import com.orbitara.astrology.utils.rememberMotionPreferences
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// ═══════════════════════════════════════════════════════════
//  Orbitara iOS-Inspired Theme
// ═══════════════════════════════════════════════════════════

// We enforce dark mode across the app for the premium astrology feel.
private val CosmicColorScheme = darkColorScheme(
    primary = AccentIvory,
    onPrimary = SystemBlack,
    primaryContainer = AccentIvoryMuted,
    onPrimaryContainer = SystemBlack,

    secondary = AccentBlue,
    onSecondary = SystemBlack,
    secondaryContainer = AccentBlueMuted,
    onSecondaryContainer = LabelPrimary,

    tertiary = AccentIndigo,
    onTertiary = SystemBlack,
    tertiaryContainer = SystemDarkTertiary,
    onTertiaryContainer = LabelSecondary,

    background = SystemDarkBackground,
    onBackground = LabelPrimary,

    surface = SystemDarkElevated,
    onSurface = LabelPrimary,
    surfaceVariant = SystemDarkGrouped,
    onSurfaceVariant = LabelSecondary,

    outline = SeparatorColor,
    outlineVariant = SeparatorOpaque,
    
    error = ErrorRed,
    onError = LabelPrimary
)

// ── iOS Style Shapes ──
val CosmicShapes = Shapes(
    small = RoundedCornerShape(CosmicRadius.Small.dp),
    medium = RoundedCornerShape(CosmicRadius.Medium.dp),
    large = RoundedCornerShape(CosmicRadius.Large.dp),
    extraLarge = RoundedCornerShape(CosmicRadius.XLarge.dp)
)

@Composable
fun CosmicPathTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = generateSequence(view.context) { ctx ->
                if (ctx is android.content.ContextWrapper) ctx.baseContext else null
            }.filterIsInstance<Activity>().firstOrNull()

            activity?.window?.let { window ->
                window.statusBarColor = SystemBlack.toArgb()
                window.navigationBarColor = SystemBlack.toArgb()
                
                // Enable edge-to-edge
                WindowCompat.setDecorFitsSystemWindows(window, false)
                
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    // Installed once, at the theme, rather than read per screen.
    //
    // Every ambient animation in the app is gated on this — the paywall orbits, the aurora
    // drift, the CTA shimmer. Reading the animator scale is a binder call, and providing it
    // here means it happens once per process instead of once per decorated composable, while
    // guaranteeing no screen can accidentally opt out of honouring the preference by
    // forgetting to look it up.
    val motionPreferences = rememberMotionPreferences()

    // Graded alongside the motion preference, and for the same reason: the read is a
    // getMemoryInfo call, the answer never changes for the life of the process, and every
    // ambient animation in the app needs it. Installing it here means no screen can forget to
    // scale itself to the hardware it landed on — see DeviceCapabilityTier for why the
    // isLowRamDevice flag alone was not enough to make that decision with.
    val deviceTier = rememberDeviceTier()

    CompositionLocalProvider(
        LocalMotionPreferences provides motionPreferences,
        LocalDeviceTier provides deviceTier,
    ) {
        val motionPolicy = rememberMotionPolicy()
        CompositionLocalProvider(LocalMotionPolicy provides motionPolicy) {
            MaterialTheme(
                colorScheme = CosmicColorScheme,
                typography = CosmicTypography,
                shapes = CosmicShapes,
                content = content,
            )
        }
    }
}
