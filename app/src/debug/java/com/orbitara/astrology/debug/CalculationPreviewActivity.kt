package com.orbitara.astrology.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.theme.CosmicPathTheme
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.onboarding.CosmicProfileBuildingScreen

/** Review only: reads the current birth details and never resets onboarding or an account. */
class CalculationPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CosmicPathTheme {
                val profile = remember { UserManager.profileFlow.value ?: UserManager.loadProfile(applicationContext) }
                if (profile != null) {
                    CosmicProfileBuildingScreen(onNext = { finish() }, userName = profile.name,
                        birthDay = profile.birthDay, birthMonth = profile.birthMonth, birthYear = profile.birthYear,
                        birthTime = profile.birthTime, birthPlace = profile.birthPlace, coreFocus = profile.coreFocus)
                } else {
                    Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).systemBarsPadding().padding(24.dp)) {
                        Text("Add your birth details in Profile to see your calculation.", color = OrbitaraTheme.colors.textPrimary)
                        Spacer(Modifier.height(24.dp))
                        TodayPrimaryPill("Back to Orbitara", { finish() })
                    }
                }
            }
        }
    }
}
