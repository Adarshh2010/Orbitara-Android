package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentOrange
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Toast Notification Severity Type.
 */
enum class OrbitaraToastType {
    Success,
    Cosmic,
    Info,
    Warning
}

/**
 * Toast Payload.
 */
data class OrbitaraToastData(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val subtitle: String? = null,
    val type: OrbitaraToastType = OrbitaraToastType.Cosmic,
    val durationMs: Long = 3600L
)

/**
 * Singleton Controller for triggering floating toasts anywhere in the app.
 */
object OrbitaraToastController {
    private val _currentToast = MutableStateFlow<OrbitaraToastData?>(null)
    val currentToast: StateFlow<OrbitaraToastData?> = _currentToast.asStateFlow()

    fun show(
        title: String,
        subtitle: String? = null,
        type: OrbitaraToastType = OrbitaraToastType.Cosmic,
        durationMs: Long = 3600L
    ) {
        // A warning is something that went wrong for the reader: no review prompt for a while.
        if (type == OrbitaraToastType.Warning) com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
        _currentToast.value = OrbitaraToastData(
            id = System.currentTimeMillis(),
            title = title,
            subtitle = subtitle,
            type = type,
            durationMs = durationMs
        )
    }

    fun showSuccess(title: String, subtitle: String? = null) {
        show(title, subtitle, OrbitaraToastType.Success)
    }

    fun showCosmic(title: String, subtitle: String? = null) {
        show(title, subtitle, OrbitaraToastType.Cosmic)
    }

    fun showWarning(title: String, subtitle: String? = null) {
        show(title, subtitle, OrbitaraToastType.Warning)
    }

    fun dismiss() {
        _currentToast.value = null
    }
}

/**
 * The toast host: one note at a time at the top of the screen, sliding in without a bounce.
 */
@Composable
fun OrbitaraToastHost(
    modifier: Modifier = Modifier,
    toastData: OrbitaraToastData? = null
) {
    val activeToast = toastData ?: OrbitaraToastController.currentToast.collectAsState().value

    LaunchedEffect(activeToast?.id) {
        if (activeToast != null) {
            delay(activeToast.durationMs)
            OrbitaraToastController.dismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = activeToast != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = spring(stiffness = Spring.StiffnessHigh)
            ) + fadeOut()
        ) {
            if (activeToast != null) {
                OrbitaraToastCard(
                    data = activeToast,
                    onDismiss = { OrbitaraToastController.dismiss() }
                )
            }
        }
    }
}

/**
 * A note in Orbitara's own hand: the raised surface with a hairline edge, the title in the serif,
 * a small gold or amber mark for kind. No coloured icon bubbles, no drop shadow.
 */
@Composable
fun OrbitaraToastCard(
    data: OrbitaraToastData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = OrbitaraTheme.colors
    val mark = when (data.type) {
        OrbitaraToastType.Warning -> AccentOrange
        else -> palette.accentGold
    }
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardElevated)
            .border(0.8.dp, palette.separatorOpaque.copy(alpha = if (palette.isDark) 0.7f else 1f), shape)
            .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(mark)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = data.title,
                style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp),
                color = palette.textPrimary,
            )
            if (!data.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = OrbitaraIcons.Close,
                contentDescription = "Dismiss",
                tint = palette.textMuted,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
