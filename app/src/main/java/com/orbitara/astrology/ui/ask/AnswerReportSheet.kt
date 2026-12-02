package com.orbitara.astrology.ui.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnswerReports
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch
import com.orbitara.astrology.ui.components.sheetMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

/**
 * "Report this answer": a quiet sheet with four reasons and an optional note. The answer goes
 * with the report so it can be reviewed; nothing is shown publicly and nothing changes for the
 * reader except a thank-you.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnswerReportSheet(
    answer: String,
    question: String,
    messageId: String,
    onDismiss: () -> Unit,
) {
    val colors = OrbitaraTheme.colors
    val a = rememberAskPalette()
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    var reason by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf("idle") } // idle, sending, sent, failed

    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
        scrimColor = colors.canvas.copy(alpha = if (colors.isDark) 0.72f else 0.48f),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sheetMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state == "sent") "Thank you" else "Report this answer",
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 30.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            if (state == "sent") {
                Text(
                    "We read every report and use it to make the readings better.",
                    style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(20.dp))
                ReportButton("Done", enabled = true, onClick = onDismiss)
                return@Column
            }
            Text(
                "What was wrong with it?",
                style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnswerReports.Reason.entries.forEach { r ->
                    val chosen = reason == r.key
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(if (chosen) 1.2.dp else 0.8.dp, if (chosen) a.gold else a.hairline, RoundedCornerShape(14.dp))
                            .selectable(selected = chosen, role = Role.RadioButton, onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                reason = r.key
                            })
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.label, style = AskSans.copy(fontSize = 15.sp), color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Box(
                            Modifier.size(18.dp).clip(CircleShape)
                                .border(1.2.dp, if (chosen) a.gold else a.hairline, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (chosen) Box(Modifier.size(9.dp).clip(CircleShape).background(a.gold))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(0.8.dp, a.hairline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
            ) {
                if (note.isEmpty()) {
                    Text("Anything else we should know? (optional)", style = AskSans.copy(fontSize = 15.sp), color = colors.textMuted)
                }
                BasicTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    textStyle = AskSans.copy(fontSize = 15.sp, lineHeight = 21.sp, color = colors.textPrimary),
                    cursorBrush = SolidColor(a.gold),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state == "failed") {
                Spacer(Modifier.height(10.dp))
                Text(
                    "That didn't send. Check your connection and try again.",
                    style = AskSans.copy(fontSize = 13.sp),
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(18.dp))
            val picked = AnswerReports.Reason.entries.firstOrNull { it.key == reason }
            ReportButton(
                if (state == "sending") "Sending…" else "Send report",
                enabled = picked != null && state != "sending",
                onClick = {
                    val r = picked ?: return@ReportButton
                    state = "sending"
                    scope.launch {
                        val ok = AnswerReports.submit(answer, question, messageId, r, note)
                        state = if (ok) "sent" else "failed"
                        haptic.play(if (ok) HapticFeedbackType.Success else HapticFeedbackType.Warning)
                    }
                },
            )
        }
    }
}

@Composable
private fun ReportButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = OrbitaraTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(50))
            .border(0.8.dp, if (enabled) colors.textPrimary else colors.textMuted, RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Light, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = if (enabled) colors.textPrimary else colors.textMuted,
        )
    }
}
