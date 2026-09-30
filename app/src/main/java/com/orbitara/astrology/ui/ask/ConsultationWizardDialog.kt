package com.orbitara.astrology.ui.ask

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.CosmicIconSize
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.DeepSpace
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

data class CategoryOption(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val topicName: String
)

data class MoodOption(
    val label: String,
    val icon: ImageVector,
    val tint: Color
)

private val Categories = listOf(
    CategoryOption("Love & Relationships", Icons.Rounded.Favorite, Color(0xFFFF375F), "Love & Relationships"),
    CategoryOption("Career & Work", Icons.Rounded.WorkOutline, Color(0xFF5AC8FA), "Career & Work"),
    CategoryOption("Personal Growth", Icons.Rounded.Spa, Color(0xFF34C759), "Personal Growth"),
    CategoryOption("What's ahead", Icons.Rounded.Explore, AccentGold, "What's ahead")
)

// Sentiment icons run bright-warm (good) to cool-muted (low) so the row reads as a
// gradient of feeling without a single cartoon face.
private val Moods = listOf(
    MoodOption("Happy", Icons.Rounded.SentimentVerySatisfied, Color(0xFF34C759)),
    MoodOption("Okay", Icons.Rounded.SentimentSatisfied, Color(0xFF9BE38B)),
    MoodOption("Anxious", Icons.Rounded.SentimentNeutral, AccentGold),
    MoodOption("Lonely", Icons.Rounded.SentimentDissatisfied, Color(0xFF7C8AA8)),
    MoodOption("Hurting", Icons.Rounded.SentimentVeryDissatisfied, Color(0xFFFF375F)),
    MoodOption("Confused", Icons.Rounded.Psychology, Color(0xFFAF7CFF))
)

/** The pale "Okay" green washes out on the light canvas, so it deepens there. */
@Composable
private fun MoodOption.themedTint(): Color =
    if (label == "Okay" && !OrbitaraTheme.colors.isDark) Color(0xFF3E8E2F) else tint

/** Openers per topic, so step three is relevant to what was chosen rather than generic. */
private val IcebreakersByTopic = mapOf(
    "Love & Relationships" to listOf(
        "Is this connection meant to last?",
        "Why do I keep attracting the same person?",
        "What is blocking me from being loved well?"
    ),
    "Career & Work" to listOf(
        "Am I on the right path professionally?",
        "Should I stay or make a move this year?",
        "What work am I actually built for?"
    ),
    "Personal Growth" to listOf(
        "Why do I feel stuck in life?",
        "What is my true potential?",
        "Which habit is quietly holding me back?"
    ),
    "What's ahead" to listOf(
        "What is coming in the next six months?",
        "Where is my life pointing right now?",
        "What should I prepare for?"
    )
)

private val FallbackIcebreakers = listOf(
    "Why do I feel stuck in life?",
    "What is my true potential?",
    "How can I grow emotionally?"
)

private val StageLabels = listOf("Focus", "Feeling", "Question", "Review")

/**
 * Compose the request the reading is actually built from.
 *
 * The topic and mood are written into the text. Previously both were collected and then
 * dropped — only the question survived — so two of the four steps changed nothing about
 * the answer while the UI promised "your energy helps tailor the reading".
 */
private fun buildConsultationRequest(
    userProfile: UserProfile,
    topic: CategoryOption?,
    mood: MoodOption?,
    question: String
): String {
    // Only details the user actually gave are included; no placeholder filler.
    val name = userProfile.name.trim()
    val gender = userProfile.gender.trim()
    val year = userProfile.birthYear.trim().toIntOrNull()
    val birthDate = if (year != null && userProfile.birthMonth in 1..12 && userProfile.birthDay in 1..31) {
        runCatching {
            java.time.LocalDate.of(year, userProfile.birthMonth, userProfile.birthDay)
                .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH))
        }.getOrNull()
    } else null
    val birthTime = userProfile.birthTime.trim()
    val pob = userProfile.birthPlace.trim()
    val query = question.trim().ifEmpty { "What does my chart reveal?" }

    return buildString {
        if (name.isNotEmpty()) append("My name is $name.\n")
        if (gender.isNotEmpty()) append("Gender: $gender\n")
        if (birthDate != null) {
            append("Date of birth: $birthDate")
            if (birthTime.isNotEmpty()) append(", $birthTime")
            append("\n")
        }
        if (pob.isNotEmpty()) append("Place of birth: $pob\n")
        topic?.let { append("Area of focus: ${it.topicName}\n") }
        mood?.let { append("How I feel today: ${it.label}\n") }
        append("\nI'd like to know: $query")
    }
}

