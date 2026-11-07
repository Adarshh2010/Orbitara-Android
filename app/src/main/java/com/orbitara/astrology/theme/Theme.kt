package com.orbitara.astrology.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

// ═══════════════════════════════════════════════════════════
//  Orbitara Quiet Luxury Theme Architecture
// ═══════════════════════════════════════════════════════════

/**
 * Orbitara Sanctuary Appearance Modes.
 *
 * Designed with optical ergonomics, circadian biology, and quiet luxury in mind.
 */
enum class ThemeMode(val storageKey: String, val title: String, val subtitle: String) {
    CIRCADIAN(
        storageKey = "circadian",
        title = "Circadian Flow (Recommended)",
        subtitle = "Parchment by day (7 AM – 7 PM), Obsidian by night"
    ),
    SOLAR_PARCHMENT(
        storageKey = "solar_parchment",
        title = "Solar Parchment Codex",
        subtitle = "Warm alabaster and obsidian ink. Eye-safe, anti-glare daytime reading"
    ),
    CELESTIAL_OBSIDIAN(
        storageKey = "celestial_obsidian",
        title = "Obsidian Night",
        subtitle = "Deep space starlight and candlelight ivory. Intimate night reverie"
    ),
    SYSTEM(
        storageKey = "system",
        title = "System Default",
        subtitle = "Synchronize with your device's Android dark/light appearance"
    );

    companion object {
        fun fromKey(key: String?): ThemeMode {
            return entries.firstOrNull { it.storageKey == key } ?: CELESTIAL_OBSIDIAN
        }
    }
}

/**
 * Manages theme state, persistence, and circadian time checks.
 */
object ThemePreferences {
    private const val PREFS_NAME = "orbitara_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_OVERRIDE_DARK = "override_dark"
    private const val KEY_OVERRIDE_UNTIL = "override_until_ms"
    private const val KEY_MIGRATED_TO_AUTO = "migrated_to_auto_v1"

    /** Local hours that count as day: 7:00 to 18:59. Outside them the app is dark. */
    private val DAY_HOURS = 7..18

    /**
     * A user's tap on the day/night toggle, held until the next sunrise/sunset boundary
     * (7:00 or 19:00 local), after which the theme follows the clock again. Null when the clock
     * is in charge. A tap no longer switches the app into a fixed mode forever — that silently
     * turned automatic switching off for good, and there is no setting left to turn it back on.
     */
    data class ThemeOverride(val dark: Boolean, val untilMillis: Long)

    private val _overrideState = MutableStateFlow<ThemeOverride?>(null)
    val overrideState: StateFlow<ThemeOverride?> = _overrideState.asStateFlow()

    private val _themeModeState = MutableStateFlow(ThemeMode.CIRCADIAN)
    val themeModeState: StateFlow<ThemeMode> = _themeModeState.asStateFlow()

    val isDarkState: androidx.compose.runtime.MutableState<Boolean> = androidx.compose.runtime.mutableStateOf(true)

    @Volatile
    var isDarkCached: Boolean = true

    fun isCurrentDark(): Boolean = isDarkState.value

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Appearance is automatic now (Profile's appearance picker is gone). Anyone who had
        // picked a fixed mode is moved to automatic once, or they could never leave it.
        if (!prefs.getBoolean(KEY_MIGRATED_TO_AUTO, false)) {
            prefs.edit()
                .putString(KEY_THEME_MODE, ThemeMode.CIRCADIAN.storageKey)
                .putBoolean(KEY_MIGRATED_TO_AUTO, true)
                .apply()
        }
        val savedKey = prefs.getString(KEY_THEME_MODE, ThemeMode.CIRCADIAN.storageKey)
        val mode = ThemeMode.fromKey(savedKey)
        _themeModeState.value = mode
        val until = prefs.getLong(KEY_OVERRIDE_UNTIL, 0L)
        _overrideState.value = if (until > System.currentTimeMillis()) {
            ThemeOverride(prefs.getBoolean(KEY_OVERRIDE_DARK, true), until)
        } else {
            null
        }
        val dark = isDarkActive(mode, isDarkCached)
        isDarkCached = dark
        isDarkState.value = dark
        initialized = true
    }

