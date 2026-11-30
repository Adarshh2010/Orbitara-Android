package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.ReadingFeedback
import com.orbitara.astrology.ui.main.BottomNavBar
import com.orbitara.astrology.ui.main.MainDestination
import com.orbitara.astrology.ui.onboarding.WelcomeScreen
import com.orbitara.astrology.ui.premium.*
import com.orbitara.astrology.utils.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
class PremiumReadinessTest {
    @get:Rule val compose = createComposeRule()

    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            LocalDensity provides Density(density.density, scale),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }

    @Test fun navigationLabelsRemainReadableAndTappableAtEveryTestedScale() {
        var scale by mutableFloatStateOf(1f)
        var dark by mutableStateOf(false)
        var selected by mutableStateOf(MainDestination.Home)
        compose.setContent { Theme(dark, scale) {
            Box(Modifier.fillMaxSize()) {
                BottomNavBar(selected, { selected = it }, Modifier.align(Alignment.BottomCenter).testTag("dock"))
            }
        } }
        for (size in listOf(1f, 1.5f, 2f)) for (night in listOf(false, true)) {
            compose.runOnIdle { scale = size; dark = night }
            for (item in MainDestination.entries) {
                compose.runOnIdle { selected = item }
                val node = compose.onNodeWithText(item.name, useUnmergedTree = true)
                node.assertIsDisplayed()
                val layouts = mutableListOf<TextLayoutResult>()
                node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertTrue("${item.name} at $size: ${layouts.map { "${it.size} lines=${it.lineCount} width=${it.didOverflowWidth} height=${it.didOverflowHeight}/${it.multiParagraph.height} right=${it.getLineRight(0)} max=${it.multiParagraph.didExceedMaxLines} root=${compose.onRoot().getUnclippedBoundsInRoot()}" }}", layouts.isNotEmpty() && layouts.all { layout ->
                    layout.multiParagraph.height <= layout.size.height + 1f && !layout.multiParagraph.didExceedMaxLines &&
                        (0 until layout.lineCount).all { layout.getLineRight(it) <= layout.size.width + 1f }
                })
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(250))
                node.performClick()
                compose.runOnIdle { assertEquals(item, selected) }
            }
        }
    }

    @Test fun firstBenefitAndAccessibleStartRemainReachableAtDoubleTextSize() {
        var started = false
        compose.setContent { Theme(scale = 2f) { WelcomeScreen(onNext = { started = true }, onLoginClick = {}) } }
        compose.onNodeWithText("Astrology that shows its work.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Slide to begin").performScrollTo().performClick()
        assertTrue(started)
    }

    @Test fun subscriptionFooterIsReadableAndClearAtLargeText() {
        var termsOpened = 0
        compose.setContent { Theme(scale = 2f) {
            ProPaywallContent(
                headline = "For the questions\nyou come back to", subtitle = "Your daily questions and in-app readings",
                benefits = emptyList(), options = ProPlan.entries.map { ProPlanOption(it, "₹1,23,456.78/${it.period}", "") },
                selected = ProPlan.Annual, loaded = true, busy = false, processingLabel = "Confirming purchase",
                entitled = false, message = null, isError = false,
                onSelect = {}, onPurchase = {}, onRetry = {}, onTerms = { termsOpened++ }, onClose = {}, closeEnabled = true,
            )
        } }
        // No "reports are sold separately" line on the paywall (owner rule).
        compose.onAllNodesWithText("Downloadable reports are sold separately.").assertCountEquals(0)
        compose.onNodeWithText("Restore", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Stay on free").assertIsDisplayed()
        compose.onNodeWithText("Terms\u00A0&\u00A0Privacy", substring = true).performScrollTo().assertIsDisplayed().performFirstLinkClick()
        assertEquals(1, termsOpened)
    }

    @Test fun askLimitOffersToContinueTheConversationAndKeepsTheFreeResetVisible() {
        val actions = mutableListOf<String>()
        compose.setContent { Theme {
            com.orbitara.astrology.ui.ask.DailyQuestionDepletedContent(
                countdown = "06:12:44",
                proPrice = null,
                packPrice = null,
                onDismiss = { actions.add("dismiss") },
                onUpgradePro = { actions.add("upgrade") },
                canContinueConversation = true,
            )
        } }
        compose.onNodeWithText("06:12:44").assertIsDisplayed()
        compose.onNodeWithText("Keep this conversation going").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("dismiss", "upgrade"), actions) }
    }

    @Test fun restoredPaywallRendersInBothPalettes() {
        var dark by mutableStateOf(false)
        compose.setContent { Theme(dark = dark) {
            ProPaywallContent(
                headline = "Your whole sky,\nfully open.", subtitle = "Your daily questions and in-app readings",
                benefits = emptyList(), options = listOf(
                    ProPlanOption(ProPlan.Annual, "₹2,999/year", "", saving = 37, perDay = "₹8.22"),
                    ProPlanOption(ProPlan.Monthly, "₹399/month", "", perDay = "₹13.30"),
                    ProPlanOption(ProPlan.Weekly, "₹149/week", "", perDay = "₹21.29")),
                selected = ProPlan.Annual, loaded = true, busy = false, processingLabel = "Opening checkout…",
                entitled = false, message = null, isError = false,
                onSelect = {}, onPurchase = {}, onRetry = {}, onTerms = {}, onClose = {}, closeEnabled = true,
                firstName = "Asha", signName = "Pisces",
            )
        } }
        for (night in listOf(false, true)) {
            compose.runOnIdle { dark = night }
            compose.onNodeWithText("Your whole sky,\nfully open.").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureRoboImage("design_renders/restored_paywall_${if (night) "night" else "day"}_top.png")
            compose.onNodeWithText("Cancel anytime.").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureRoboImage("design_renders/restored_paywall_${if (night) "night" else "day"}_bottom.png")
        }
    }

    @Test fun feedbackIsOptionalAndNotSentAgainAfterRestoringTheScreen() {
        var votes = 0
        val state = StateRestorationTester(compose)
        state.setContent { Theme(scale = 2f) {
            ReadingFeedback(AnalyticsManager.ReadingKind.Chart, "synthetic-reading", onFeedback = { votes++ })
        } }
        compose.onNodeWithText("Not this time").performClick()
        state.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Thank you for telling us").assertIsDisplayed()
        compose.onNodeWithText("Yes, it helped").assertDoesNotExist()
        assertEquals(1, votes)
    }

    @Test fun readingInkAndSmallAnnotationsHaveEnoughContrastOnReadingSurfaces() {
        for (palette in listOf(SolarParchmentPalette, CelestialObsidianPalette)) {
            for (background in listOf(palette.canvas, palette.card, palette.cardElevated)) {
                for (ink in listOf(palette.textPrimary, palette.textSecondary, palette.textMuted, palette.accentGold)) {
                    val a = ink.luminance(); val b = background.luminance()
                    val contrast = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
                    assertTrue("Contrast $contrast on $background", contrast >= 4.5f)
                }
            }
        }
    }

    @Test fun paragraphBreathingRoomPreservesEnglishHindiAndCjkContent() {
        for (sentence in listOf(
            "Your question deserves a clear answer. ",
            "आपकी बात सुनने और समझने के लिए समय देना ज़रूरी है। ",
            "自分の気持ちを言葉にして、相手の話にも耳を傾けてください。",
        )) {
            val source = sentence.repeat(24)
            val paragraphs = readingParagraphs(source)
            assertTrue(paragraphs.size > 1)
            assertEquals(source.filterNot(Char::isWhitespace), paragraphs.joinToString("").filterNot(Char::isWhitespace))
        }
        assertEquals(listOf("One paragraph", "Another paragraph"), readingParagraphs("One paragraph\n\nAnother paragraph"))
    }

    @Test fun readingNotesExplainOnlyTheSuppliedEvidenceWhenRequested() {
        compose.setContent { Theme(scale = 1.5f) {
            com.orbitara.astrology.ui.ask.ReadingBasisNote(
                com.orbitara.astrology.viewmodel.ReadingBasis("Your chart",
                    personalised = true,
                    evidence = listOf(com.orbitara.astrology.viewmodel.ReadingEvidence("Mercury in Virgo", "The supplied placement connects with careful communication.")),
                    limitation = "Birth time is unknown; houses are not used."), "synthetic-evidence",
            )
        } }
        compose.onNodeWithText("Mercury in Virgo").assertDoesNotExist()
        compose.onNodeWithText("The astrology behind this").performClick()
        compose.onNodeWithText("Mercury in Virgo").assertIsDisplayed()
        compose.onNodeWithText("Birth time is unknown; houses are not used.").assertIsDisplayed()
        compose.onNodeWithText("Close the reading notes").performClick()
        compose.onNodeWithText("Mercury in Virgo").assertDoesNotExist()
    }

    @Test fun dailyReceiptLineStandsAloneWithoutAReadingNote() {
        compose.setContent { Theme {
            com.orbitara.astrology.ui.home.today.ReceiptLine("Moon in Scorpio brings attention to shared plans")
        } }
        compose.onNodeWithText("Moon in Scorpio brings attention to shared plans").assertIsDisplayed()
        // The ⓘ beside the sign explains the reading; the line itself carries no extra link.
        compose.onNodeWithText("How to read this").assertDoesNotExist()
    }
}