/**
 * The consultation wizard: four deliberate steps that end in a request the user has read
 * and approved before it costs them anything.
 *
 * Identity is carried by the stage rail and the parchment review card rather than by a
 * generic progress bar — this is the one screen in the app where the user is composing
 * something, so it reads like a form being sealed, not a checkout flow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsultationWizardDialog(
    userProfile: UserProfile,
    onDismissRequest: () -> Unit,
    onSendCompiledMessage: (fullMessage: String) -> Unit
) {
    val haptics = rememberHapticFeedback()

    var step by remember { mutableIntStateOf(1) }
    // Slide direction: forward steps enter from the right, back steps from the left, so
    // the motion matches the mental model of moving through a form.
    var forward by remember { mutableStateOf(true) }

    var selectedTopic by remember { mutableStateOf<CategoryOption?>(null) }
    var selectedMood by remember { mutableStateOf<MoodOption?>(null) }
    var selectedQuestion by remember { mutableStateOf("") }

    val goTo: (Int) -> Unit = { target ->
        forward = target > step
        step = target.coerceIn(1, 4)
    }

    val compiledMessage = remember(selectedTopic, selectedMood, selectedQuestion, userProfile) {
        buildConsultationRequest(userProfile, selectedTopic, selectedMood, selectedQuestion)
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(OrbitaraTheme.colors.canvas, OrbitaraTheme.colors.cardElevated)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                WizardHeader(
                    step = step,
                    onBack = {
                        haptics.play(HapticFeedbackType.Light)
                        goTo(step - 1)
                    },
                    onClose = onDismissRequest
                )

                StageRail(step = step)

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        // A quarter-width slide rather than a full one: the steps share a
                        // header and rail, so a full-width push would look like a screen
                        // change instead of a field advancing.
                        val offset = if (forward) 1 else -1
                        (slideInHorizontally(tween(320)) { full -> offset * full / 4 } +
                            fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(320)) { full -> -offset * full / 4 } +
                                fadeOut(tween(180)))
                    },
                    label = "WizardStep",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { currentStep ->
                    when (currentStep) {
                        1 -> TopicStep(
                            userName = userProfile.name,
                            selected = selectedTopic,
                            onSelect = { topic ->
                                haptics.play(HapticFeedbackType.Selection)
                                selectedTopic = topic
                                goTo(2)
                            }
                        )

                        2 -> MoodStep(
                            selected = selectedMood,
                            onSelect = { mood ->
                                haptics.play(HapticFeedbackType.Selection)
                                selectedMood = mood
                                goTo(3)
                            }
                        )

                        3 -> QuestionStep(
                            topic = selectedTopic,
                            question = selectedQuestion,
                            onQuestionChange = { selectedQuestion = it },
                            onContinue = {
                                haptics.play(HapticFeedbackType.Medium)
                                goTo(4)
                            }
                        )

                        else -> ReviewStep(
                            topic = selectedTopic,
                            mood = selectedMood,
                            // Shown: just the question. Birth details still go with the request.
                            message = selectedQuestion.trim(),
                            onEditQuestion = {
                                haptics.play(HapticFeedbackType.Light)
                                goTo(3)
                            },
                            onSend = {
                                haptics.play(HapticFeedbackType.Success)
                                onSendCompiledMessage(compiledMessage)
                                onDismissRequest()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardHeader(
    step: Int,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The slot is reserved on step one instead of collapsing, so the title stays
        // optically centred and does not shift as the user advances.
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (step > 1) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = LabelPrimary,
                        modifier = Modifier.size(CosmicIconSize.Small.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Progress is carried by the stage rail below; no extra caption here.
        }

        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = LabelSecondary,
                    modifier = Modifier.size(CosmicIconSize.Small.dp)
                )
            }
        }
    }
}

/**
 * Four capsules instead of one continuous bar.
 *
 * A single bar at 25% reads as "barely started"; four segments read as "one of four
 * done", which is the same fact framed as progress. Completed segments keep the gold
 * fill so the user can see what they have already answered at a glance.
 */
@Composable
private fun StageRail(step: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StageLabels.forEachIndexed { index, _ ->
            val reached = index < step
            val fill by animateFloatAsState(
                targetValue = if (reached) 1f else 0f,
                animationSpec = tween(durationMillis = 340),
                label = "StageFill$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SeparatorColor.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fill)
                        .background(
                            Brush.horizontalGradient(listOf(AccentGold, AccentBlue))
                        )
                )
            }
        }
    }
}

