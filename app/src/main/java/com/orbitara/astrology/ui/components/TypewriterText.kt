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
    charDelayMs: Long = 15L,
    onCompleted: () -> Unit = {},
) {
    var textToDisplay by remember { mutableStateOf("") }
    val view = LocalView.current

    LaunchedEffect(text) {
        textToDisplay = ""
        val words = text.split(" ")
        for (i in words.indices) {
            textToDisplay += (if (i > 0) " " else "") + words[i]
            
            // Subtly trigger haptics every 4th word to prevent main thread congestion
            if (i % 4 == 0) {
                try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (e: Exception) {}
            }
            
            delay(charDelayMs * 3) // delay between words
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
