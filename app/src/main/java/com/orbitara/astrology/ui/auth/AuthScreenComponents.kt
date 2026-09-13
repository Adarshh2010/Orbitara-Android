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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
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
    content: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "auth_glow")
    val glowAlpha by transition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auth_glow_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        StarfieldBackground()

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 34.dp)
                .size(210.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AccentBlue.copy(alpha = glowAlpha),
                            AccentMint.copy(alpha = 0.12f),
                            Color.Transparent,
                        )
                    )
                )
                .graphicsLayer { alpha = 0.55f }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = topInset.dp, bottom = 28.dp),
        ) {
            if (onBack != null) {
                com.orbitara.astrology.ui.components.IosNavigationBar(
                    title = "",
                    onBack = onBack,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(44.dp))
            }

            Spacer(modifier = Modifier.height(24.dp))

            AuthHero(
                eyebrow = eyebrow,
                title = title,
                subtitle = subtitle,
                isLoading = isLoading,
            )

            Spacer(modifier = Modifier.height(28.dp))

            AuthGlassPanel {
                content()
            }

            Spacer(modifier = Modifier.height(14.dp))

            AuthErrorBanner(errorMessage = errorMessage)

            AuthNoticeBanner(noticeMessage = noticeMessage)

            Spacer(modifier = Modifier.height(10.dp))

            GoldenButton(
                text = if (isLoading) "Please wait..." else primaryActionText,
                enabled = !isLoading,
                onClick = onPrimaryAction,
            )

            Spacer(modifier = Modifier.height(22.dp))
            AuthDivider()
            Spacer(modifier = Modifier.height(22.dp))

            GoogleSignInButton(
                enabled = !isLoading,
                onClick = onGoogleAction,
            )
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuthPill(text = eyebrow)
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = AccentIvory,
                    strokeWidth = 2.dp,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 38.sp,
                lineHeight = 42.sp,
            ),
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = LabelSecondary,
            lineHeight = 22.sp,
            modifier = Modifier.widthIn(max = 330.dp),
        )
    }
}

@Composable
private fun AuthPill(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(SystemDarkElevated.copy(alpha = 0.72f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            color = AccentIvory,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        )
    }
}

@Composable
private fun AuthGlassPanel(content: @Composable () -> Unit) {
    com.orbitara.astrology.ui.components.LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        borderAlpha = 0.2f
    ) {
        content()
    }
}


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
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = LabelTertiary,
                fontSize = 15.sp,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LabelSecondary,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = trailingContent,
        singleLine = true,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = TextFieldDefaults.colors(
            focusedTextColor = LabelPrimary,
            unfocusedTextColor = LabelPrimary,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = AccentBlue,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
    )
}

@Composable
fun PremiumPasswordToggle(
    passwordVisible: Boolean,
    onToggle: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "password_toggle_scale",
    )

    Box(
        modifier = Modifier
            .padding(end = 10.dp)
            .size(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(SystemDarkGrouped.copy(alpha = 0.72f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = if (passwordVisible) "Hide password" else "Show password",
            tint = LabelSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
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
        placeholder = "Email address",
        icon = Icons.Rounded.Email,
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
        icon = Icons.Rounded.Lock,
        visualTransformation = PasswordTransformation(passwordVisible),
        trailingContent = {
            PremiumPasswordToggle(
                passwordVisible = passwordVisible,
                onToggle = onToggleVisibility,
            )
        },
    )
}

@Composable
fun AuthFieldDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 54.dp),
        color = SeparatorColor.copy(alpha = 0.55f),
        thickness = 0.5.dp,
    )
}

@Composable
private fun AuthDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = SeparatorColor.copy(alpha = 0.42f),
            thickness = 0.5.dp,
        )
        Text(
            text = "or continue with",
            modifier = Modifier.padding(horizontal = 14.dp),
            color = LabelTertiary,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = SeparatorColor.copy(alpha = 0.42f),
            thickness = 0.5.dp,
        )
    }
}

@Composable
private fun AuthNoticeBanner(noticeMessage: String?) {
    AnimatedVisibility(
        visible = noticeMessage != null,
        enter = fadeIn(animationSpec = tween(260)) + expandVertically(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(180)) + shrinkVertically(animationSpec = tween(180)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AccentMint.copy(alpha = 0.12f))
                .border(0.7.dp, AccentMint.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                tint = AccentMint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = noticeMessage.orEmpty(),
                color = LabelPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

/**
 * The "Forgot password?" affordance. Right-aligned under the password field, styled as a
 * quiet secondary action so it never competes with the primary Log In button.
 */
@Composable
fun ForgotPasswordLink(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 14.dp, top = 2.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            text = "Forgot password?",
            color = if (enabled) AccentBlue else LabelTertiary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AuthErrorBanner(errorMessage: String?) {
    AnimatedVisibility(
        visible = errorMessage != null,
        enter = fadeIn(animationSpec = tween(260)) + expandVertically(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(180)) + shrinkVertically(animationSpec = tween(180)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DestructiveRed.copy(alpha = 0.14f))
                .border(0.7.dp, DestructiveRed.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = DestructiveRed,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = errorMessage.orEmpty(),
                color = LabelPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}
