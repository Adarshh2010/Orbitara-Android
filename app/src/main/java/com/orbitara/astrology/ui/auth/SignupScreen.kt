package com.orbitara.astrology.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.AuthResult
import kotlinx.coroutines.launch

@Composable
fun SignupScreen(
    onSignupSuccess: () -> Unit,
    onLoginClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    fun clearError() {
        if (errorMessage != null) errorMessage = null
    }

    fun normalizedError(message: String): String {
        return com.orbitara.astrology.utils.UserFriendlyErrorFormatter.format(message)
    }

    val legacyGoogleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        scope.launch {
            when (val result = AuthManager.handleLegacyGoogleResult(context, activityResult.data, isSignup = true)) {
                is AuthResult.Success -> onSignupSuccess()
                is AuthResult.Cancelled -> {}
                is AuthResult.NeedsLegacyFallback -> {
                    errorMessage = "Google Sign-In is unavailable on this device. Please sign up with email instead."
                }
                is AuthResult.Error -> errorMessage = normalizedError(result.message)
            }
            isLoading = false
        }
    }

    fun startLegacyGoogleFallback() {
        val intent = AuthManager.legacyGoogleSignInIntent(context)
        if (intent == null) {
            errorMessage = "Google Sign-In configuration missing. Please sign up with email instead."
            isLoading = false
        } else {
            legacyGoogleLauncher.launch(intent)
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(520)) + slideInVertically(
            initialOffsetY = { 44 },
            animationSpec = tween(520, easing = FastOutSlowInEasing),
        ),
        modifier = modifier,
        label = "signup_screen_visibility",
    ) {
        PremiumAuthScaffold(
            footer = {
                Column {
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            "Already have an account?",
                            style = com.orbitara.astrology.ui.home.today.TodayBody.copy(fontSize = 15.sp),
                            color = com.orbitara.astrology.ui.home.today.rememberTodayColors().inkSecondary,
                        )
                        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.padding(start = 6.dp))
                        AuthTextLink(text = "Log in", enabled = !isLoading) { onLoginClick(email.trim()) }
                    }
                    // Signing up accepts the Terms and Privacy Policy, which include the weekly email
                    // (backend weeklyEmailService.js); every email carries a one-click unsubscribe.
                    val linkStyle = androidx.compose.ui.text.TextLinkStyles(
                        style = androidx.compose.ui.text.SpanStyle(
                            color = com.orbitara.astrology.ui.home.today.rememberTodayColors().ink,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        ),
                    )
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            append("By creating an account you agree to the ")
                            withLink(androidx.compose.ui.text.LinkAnnotation.Url("https://myorbitara.app/terms", linkStyle)) { append("Terms") }
                            append(" and ")
                            withLink(androidx.compose.ui.text.LinkAnnotation.Url("https://myorbitara.app/privacy", linkStyle)) { append("Privacy Policy") }
                            append(", including a weekly email you can unsubscribe from at any time.")
                        },
                        style = com.orbitara.astrology.ui.home.today.TodayCaption,
                        color = com.orbitara.astrology.ui.home.today.rememberTodayColors().inkMuted,
                        modifier = androidx.compose.ui.Modifier.padding(top = 8.dp),
                    )
                }
            },
            title = "Keep your sky",
            subtitle = "Your chart, your readings and your questions, saved to an account that is yours alone.",
            eyebrow = "Your account",
            primaryActionText = "Save my profile and continue",
            isLoading = isLoading,
            errorMessage = errorMessage,
            topInset = 48,
            onPrimaryAction = {
                if (email.isBlank() || password.isBlank()) {
                    errorMessage = "Please fill in both email and password."
                    return@PremiumAuthScaffold
                }
                if (isLoading) return@PremiumAuthScaffold

                isLoading = true
                errorMessage = null
                scope.launch {
                    when (val result = AuthManager.signUp(context, email.trim(), password)) {
                        is AuthResult.Success -> onSignupSuccess()
                        is AuthResult.Error -> errorMessage = normalizedError(result.message)
                        is AuthResult.Cancelled -> {}
                        is AuthResult.NeedsLegacyFallback -> {}
                    }
                    isLoading = false
                }
            },
            onGoogleAction = {
                if (isLoading) return@PremiumAuthScaffold

                isLoading = true
                errorMessage = null
                scope.launch {
                    when (val result = AuthManager.signInWithGoogle(context, isSignup = true)) {
                        is AuthResult.Success -> {
                            onSignupSuccess()
                            isLoading = false
                        }
                        is AuthResult.NeedsLegacyFallback -> {
                            startLegacyGoogleFallback()
                        }
                        is AuthResult.Cancelled -> {
                            isLoading = false
                        }
                        is AuthResult.Error -> {
                            errorMessage = normalizedError(result.message)
                            isLoading = false
                        }
                    }
                }
            },
        ) {
            Column {
                EmailField(
                    email = email,
                    onEmailChange = {
                        email = it
                        clearError()
                    },
                )
                AuthFieldDivider()
                PasswordField(
                    password = password,
                    onPasswordChange = {
                        password = it
                        clearError()
                    },
                    placeholder = "Create a password",
                    passwordVisible = passwordVisible,
                    onToggleVisibility = { passwordVisible = !passwordVisible },
                )
            }
        }
    }
}