    fun getThemeMode(context: Context): ThemeMode {
        if (!initialized) init(context)
        return _themeModeState.value
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        _themeModeState.value = mode
        val dark = isDarkActive(mode, isDarkCached)
        isDarkCached = dark
        isDarkState.value = dark
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
    }

    /** What the clock alone says right now. */
    fun clockSaysDark(): Boolean =
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY) !in DAY_HOURS

    /** The next local 7:00 or 19:00 — where automatic switching would flip the theme. */
    fun nextBoundaryMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        when {
            hour < DAY_HOURS.first -> cal.set(Calendar.HOUR_OF_DAY, DAY_HOURS.first)
            hour <= DAY_HOURS.last -> cal.set(Calendar.HOUR_OF_DAY, DAY_HOURS.last + 1)
            else -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, DAY_HOURS.first)
            }
        }
        return cal.timeInMillis
    }

    /**
     * The day/night toggle. Holds the user's choice until the next boundary, then hands back
     * to the clock. Choosing what the clock already says simply clears any override.
     */
    fun toggleFromUser(context: Context, dark: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val override = if (dark == clockSaysDark()) null else ThemeOverride(dark, nextBoundaryMillis())
        _overrideState.value = override
        _themeModeState.value = ThemeMode.CIRCADIAN
        prefs.edit()
            .putString(KEY_THEME_MODE, ThemeMode.CIRCADIAN.storageKey)
            .putBoolean(KEY_OVERRIDE_DARK, override?.dark ?: dark)
            .putLong(KEY_OVERRIDE_UNTIL, override?.untilMillis ?: 0L)
            .apply()
        isDarkCached = dark
        isDarkState.value = dark
    }

    fun isDarkActive(mode: ThemeMode, isSystemInDark: Boolean): Boolean {
        val dark = when (mode) {
            ThemeMode.CIRCADIAN -> {
                val override = _overrideState.value
                if (override != null && System.currentTimeMillis() < override.untilMillis) {
                    override.dark
                } else {
                    clockSaysDark()
                }
            }
            ThemeMode.SOLAR_PARCHMENT -> false
            ThemeMode.CELESTIAL_OBSIDIAN -> true
            ThemeMode.SYSTEM -> isSystemInDark
        }
        isDarkCached = dark
        return dark
    }
}

// ── Nocturnal Dark Scheme ──
private val CosmicDarkColorScheme = darkColorScheme(
    primary = StaticDarkColors.AccentIvory,
    onPrimary = StaticDarkColors.SystemBlack,
    primaryContainer = StaticDarkColors.AccentIvoryMuted,
    onPrimaryContainer = StaticDarkColors.SystemBlack,

    secondary = StaticDarkColors.AccentBlue,
    onSecondary = StaticDarkColors.SystemBlack,
    secondaryContainer = StaticDarkColors.AccentBlueMuted,
    onSecondaryContainer = StaticDarkColors.LabelPrimary,

    tertiary = StaticDarkColors.AccentPurple,
    onTertiary = StaticDarkColors.SystemBlack,
    tertiaryContainer = StaticDarkColors.SystemDarkTertiary,
    onTertiaryContainer = StaticDarkColors.LabelSecondary,

    background = StaticDarkColors.SystemDarkBackground,
    onBackground = StaticDarkColors.LabelPrimary,

    surface = StaticDarkColors.SystemDarkElevated,
    onSurface = StaticDarkColors.LabelPrimary,
    surfaceVariant = StaticDarkColors.SystemDarkGrouped,
    onSurfaceVariant = StaticDarkColors.LabelSecondary,

    outline = StaticDarkColors.SeparatorColor,
    outlineVariant = StaticDarkColors.SeparatorOpaque,
    
    error = Color(0xFFC85050),
    onError = StaticDarkColors.LabelPrimary
)

