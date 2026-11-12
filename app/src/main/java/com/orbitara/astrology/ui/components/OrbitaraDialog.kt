package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * A dialog action displayed in the iOS-style stacked button area.
 *
 * [role] controls the visual weight:
 * - [ActionRole.Default] renders in the palette's accent gold, SemiBold.
 * - [ActionRole.Cancel] renders in secondary text, Normal weight.
 * - [ActionRole.Destructive] renders in destructive red, SemiBold.
 */
@Immutable
data class OrbitaraDialogAction(
    val label: String,
    val role: ActionRole = ActionRole.Default,
    val enabled: Boolean = true,
    val loading: Boolean = false,
    val onClick: () -> Unit,
)

enum class ActionRole { Default, Cancel, Destructive }

/**
 * Orbitara's iOS-inspired dialog.
 *
 * A centred, 14 dp radius translucent card with a serif or semibold title, muted body text,
 * and stacked full-width text actions separated by hairline dividers. No Material chrome,
 * no raised buttons, no icons.
 *
 * The dialog is theme-adaptive: it reads surface and text colours from [OrbitaraTheme.colors].
 *
 * @param title          The dialog headline, rendered in serif.
 * @param message        Optional body text, rendered in sans secondary.
 * @param content        Optional custom content below the message (e.g. text fields, lists).
 * @param actions        Stacked from top to bottom. Typically the primary action first, cancel last.
 * @param onDismissRequest Invoked when the user taps outside or presses back.
 * @param dismissOnOutsideTouch Whether tapping outside dismisses the dialog.
 */
@Composable
fun OrbitaraDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    actions: List<OrbitaraDialogAction>,
    dismissOnOutsideTouch: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val p = OrbitaraTheme.colors
    val surface = if (p.isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val hairline = if (p.isDark) Color(0xFF38383A) else Color(0xFFD1D1D6)
    val textPrimary = p.textPrimary
    val textSecondary = p.textSecondary

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnClickOutside = dismissOnOutsideTouch,
            usePlatformDefaultWidth = false,
        )
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(surface),
        ) {
            // ── Header: title + message + optional content ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = textPrimary,
                    textAlign = TextAlign.Center,
                )

                if (message != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            letterSpacing = (-0.08).sp,
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                if (content != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }

            // ── Actions ──
            actions.forEach { action ->
                // Hairline divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(hairline),
                )
                DialogActionRow(
                    action = action,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                )
            }
        }
    }
}

/**
 * Variant with two side-by-side actions (iOS "alert with two buttons").
 */
@Composable
fun OrbitaraDialogInline(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    primaryAction: OrbitaraDialogAction,
    secondaryAction: OrbitaraDialogAction,
    dismissOnOutsideTouch: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val p = OrbitaraTheme.colors
    val surface = if (p.isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val hairline = if (p.isDark) Color(0xFF38383A) else Color(0xFFD1D1D6)
    val textPrimary = p.textPrimary
    val textSecondary = p.textSecondary

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnClickOutside = dismissOnOutsideTouch,
            usePlatformDefaultWidth = false,
        )
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(surface),
        ) {
            // ── Header ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = textPrimary,
                    textAlign = TextAlign.Center,
                )

                if (message != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            letterSpacing = (-0.08).sp,
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                if (content != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }

            // ── Horizontal hairline ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(hairline),
            )

            // ── Side-by-side actions ──
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 44.dp),
            ) {
                DialogActionCell(
                    action = secondaryAction,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(hairline),
                )
                DialogActionCell(
                    action = primaryAction,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}


// ── Internals ──

@Composable
private fun DialogActionRow(
    action: OrbitaraDialogAction,
    textPrimary: Color,
    textSecondary: Color,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "action_scale",
    )

    val actionColor = when (action.role) {
        ActionRole.Default -> AccentGold
        ActionRole.Cancel -> textSecondary
        ActionRole.Destructive -> DestructiveRed
    }
    val actionWeight = when (action.role) {
        ActionRole.Cancel -> FontWeight.Normal
        else -> FontWeight.SemiBold
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = action.enabled && !action.loading,
                onClick = action.onClick,
            )
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (action.loading) {
            com.orbitara.astrology.ui.components.ActivityIndicator(
                modifier = Modifier.height(16.dp).width(16.dp),
                color = actionColor,
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = action.label,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = actionWeight,
                    fontSize = 17.sp,
                    letterSpacing = (-0.2).sp,
                ),
                color = if (action.enabled) actionColor else actionColor.copy(alpha = 0.38f),
            )
        }
    }
}

@Composable
private fun DialogActionCell(
    action: OrbitaraDialogAction,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "cell_action_scale",
    )

    val actionColor = when (action.role) {
        ActionRole.Default -> AccentGold
        ActionRole.Cancel -> textSecondary
        ActionRole.Destructive -> DestructiveRed
    }
    val actionWeight = when (action.role) {
        ActionRole.Cancel -> FontWeight.Normal
        else -> FontWeight.SemiBold
    }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = action.enabled && !action.loading,
                onClick = action.onClick,
            )
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (action.loading) {
            com.orbitara.astrology.ui.components.ActivityIndicator(
                modifier = Modifier.height(16.dp).width(16.dp),
                color = actionColor,
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = action.label,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = actionWeight,
                    fontSize = 17.sp,
                    letterSpacing = (-0.2).sp,
                ),
                color = if (action.enabled) actionColor else actionColor.copy(alpha = 0.38f),
            )
        }
    }
}
