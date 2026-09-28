package com.orbitara.astrology.storeshots

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.CosmicPathTheme
import com.orbitara.astrology.theme.ThemeMode
import com.orbitara.astrology.theme.ThemePreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import java.io.File

/**
 * Shared plumbing for Play Store captures.
 *
 * The demo profile is a fictional account, used so no real user's name or birth data can reach
 * a public listing.
 */
object StoreShotHarness {
    val outDir: File = File(System.getProperty("storeshots.out") ?: "build/storeshots").apply { mkdirs() }

    val demoProfile = UserProfile(
        name = "Karl",
        birthDay = 14,
        birthMonth = 3,
        birthYear = "1996",
        birthTime = "07:42",
        birthPlace = "Mumbai, India",
        zodiacSign = getZodiacByMonth(3, 14),
        gender = "Male",
        latitude = 19.0760,
        longitude = 72.8777,
    )

    fun advance(rule: AndroidComposeTestRule<*, ComponentActivity>, ms: Long) {
        var t = 0L
        while (t < ms) {
            rule.mainClock.advanceTimeBy(250)
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(250))
            t += 250
        }
    }

    fun setTheme(dark: Boolean) {
        // init() migrates a fresh install to automatic day/night; run it first so the
        // explicit choice below is the one that sticks.
        ThemePreferences.init(ApplicationProvider.getApplicationContext())
        ThemePreferences.setThemeMode(
            ApplicationProvider.getApplicationContext(),
            if (dark) ThemeMode.CELESTIAL_OBSIDIAN else ThemeMode.SOLAR_PARCHMENT,
        )
    }

    fun capture(
        rule: AndroidComposeTestRule<*, ComponentActivity>,
        name: String,
        dark: Boolean,
        settleMs: Long = 4_000,
        before: () -> Unit = {},
        afterActMs: Long = 0,
        realWaitMs: Long = 0,
        act: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        if (com.google.firebase.FirebaseApp.getApps(ctx).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(ctx)
        }
        setTheme(dark)
        before()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CosmicPathTheme {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas)
                ) { content() }
            }
        }
        advance(rule, settleMs)
        act()
        advance(rule, afterActMs)
        if (realWaitMs > 0) {
            var w = 0L
            while (w < realWaitMs) {
                Thread.sleep(100); w += 100
                rule.mainClock.advanceTimeBy(100)
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage(File(outDir, "$name.png").path)
    }
}
