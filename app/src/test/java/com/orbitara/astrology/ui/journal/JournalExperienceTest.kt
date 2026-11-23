package com.orbitara.astrology.ui.journal

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.JournalManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class JournalExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 22)
    private val cache = JournalManager::class.java.getDeclaredField("cachedPrefs").apply { isAccessible = true }
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val sample = listOf(
        JournalEntry("first", LocalDateTime.of(2026, 10, 22, 20, 14),
            "Today I took the long way home. No headphones, no hurry. Just me, the evening air, and the feeling that maybe I'm doing better than I think.",
            CosmicMood.CALM, "Where did you feel most like yourself today?"),
        JournalEntry("second", LocalDateTime.of(2026, 10, 21, 19, 32),
            "Mum called just to ask if I'd eaten. Such a small thing, being remembered. I want to remember that feeling, too.",
            CosmicMood.RADIANT, "What ordinary moment would you love to keep?"),
    )

    @Before fun storage() {
        val prefs = context.getSharedPreferences("journal_experience_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        cache.set(JournalManager, prefs)
    }
    @After fun cleanup() { cache.set(JournalManager, null) }

    @Composable private fun Themed(dark: Boolean = true, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) { MaterialTheme(typography = CosmicTypography, content = content) }
    }

    @Composable private fun Home(entries: List<JournalEntry> = sample, onRead: (JournalEntry) -> Unit = {}) {
        var theme by remember { mutableStateOf(JournalTheme.YOUR_DAY) }
        var offset by remember { mutableIntStateOf(0) }
        JournalHomeContent(entries, today, theme, JournalPrompts.forTheme(theme, today, offset), hasDraft = false,
            onTheme = { theme = it; offset = 0 }, onAnotherPrompt = { offset++ }, onWrite = {},
            onRead = { entry, _ -> onRead(entry) }, onOptions = { _, _ -> }, onShare = {}, onRetry = {})
    }

    @Test fun anotherQuestionChangesTheWritingInvitation() {
        compose.setContent { Themed { Home() } }
        compose.onNodeWithText(JournalPrompts.forTheme(JournalTheme.YOUR_DAY, today)).assertExists()
        compose.onNodeWithText("Another question").performClick()
        compose.onNodeWithText(JournalPrompts.forTheme(JournalTheme.YOUR_DAY, today, 1)).assertExists()
    }

    @Test fun selectingAThemeOpensItsOwnQuestions() {
        compose.setContent { Themed { Home() } }
        compose.onNodeWithText("Relationships").performScrollTo().performClick()
        compose.onNodeWithText(JournalPrompts.forTheme(JournalTheme.CONNECTION, today)).assertExists()
        compose.onNodeWithText("Another question").performScrollTo().performClick()
        compose.onNodeWithText(JournalPrompts.forTheme(JournalTheme.CONNECTION, today, 1)).assertExists()
    }

    @Test fun spotlightSwipesBetweenEntriesAndOpensTheSelectedMoment() {
        var readId: String? = null
        compose.setContent { Themed { Home(onRead = { readId = it.id }) } }
        compose.onNodeWithText("Spotlight").performScrollTo().assertExists()
        compose.onAllNodesWithText("Read this moment").onFirst().performScrollTo().performClick()
        assertEquals("first", readId)
        compose.onNodeWithText(sample.first().content).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText(sample[1].content).assertExists().performClick()
        assertEquals("second", readId)
    }

    @Test fun closingTheWriterKeepsWordsMoodAndPromptInThePrivateDraft() {
        var closed = false
        compose.setContent { Themed {
            JournalComposer(null, null, "What stayed with you today?", onClose = { closed = true }, onSave = { _, _, _ -> error("Should not save an entry") })
        } }
        compose.onNodeWithContentDescription("Your journal entry").performTextInput("A small thought I want to return to.")
        compose.onNodeWithText("Calm").performClick()
        compose.onNodeWithContentDescription("Keep draft and close").performClick()
        compose.waitUntil(5_000) { closed }
        val draft = JournalManager.getDraft(context)
        assertEquals("A small thought I want to return to.", draft?.content)
        assertEquals("CALM", draft?.moodName)
        assertEquals("What stayed with you today?", draft?.prompt)
    }

    @Test fun writerResumesTheDraftInsteadOfReplacingItWithANewPrompt() {
        val draft = JournalManager.Draft("My unfinished thought", "LOW", "My original prompt")
        compose.setContent { Themed { JournalComposer(null, draft, "A different prompt", onClose = {}, onSave = { _, _, _ -> }) } }
        compose.onNodeWithText("My unfinished thought").assertExists()
        compose.onNodeWithText("My original prompt").assertExists()
        compose.onNodeWithText("A different prompt").assertDoesNotExist()
    }

    @Test fun readerKeepsTheEntireLongEntryAvailable() {
        val long = sample.first().copy(content = (1..18).joinToString("\n\n") { "Paragraph $it. I am making space to notice my life." })
        compose.setContent { Themed { JournalReaderPage(long, justSaved = false, modifier = Modifier.fillMaxSize()) } }
        compose.onNodeWithText(long.content).assertExists()
        compose.onNodeWithText(long.content).performTouchInput { swipeUp() }
        compose.onNodeWithText(long.content).assertExists()
    }

    private fun output(name: String) = File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "$name.png").path

    @Test fun renderHomeDark() = captureRoboImage(output("journal_redesign_dark")) { Themed { Home() } }
    @Test fun renderHomeLight() = captureRoboImage(output("journal_redesign_light")) { Themed(false) { Home() } }
    @Test fun renderEmpty() = captureRoboImage(output("journal_redesign_empty")) { Themed { Home(emptyList()) } }
    @Test fun renderSpotlight() = captureRoboImage(output("journal_redesign_spotlight")) {
        Themed { Box(Modifier.fillMaxSize()) { JournalReaderPage(sample.first(), justSaved = true, modifier = Modifier.fillMaxSize()) } }
    }
}
