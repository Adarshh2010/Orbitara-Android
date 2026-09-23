package com.orbitara.astrology.ui.journal

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class JournalEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val date: LocalDateTime = LocalDateTime.now(),
    val content: String,
    val mood: CosmicMood,
    val astrologicalContext: String
)

enum class CosmicMood(val label: String, val color: androidx.compose.ui.graphics.Color) {
    RADIANT("Radiant", SuccessGreen),
    CALM("Calm", AccentBlue),
    ANXIOUS("Anxious", WarningYellow),
    LOW("Low", ErrorRed),
    REFLECTIVE("Reflective", LabelTertiary)
}

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var showNewEntrySheet by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var entries by remember { mutableStateOf(com.orbitara.astrology.data.JournalManager.getEntries(context)) }
    var newEntryText by remember { mutableStateOf("") }
    var editingEntryId by remember { mutableStateOf<String?>(null) }
    var entryToDelete by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }
    var entryActionTarget by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }
    
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(1000)
            isRefreshing = false
        }
    }

    val isDarkJournal = OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkJournal) OrbitaraTheme.colors.canvas else Color.Transparent)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.PEGASUS,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderEnd,
            intensity = 0.9f,
        )
        com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding()
            ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Medium.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppleLargeTitle(
                    title = "Journal",
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SystemDarkElevated)
                        .border(0.5.dp, SeparatorColor, CircleShape)
                        .iosPressable {
                            haptic.play(HapticFeedbackType.Selection)
                            newEntryText = ""
                            editingEntryId = null
                            showNewEntrySheet = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Entry",
                        tint = AccentIvory,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Starter prompts, not an empty state.
            //
            // This was an icon, the heading "Your Cosmic Diary is Empty", and a paragraph
            // instructing the reader to "Record your thoughts, dreams, and astrological
            // synchronicities here." Two problems. It told the user something they already knew —
            // the screen is visibly empty — and then the only thing it offered was a description
            // of the feature, which is the least useful thing to hand someone staring at a blank
            // page. A journal's hard part is never the typing, it is the first sentence.
            //
            // Tapping a prompt opens the composer with that line already in the field, so the
            // first entry starts mid-thought instead of at nothing. That is the Apple Notes model:
            // reduce the cost of starting to a single tap.
            if (entries.isEmpty()) {
                JournalEmptySanctuary(
                    onStartWriting = {
                        haptic.play(HapticFeedbackType.Selection)
                        newEntryText = ""
                        editingEntryId = null
                        showNewEntrySheet = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 100.dp, start = CosmicSpacing.Medium.dp, end = CosmicSpacing.Medium.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = entries,
                        key = { it.id },
                        contentType = { "journal_entry" }
                    ) { entry ->
                        JournalCard(
                            entry = entry,
                            onLongClick = {
                                haptic.play(HapticFeedbackType.Medium)
                                entryActionTarget = entry
                            },
                            onAskAboutEntry = {
                                com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = "Journal Entry Reflection: \"${entry.content}\". What planetary transits are influencing these thoughts and how can I navigate this energy?"
                                com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "Astrology"
                                onNavigateToAsk()
                            }
                        )
                    }
                }
            }
        }
        }

        // New Entry Sheet
        if (showNewEntrySheet) {
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { showNewEntrySheet = false },
                containerColor = SystemDarkElevated,
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text("What's on your mind?", style = MaterialTheme.typography.headlineSmall, color = LabelPrimary, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = newEntryText,
                        onValueChange = { newEntryText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        placeholder = { Text("Start writing — anything counts.", color = LabelTertiary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SystemDarkBackground,
                            unfocusedContainerColor = SystemDarkBackground,
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = SystemDarkSecondary,
                            focusedTextColor = LabelPrimary,
                            unfocusedTextColor = LabelPrimary
                        ),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = {
                            if (newEntryText.isNotBlank()) {
                                val idToEdit = editingEntryId
                                if (idToEdit != null) {
                                    com.orbitara.astrology.data.JournalManager.deleteEntry(context, idToEdit)
                                    val updatedEntry = JournalEntry(
                                        id = idToEdit, // Keep original ID (which is the creation timestamp)
                                        content = newEntryText,
                                        mood = CosmicMood.REFLECTIVE,
                                        astrologicalContext = "Edited."
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, updatedEntry)
                                } else {
                                    val newEntry = JournalEntry(
                                        content = newEntryText,
                                        mood = CosmicMood.REFLECTIVE,
                                        astrologicalContext = "Your personal cosmic alignment."
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, newEntry)
                                }
                                entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                                newEntryText = ""
                                editingEntryId = null
                                showNewEntrySheet = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                    ) {
                        Text(if (editingEntryId != null) "Save" else "Keep this one", color = SystemBlack, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }

        val targetToDelete = entryToDelete
        if (targetToDelete != null) {
            IosAlertDialog(
                title = "Delete Entry?",
                message = "Are you sure you want to delete this journal entry? This action cannot be undone.",
                confirmText = "Delete",
                isDestructive = true,
                onConfirm = {
                    haptic.play(HapticFeedbackType.Medium)
                    com.orbitara.astrology.data.JournalManager.deleteEntry(context, targetToDelete.id)
                    entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                    entryToDelete = null
                },
                onDismissRequest = { entryToDelete = null }
            )
        }

        val actionTarget = entryActionTarget
        if (actionTarget != null) {
            IosActionSheet(
                title = "Journal Entry Options",
                actions = listOf(
                    IosActionItem(
                        title = "Edit Entry",
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            newEntryText = actionTarget.content
                            editingEntryId = actionTarget.id
                            showNewEntrySheet = true
                            entryActionTarget = null
                        }
                    ),
                    IosActionItem(
                        title = "Delete Entry",
                        icon = Icons.Rounded.Delete,
                        isDestructive = true,
                        onClick = {
                            entryToDelete = actionTarget
                            entryActionTarget = null
                        }
                    )
                ),
                onDismissRequest = { entryActionTarget = null }
            )
        }
    }
}

@Composable
private fun JournalCard(
    entry: JournalEntry, 
    onLongClick: () -> Unit = {},
    onAskAboutEntry: () -> Unit = {}
) {
    LiquidGlassCard(
        modifier = Modifier.pointerInput(Unit) {
            detectTapGestures(
                onLongPress = { onLongClick() }
            )
        }
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a")),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary
                )
                IconButton(
                    onClick = { onLongClick() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = LabelSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyLarge,
                color = LabelPrimary,
                lineHeight = 22.sp
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            // Ask Cosmic Guide About This Entry Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .cosmicPressable { onAskAboutEntry() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Ask Orbitara Astrologer About This Entry",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = LabelPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Clean, serene empty sanctuary for Journal.
 * Replaces cluttered prompt lists with an artistic animated pencil illustration
 * and an intimate, touching invitation.
 */
@Composable
private fun JournalEmptySanctuary(
    onStartWriting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = CosmicSpacing.Large.dp)
            .padding(bottom = 90.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Animated artistic pencil illustration
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { onStartWriting() },
                contentAlignment = Alignment.Center
            ) {
                AnimatedPencilIllustration(modifier = Modifier.size(150.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Touching emotional subheading
            Text(
                text = "Write here about your day, who made you feel special, or the quiet thoughts you hold inside.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                ),
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Minimalist luxury CTA
            Button(
                onClick = onStartWriting,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = SystemBlack
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = SystemBlack,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Begin Writing",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SystemBlack
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedPencilIllustration(
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "pencil_anim")

    // Smooth vertical hover (float)
    val floatY by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pencil_float"
    )

    // Gentle writing tilt swing
    val tiltAngle by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pencil_tilt"
    )

    // Glowing aura breathing
    val auraPulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    // Stardust twinkle alpha
    val sparkleAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_twinkle"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f + floatY

        // 1. Soft glowing background aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentGold.copy(alpha = 0.18f * auraPulse),
                    AccentBlue.copy(alpha = 0.08f * auraPulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(cx, cy)
        )

        // Subtle celestial orbital ring
        drawCircle(
            color = AccentGold.copy(alpha = 0.12f * auraPulse),
            radius = w * 0.38f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx())
        )

        // 2. Pencil drawing rotated at ~38 degrees + tiltAngle
        rotate(degrees = 38f + tiltAngle, pivot = Offset(cx, cy)) {
            val pencilLength = 90.dp.toPx()
            val pencilWidth = 14.dp.toPx()
            val halfWidth = pencilWidth / 2f

            val startY = cy - pencilLength / 2f
            val endY = cy + pencilLength / 2f

            // Upper rounded eraser / crown
            val eraserHeight = 14.dp.toPx()
            val eraserPath = Path().apply {
                moveTo(cx - halfWidth, startY + eraserHeight)
                lineTo(cx - halfWidth, startY + 6.dp.toPx())
                quadraticTo(cx - halfWidth, startY, cx, startY)
                quadraticTo(cx + halfWidth, startY, cx + halfWidth, startY + 6.dp.toPx())
                lineTo(cx + halfWidth, startY + eraserHeight)
                close()
            }
            drawPath(
                path = eraserPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF2D1C9), Color(0xFFE4AEA3)),
                    start = Offset(cx - halfWidth, startY),
                    end = Offset(cx + halfWidth, startY)
                )
            )

            // Gold ferrule / brass metal band
            val ferruleStartY = startY + eraserHeight
            val ferruleHeight = 16.dp.toPx()
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFDF79), AccentGold, Color(0xFFB8860B)),
                    start = Offset(cx - halfWidth, ferruleStartY),
                    end = Offset(cx + halfWidth, ferruleStartY)
                ),
                topLeft = Offset(cx - halfWidth, ferruleStartY),
                size = androidx.compose.ui.geometry.Size(pencilWidth, ferruleHeight)
            )
            // Ferrule fine engraved ring lines
            drawLine(
                color = Color(0x66000000),
                start = Offset(cx - halfWidth, ferruleStartY + ferruleHeight * 0.35f),
                end = Offset(cx + halfWidth, ferruleStartY + ferruleHeight * 0.35f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color(0x66000000),
                start = Offset(cx - halfWidth, ferruleStartY + ferruleHeight * 0.7f),
                end = Offset(cx + halfWidth, ferruleStartY + ferruleHeight * 0.7f),
                strokeWidth = 1.dp.toPx()
            )

            // Pencil Body (Luxury midnight obsidian / warm gold bevel)
            val bodyStartY = ferruleStartY + ferruleHeight
            val coneHeight = 22.dp.toPx()
            val bodyHeight = endY - coneHeight - bodyStartY
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF2C2A3E), Color(0xFF1E1C2B), Color(0xFF151420)),
                    start = Offset(cx - halfWidth, bodyStartY),
                    end = Offset(cx + halfWidth, bodyStartY)
                ),
                topLeft = Offset(cx - halfWidth, bodyStartY),
                size = androidx.compose.ui.geometry.Size(pencilWidth, bodyHeight)
            )
            // Fine golden longitudinal facet stripe
            drawLine(
                color = AccentGold.copy(alpha = 0.5f),
                start = Offset(cx - halfWidth * 0.25f, bodyStartY),
                end = Offset(cx - halfWidth * 0.25f, bodyStartY + bodyHeight),
                strokeWidth = 1.dp.toPx()
            )

            // Sharpened Natural Wood Cone
            val coneStartY = bodyStartY + bodyHeight
            val woodConePath = Path().apply {
                moveTo(cx - halfWidth, coneStartY)
                lineTo(cx + halfWidth, coneStartY)
                lineTo(cx, coneStartY + coneHeight)
                close()
            }
            drawPath(
                path = woodConePath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE2BC8C), Color(0xFFC99F68)),
                    start = Offset(cx - halfWidth, coneStartY),
                    end = Offset(cx + halfWidth, coneStartY)
                )
            )

            // Graphite / Lead Tip
            val leadTipHeight = 7.dp.toPx()
            val leadTipPath = Path().apply {
                val leadTopY = coneStartY + coneHeight - leadTipHeight
                val leadHalfWidth = halfWidth * (leadTipHeight / coneHeight)
                moveTo(cx - leadHalfWidth, leadTopY)
                lineTo(cx + leadHalfWidth, leadTopY)
                lineTo(cx, coneStartY + coneHeight)
                close()
            }
            drawPath(
                path = leadTipPath,
                color = Color(0xFF1A1A1A)
            )

            // Subtle outer outline for crispness
            drawRect(
                color = Color(0x33FFFFFF),
                topLeft = Offset(cx - halfWidth, ferruleStartY),
                size = androidx.compose.ui.geometry.Size(pencilWidth, ferruleHeight + bodyHeight),
                style = Stroke(width = 0.75.dp.toPx())
            )
        }

        // 3. Stardust sparkles floating around the pencil tip
        val tipDistance = 58.dp.toPx()
        val tipAngleRad = Math.toRadians((38.0 + tiltAngle)).toFloat()
        val tipX = cx + Math.sin(tipAngleRad.toDouble()).toFloat() * tipDistance
        val tipY = cy + Math.cos(tipAngleRad.toDouble()).toFloat() * tipDistance

        // Tip golden stardust burst
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AccentGold.copy(alpha = 0.9f * sparkleAlpha), Color.Transparent),
                center = Offset(tipX, tipY),
                radius = 8.dp.toPx()
            ),
            radius = 8.dp.toPx(),
            center = Offset(tipX, tipY)
        )

        // Celestial 4-pointed stars near the tip
        drawSparkleStar(cx = tipX + 16.dp.toPx(), cy = tipY - 10.dp.toPx(), radius = 5.dp.toPx(), alpha = sparkleAlpha)
        drawSparkleStar(cx = tipX - 18.dp.toPx(), cy = tipY + 6.dp.toPx(), radius = 4.dp.toPx(), alpha = 1f - sparkleAlpha * 0.6f)
        drawSparkleStar(cx = tipX + 6.dp.toPx(), cy = tipY + 18.dp.toPx(), radius = 3.dp.toPx(), alpha = sparkleAlpha * 0.8f)
    }
}

private fun DrawScope.drawSparkleStar(cx: Float, cy: Float, radius: Float, alpha: Float) {
    val starColor = AccentGold.copy(alpha = alpha.coerceIn(0f, 1f))
    val starPath = Path().apply {
        moveTo(cx, cy - radius)
        quadraticTo(cx, cy, cx + radius, cy)
        quadraticTo(cx, cy, cx, cy + radius)
        quadraticTo(cx, cy, cx - radius, cy)
        quadraticTo(cx, cy, cx, cy - radius)
        close()
    }
    drawPath(path = starPath, color = starColor)
}