// ── Solar Parchment Scheme (Eye-Safe Warm Editorial Codex) ──
private val CosmicParchmentColorScheme = lightColorScheme(
    primary = Color(0xFF1C1917), // Obsidian Mineral Ink
    onPrimary = Color(0xFFF8F5EE), // Parchment on button
    primaryContainer = Color(0xFFF1ECE1),
    onPrimaryContainer = Color(0xFF1C1917),

    secondary = Color(0xFF38567A), // Celestial Twilight Slate
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8EEF5),
    onSecondaryContainer = Color(0xFF1C1917),

    tertiary = Color(0xFF9A7B38), // Antique Champagne Bronze
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF7F0E1),
    onTertiaryContainer = Color(0xFF1C1917),

    background = Color(0xFFF8F5EE), // Warm Alabaster Linen (Zero glare)
    onBackground = Color(0xFF1C1917),

    surface = Color(0xFFFFFFFF), // Crisp Archival Vellum
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFFCFAF7),
    onSurfaceVariant = Color(0xFF57534E),

    outline = Color(0xFFE6DFD3), // Delicate hairline rule
    outlineVariant = Color(0xFFDDD4C5),
    
    error = Color(0xFFC85050),
    onError = Color(0xFFFFFFFF)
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
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ThemePreferences.init(context)
    }

    val themeMode by ThemePreferences.themeModeState.collectAsState()
    val override by ThemePreferences.overrideState.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    // Automatic appearance used to be decided once, at launch: an app left open through 7 PM
    // stayed in daylight colours until it was restarted. A minute tick re-checks the clock.
    val minuteTick by androidx.compose.runtime.produceState(0) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            value += 1
        }
    }
    val isDark = remember(themeMode, isSystemDark, override, minuteTick) {
        val dark = ThemePreferences.isDarkActive(themeMode, isSystemDark)
        ThemePreferences.isDarkState.value = dark
        dark
    }
    val palette = if (isDark) CelestialObsidianPalette else SolarParchmentPalette
    val colorScheme = if (isDark) CosmicDarkColorScheme else CosmicParchmentColorScheme

    SideEffect {
        if (ThemePreferences.isDarkState.value != isDark) {
            ThemePreferences.isDarkState.value = isDark
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = generateSequence(view.context) { ctx ->
                if (ctx is android.content.ContextWrapper) ctx.baseContext else null
            }.filterIsInstance<Activity>().firstOrNull()

            activity?.window?.let { window ->
                val barColor = palette.canvas.toArgb()
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(barColor))
                // Edge-to-edge and transparent bars come from enableEdgeToEdge() in MainActivity,
                // the supported path on Android 15+. Setting bar colours or decor-fits on the
                // window here used Android 15's deprecated APIs, which Play Console flags; only
                // the icon colour follows the app's own theme.
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    val motionPreferences = rememberMotionPreferences()
    val deviceTier = rememberDeviceTier()

    CompositionLocalProvider(
        LocalOrbitaraColors provides palette,
        LocalMotionPreferences provides motionPreferences,
        LocalDeviceTier provides deviceTier,
    ) {
        val motionPolicy = rememberMotionPolicy()
        CompositionLocalProvider(LocalMotionPolicy provides motionPolicy) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = CosmicTypography,
                shapes = CosmicShapes,
            ) {
                // Every plain tappable surface dims under the thumb instead of rippling, and
                // nothing stretches or springs back at the end of a scroll: pages and sheets
                // stop where their content stops, on every device and in every orientation.
                CompositionLocalProvider(
                    androidx.compose.foundation.LocalIndication provides OrbitaraPressIndication,
                    androidx.compose.foundation.LocalOverscrollFactory provides null,
                    content = content,
                )
            }
        }
    }
}

/**
 * Enforces the nocturnal dark theme regardless of system or daytime setting.
 * Used for meditative and wellness spaces (Orba, Sound Sanctuary) that require
 * high-contrast celestial starlight readability.
 */
@Composable
fun ForceDarkTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalOrbitaraColors provides CelestialObsidianPalette,
    ) {
        MaterialTheme(
            colorScheme = CosmicDarkColorScheme,
            typography = CosmicTypography,
            shapes = CosmicShapes,
        ) {
            CompositionLocalProvider(
                androidx.compose.foundation.LocalIndication provides OrbitaraPressIndication,
                androidx.compose.foundation.LocalOverscrollFactory provides null,
                content = content,
            )
        }
    }
}

