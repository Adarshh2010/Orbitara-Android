package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.ask.AskAnswerBeat
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * An Ask reply in the reply shape (Nov 2026): the answer, one or two chart reasons, one practical
 * note, one warm question; then a one-word reply ("No") answered short, building on the thread.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h1400dp-xxhdpi")
class AskReplyShapeRenderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun askReplyShape() {
        val first = "Yes. And more than they let on.\n\nYour Venus in Aquarius, in your 2nd house, loves in a way people don't forget: honest, a little out of reach. Your Moon in Sagittarius sits in the hidden 12th, so what you left behind runs deeper than either of you said.\n\nSaturn is crossing your 4th house, the house of what stays with us, and old bonds come back to mind there, theirs included. What keeps them quiet is pride.\n\nDecide what you want before you answer anything they send.\n\nDo you want that door open again?"
        val reply = "Then let this season close it kindly. Saturn in your 4th favours quiet endings, and your Venus in Aquarius moves on faster once a choice is made. Mute their story for a month rather than blocking them.\n\nWho do you want more time with instead?"
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            ) {
                MaterialTheme(colorScheme = lightColorScheme(), typography = CosmicTypography) {
                    Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).padding(horizontal = 24.dp, vertical = 32.dp)) {
                        val q = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 30.sp)
                        Text("Does my ex still think about me?", style = q, color = OrbitaraTheme.colors.textPrimary)
                        Spacer(Modifier.height(16.dp))
                        AskAnswerBeat("a1", first, typing = false, isFirstBeat = true, onTypingDone = {})
                        Spacer(Modifier.height(28.dp))
                        Text("No", style = q, color = OrbitaraTheme.colors.textPrimary)
                        Spacer(Modifier.height(16.dp))
                        AskAnswerBeat("a2", reply, typing = false, isFirstBeat = true, onTypingDone = {})
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("design_renders/ask_reply_shape.png")
    }
}
