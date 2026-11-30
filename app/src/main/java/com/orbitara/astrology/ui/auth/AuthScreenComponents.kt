package com.orbitara.astrology.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentMint
import com.orbitara.astrology.theme.CardBackgroundElevated
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.theme.SystemDarkGrouped
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.GoogleSignInButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Sign up and log in, set like the rest of Orbitara (Today): the page follows day and night, a
 * small gold eyebrow, the title in the serif, plain underlined fields, one primary action, a quiet
 * "or", then Google. No glass card, no pill, no icons inside fields. iOS: AuthForm.swift.
 */
@Composable
fun PremiumAuthScaffold(
    title: String,
    subtitle: String,
    eyebrow: String,
    primaryActionText: String,
    isLoading: Boolean,
    errorMessage: String?,
    onPrimaryAction: () -> Unit,
    onGoogleAction: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    topInset: Int = 12,
    /** Non-failure feedback, e.g. "reset link sent". Rendered below the error banner. */
    noticeMessage: String? = null,
    /** Lines under Google (the "Log in instead" link, the terms). */
    footer: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    val canvas = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = topInset.dp, bottom = 32.dp),
        ) {
            if (onBack != null) {
                Text(
                    text = "Back",
                    style = com.orbitara.astrology.ui.home.today.TodayBody.copy(fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBack)
                        .padding(vertical = 10.dp, horizontal = 2.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(32.dp))
            }

            Spacer(modifier = Modifier.height(36.dp))

            AuthHero(eyebrow = eyebrow, title = title, subtitle = subtitle, isLoading = isLoading)

            Spacer(modifier = Modifier.height(36.dp))

            content()

            Spacer(modifier = Modifier.height(8.dp))
            AuthErrorBanner(errorMessage = errorMessage)
            AuthNoticeBanner(noticeMessage = noticeMessage)
            Spacer(modifier = Modifier.height(20.dp))

            com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                text = if (isLoading) "One moment…" else primaryActionText,
                enabled = !isLoading,
                onClick = onPrimaryAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            )

            Spacer(modifier = Modifier.height(22.dp))
            AuthDivider()
            Spacer(modifier = Modifier.height(22.dp))

            GoogleSignInButton(
                enabled = !isLoading,
                onClick = onGoogleAction,
            )

            if (footer != null) {
                Spacer(modifier = Modifier.height(26.dp))
                footer()
            }
        }
    }
}

@Composable
private fun AuthHero(
    eyebrow: String,
    title: String,
    subtitle: String,
    isLoading: Boolean,
) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = eyebrow.uppercase(), style = com.orbitara.astrology.theme.OrbitaraEyebrow, color = c.gold)
            if (isLoading) {
                com.orbitara.astrology.ui.components.ActivityIndicator(
                    modifier = Modifier.size(16.dp),
                    color = c.gold,
                    strokeWidth = 2.dp,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 40.sp, lineHeight = 44.sp),
            color = c.ink,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = subtitle,
            style = com.orbitara.astrology.ui.home.today.TodayBody,
            color = c.inkSecondary,
            modifier = Modifier.widthIn(max = 340.dp),
        )
    }
}

/** A quiet text action in gold: "Log in instead", "Forgot password?". */
@Composable
fun AuthTextLink(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Text(
        text = text,
        style = com.orbitara.astrology.ui.home.today.TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        color = if (enabled) c.gold else c.inkMuted,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
    )
}

/**
 * One field: a small label above, the value in body type, a hairline under it that turns gold
 * while the field is in use. [trailingContent] sits at the right end of the line.
 */
@Composable
fun PremiumAuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(text = placeholder, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = c.inkMuted)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = visualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = com.orbitara.astrology.ui.home.today.TodayBody.copy(fontSize = 16.sp, color = c.ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.gold),
                interactionSource = interaction,
                modifier = Modifier.weight(1f).semantics { contentDescription = placeholder },
            )
            if (trailingContent != null) trailingContent()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (focused) 1.dp else 0.7.dp)
                .background(if (focused) c.gold else c.inkMuted.copy(alpha = 0.45f)),
        )
    }
}

/** "Show" / "Hide": a word, not an icon in a bubble. */
@Composable
fun PremiumPasswordToggle(
    passwordVisible: Boolean,
    onToggle: () -> Unit,
) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Text(
        text = if (passwordVisible) "Hide" else "Show",
        style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontWeight = FontWeight.Medium),
        color = c.gold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .semantics { contentDescription = if (passwordVisible) "Hide password" else "Show password" }
            .padding(horizontal = 6.dp, vertical = 10.dp),
    )
}

@Composable
fun PasswordTransformation(passwordVisible: Boolean): VisualTransformation {
    return if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation()
}

@Composable
fun EmailField(
    email: String,
    onEmailChange: (String) -> Unit,
) {
    PremiumAuthTextField(
        value = email,
        onValueChange = onEmailChange,
        placeholder = "Email",
        icon = OrbitaraIcons.Mail,
        keyboardType = KeyboardType.Email,
    )
}

@Composable
fun PasswordField(
    password: String,
    onPasswordChange: (String) -> Unit,
    placeholder: String,
    passwordVisible: Boolean,
    onToggleVisibility: () -> Unit,
) {
    PremiumAuthTextField(
        value = password,
        onValueChange = onPasswordChange,
        placeholder = placeholder,
        icon = OrbitaraIcons.Lock,
        keyboardType = KeyboardType.Password,
        visualTransformation = PasswordTransformation(passwordVisible),
        trailingContent = {
            PremiumPasswordToggle(
                passwordVisible = passwordVisible,
                onToggle = onToggleVisibility,
            )
        },
    )
}

/** Fields stand apart on their own; kept for callers, draws a little air. */
@Composable
fun AuthFieldDivider() {
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun AuthDivider() {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f).height(0.7.dp).background(c.hairline))
        Text(
            text = "or",
            modifier = Modifier.padding(horizontal = 14.dp),
            color = c.inkMuted,
            style = com.orbitara.astrology.ui.home.today.TodayCaption,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.weight(1f).height(0.7.dp).background(c.hairline))
    }
}

/** A sent reset link and similar news: one line in gold, no box. */
@Composable
private fun AuthNoticeBanner(noticeMessage: String?) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    AnimatedVisibility(
        visible = noticeMessage != null,
        enter = fadeIn(animationSpec = tween(260)) + expandVertically(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(180)) + shrinkVertically(animationSpec = tween(180)),
    ) {
        Text(
            text = noticeMessage.orEmpty(),
            color = c.inkSecondary,
            style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 13.sp, lineHeight = 20.sp),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}

/** "Forgot password?" under the password line, at its right end. */
@Composable
fun ForgotPasswordLink(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        AuthTextLink(text = "Forgot password?", enabled = enabled, onClick = onClick)
    }
}

/** A problem, said plainly in one line with a small red mark, never a red box. */
@Composable
private fun AuthErrorBanner(errorMessage: String?) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    AnimatedVisibility(
        visible = errorMessage != null,
        enter = fadeIn(animationSpec = tween(260)) + expandVertically(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(180)) + shrinkVertically(animationSpec = tween(180)),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .padding(top = 7.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(DestructiveRed),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = errorMessage.orEmpty(),
                color = c.ink,
                style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 13.sp, lineHeight = 20.sp),
            )
        }
    }
}
