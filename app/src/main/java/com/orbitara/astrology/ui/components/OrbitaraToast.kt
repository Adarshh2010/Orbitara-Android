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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentMint
import com.orbitara.astrology.theme.AccentOrange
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
 * Floating Toast Host Composable inspired by Revolut and Headspace iOS styling.
 * Displays at the top of the screen with smooth slide and spring transitions.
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
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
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

@Composable
fun OrbitaraToastCard(
    data: OrbitaraToastData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val (icon, iconTint, iconBg) = when (data.type) {
        OrbitaraToastType.Success -> Triple(
            Icons.Rounded.Check,
            if (isDark) Color(0xFF75D6A0) else Color(0xFF0F5132),
            if (isDark) Color(0xFF16352A) else Color(0xFFD1E7DD)
        )
        OrbitaraToastType.Cosmic -> Triple(
            OrbitaraGlyphs.Orbit,
            AccentGold,
            if (isDark) Color(0xFF332B1A) else Color(0xFFFFF3CD)
        )
        OrbitaraToastType.Info -> Triple(
            Icons.Rounded.Info,
            palette.accentGold,
            palette.accentGold.copy(alpha = 0.15f)
        )
        OrbitaraToastType.Warning -> Triple(
            Icons.Rounded.Warning,
            AccentOrange,
            AccentOrange.copy(alpha = 0.15f)
        )
    }

    val cardBg = if (isDark) Color(0xFF1E212D) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color(0xFF33384C) else Color(0xFFE2E4E9)
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 12.dp, shape = shape, spotColor = Color.Black.copy(alpha = 0.25f))
            .clip(shape)
            .background(cardBg)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Leading Icon with soft circle container
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Title and optional subtitle
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = data.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                fontSize = 14.sp
            )
            if (!data.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Trailing close button
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss toast",
                tint = palette.textQuaternary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
