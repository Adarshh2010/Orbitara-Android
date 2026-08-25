package com.orbitara.astrology.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.theme.LabelPrimary
import kotlinx.coroutines.delay

@Composable
fun TypewriterText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    color: Color = LabelPrimary,
    charDelayMs: Long = 10L,
    onCompleted: () -> Unit = {},
) {
    var textToDisplay by remember { mutableStateOf("") }
    val view = LocalView.current

    LaunchedEffect(text) {
        textToDisplay = ""
        val tokens = text.split(Regex("(?<=\\s)|(?=\\s)"))
        for (i in tokens.indices) {
            textToDisplay += tokens[i]
            if (tokens[i].isNotBlank() && i % 6 == 0) {
                try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) {}
            }
            if (tokens[i].isNotBlank()) {
                delay(charDelayMs * 2) // smooth word-by-word reveal
            }
        }
        onCompleted()
    }

    Text(
        text = textToDisplay,
        style = style,
        color = color,
        modifier = modifier
    )
}