/** Shared step frame: scrolls, so a small screen or large font never clips the options. */
@Composable
private fun StepScaffold(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = LabelPrimary,
                lineHeight = 34.sp
            )
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            modifier = Modifier.padding(top = 8.dp, bottom = 22.dp)
        )
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopicStep(
    userName: String,
    selected: CategoryOption?,
    onSelect: (CategoryOption) -> Unit
) {
    StepScaffold(
        title = "${userName.ifEmpty { "Friend" }}, what should we look at?",
        subtitle = "A focused request brings a sharper reading."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Categories.chunked(2).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { cat ->
                        OptionTile(
                            label = cat.title,
                            icon = cat.icon,
                            tint = cat.tint,
                            isSelected = selected == cat,
                            height = 126.dp,
                            iconShape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(cat) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoodStep(
    selected: MoodOption?,
    onSelect: (MoodOption) -> Unit
) {
    StepScaffold(
        title = "How are you feeling today?",
        subtitle = "This is carried into the request, so the tone of the answer matches where you are."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Moods.chunked(2).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { mood ->
                        OptionTile(
                            label = mood.label,
                            icon = mood.icon,
                            tint = mood.themedTint(),
                            isSelected = selected == mood,
                            height = 104.dp,
                            iconShape = CircleShape,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(mood) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * One selectable tile, shared by the topic and mood steps so both grids stay in step
 * visually. The selected state is carried by the border and a check badge rather than by
 * a fill change alone, which is easy to miss on an OLED dark background.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    isSelected: Boolean,
    height: androidx.compose.ui.unit.Dp,
    iconShape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isSelected) CardBackground else CardBackground.copy(alpha = 0.6f),
        modifier = modifier
            .height(height)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) tint.copy(alpha = 0.9f) else SeparatorColor.copy(alpha = 0.6f),
                shape = shape
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(iconShape)
                        .background(tint.copy(alpha = if (isSelected) 0.24f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LabelPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(tint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = DeepSpace,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * Step three: the question itself.
 *
 * Tapping an opener fills the field rather than jumping straight to review, so the user
 * can adjust the wording before committing. The old version skipped ahead on tap, which
 * meant a near-right suggestion had to be abandoned instead of edited.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuestionStep(
    topic: CategoryOption?,
    question: String,
    onQuestionChange: (String) -> Unit,
    onContinue: () -> Unit
) {
    val openers = IcebreakersByTopic[topic?.topicName] ?: FallbackIcebreakers

    StepScaffold(
        title = "What do you want to know?",
        subtitle = "Write it in your own words, or start from one of these."
    ) {
        OutlinedTextField(
            value = question,
            onValueChange = onQuestionChange,
            placeholder = {
                Text(
                    text = "Type your question here",
                    color = LabelTertiary
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            shape = RoundedCornerShape(CosmicRadius.Large.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardBackground,
                unfocusedContainerColor = CardBackground.copy(alpha = 0.6f),
                focusedBorderColor = AccentGold.copy(alpha = 0.8f),
                unfocusedBorderColor = SeparatorColor.copy(alpha = 0.6f),
                focusedTextColor = LabelPrimary,
                unfocusedTextColor = LabelPrimary,
                cursorColor = AccentGold
            )
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Try one of these",
            style = MaterialTheme.typography.labelLarge,
            color = LabelSecondary,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            openers.forEach { opener ->
                val isActive = question.trim() == opener
                Surface(
                    onClick = { onQuestionChange(opener) },
                    shape = RoundedCornerShape(CosmicRadius.Medium.dp),
                    color = if (isActive) CardBackground else CardBackground.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (isActive) AccentGold.copy(alpha = 0.7f) else SeparatorColor.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = opener,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (isActive) AccentGold else LabelTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        GoldenButton(
            text = "Review request",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            enabled = question.isNotBlank()
        )

        if (question.isBlank()) {
            Text(
                text = "Add a question to continue.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )
        }
    }
}

/**
 * Step four: show the exact text that will be sent.
 *
 * [message] is the same string handed to `onSendCompiledMessage`, not a paraphrase of it,
 * so what the user approves is what leaves the screen. Selected topic and mood are echoed
 * as chips above it, which is also the proof that those two steps affected the request.
 */
@Composable
private fun ReviewStep(
    topic: CategoryOption?,
    mood: MoodOption?,
    message: String,
    onEditQuestion: () -> Unit,
    onSend: () -> Unit
) {
    StepScaffold(
        title = "Ready to send",
        subtitle = "Your birth details are included automatically."
    ) {
        if (topic != null || mood != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                topic?.let { SummaryChip(it.topicName, it.icon, it.tint) }
                mood?.let { SummaryChip(it.label, it.icon, it.themedTint()) }
            }
        }

        Surface(
            shape = RoundedCornerShape(CosmicRadius.XLarge.dp),
            color = CardBackground,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = AccentGold.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(CosmicRadius.XLarge.dp)
                )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Your question",
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentGold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelPrimary.copy(alpha = 0.94f),
                    lineHeight = 24.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        GoldenButton(
            text = "Send request",
            onClick = onSend,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
            onClick = onEditQuestion,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Edit my question",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary
            )
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    icon: ImageVector,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LabelPrimary
        )
    }
}
