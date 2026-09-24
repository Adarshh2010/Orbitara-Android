package com.orbitara.astrology.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Column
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
import com.orbitara.astrology.data.CloudBackupManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoginSuccess: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var noticeMessage by remember { mutableStateOf<String?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    fun clearError() {
        if (errorMessage != null) errorMessage = null
        if (noticeMessage != null) noticeMessage = null
    }

    fun normalizedError(message: String): String {
        return com.orbitara.astrology.utils.UserFriendlyErrorFormatter.format(message)
    }

    suspend fun finishSuccessfulLogin() {
        CloudBackupManager.restoreFromCloudIfAvailable(context)
        var profile = UserManager.loadProfile(context)
            ?: UserManager.promoteCompleteOnboardingDraft(context)

        if (profile == null) {
            val user = AuthManager.getCurrentUser()
            if (user != null) {
                val displayName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore('@')?.replaceFirstChar { it.uppercase() }
                    ?: "Cosmic Traveler"

                val draft = UserManager.loadOnboardingDraft(context)
                val fallbackProfile = UserProfile(
                    name = draft?.name?.takeIf { it.isNotBlank() } ?: displayName,
                    birthDay = draft?.birthDay?.takeIf { it in 1..31 } ?: 1,
                    birthMonth = draft?.birthMonth?.takeIf { it in 1..12 } ?: 1,
                    birthYear = draft?.birthYear?.takeIf { it.isNotBlank() } ?: "2000",
                    birthTime = draft?.birthTime?.takeIf { it.isNotBlank() } ?: "12:00",
                    birthPlace = draft?.birthPlace?.takeIf { it.isNotBlank() } ?: "New Delhi, India",
                    zodiacSign = getZodiacByMonth(
                        draft?.birthMonth?.takeIf { it in 1..12 } ?: 1,
                        draft?.birthDay?.takeIf { it in 1..31 } ?: 1
                    ),
                    gender = draft?.gender?.takeIf { it.isNotBlank() } ?: "Other",
                    professionalStatus = draft?.professionalStatus?.takeIf { it.isNotBlank() } ?: "Seeker",
                    coreFocus = draft?.coreFocus?.takeIf { it.isNotBlank() } ?: "Self Growth",
                    lifeScore = draft?.selfRating?.takeIf { it in 0..10 } ?: 7,
                )
                UserManager.saveProfile(context, fallbackProfile)
                CloudBackupManager.autoSync(context)
                profile = fallbackProfile
            }
        }

        if (profile != null) {
            onLoginSuccess(profile)
        } else if (CloudBackupManager.isUploadBlocked(context)) {
            errorMessage = "You're signed in, but your saved chart couldn't be loaded. Check your connection and try again."
        } else {
            errorMessage = "Sign-in succeeded, but profile could not be loaded. Please try again."
        }
    }

    // Shared completion for any successful Google sign-in (Credential Manager or the
    // legacy picker): restore the user's cloud data and hand back their profile.
    suspend fun onGoogleSuccess() {
        finishSuccessfulLogin()
    }

    // Legacy full-screen Google picker. Launched only when Credential Manager reports
    // NeedsLegacyFallback. Reliably lists on-device accounts and offers "Add account".
    val legacyGoogleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        scope.launch {
            when (val result = AuthManager.handleLegacyGoogleResult(activityResult.data, isSignup = false)) {
                is AuthResult.Success -> onGoogleSuccess()
                is AuthResult.Cancelled -> {}
                is AuthResult.NeedsLegacyFallback -> {
                    errorMessage = "Google Sign-In is unavailable on this device. Please sign in with email instead."
                }
                is AuthResult.Error -> errorMessage = normalizedError(result.message)
            }
            isLoading = false
        }
    }

    fun startLegacyGoogleFallback() {
        val intent = AuthManager.legacyGoogleSignInIntent(context)
        if (intent == null) {
            errorMessage = "Google Sign-In configuration missing. Please sign in with email instead."
            isLoading = false
        } else {
            legacyGoogleLauncher.launch(intent)
            // isLoading stays true until the launcher callback resolves.
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(520)) + slideInVertically(
            initialOffsetY = { 44 },
            animationSpec = tween(520, easing = FastOutSlowInEasing),
        ),
        modifier = modifier,
        label = "login_screen_visibility",
    ) {
        PremiumAuthScaffold(
            title = "Welcome back",
            subtitle = "Your saved charts, streaks, questions, and cosmic guidance are waiting.",
            eyebrow = "ORBITARA",
            primaryActionText = "Log In",
            isLoading = isLoading,
            errorMessage = errorMessage,
            noticeMessage = noticeMessage,
            onBack = onBack,
            onPrimaryAction = {
                if (email.isBlank() || password.isBlank()) {
                    errorMessage = "Please fill in both email and password."
                    return@PremiumAuthScaffold
                }
                if (isLoading) return@PremiumAuthScaffold

                isLoading = true
                errorMessage = null
                scope.launch {
                    when (val result = AuthManager.signIn(email.trim(), password)) {
                        is AuthResult.Success -> {
                            finishSuccessfulLogin()
                        }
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
                    when (val result = AuthManager.signInWithGoogle(context, isSignup = false)) {
                        is AuthResult.Success -> {
                            onGoogleSuccess()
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
                    placeholder = "Password",
                    passwordVisible = passwordVisible,
                    onToggleVisibility = { passwordVisible = !passwordVisible },
                )
                ForgotPasswordLink(
                    enabled = !isLoading,
                    onClick = {
                        if (isLoading) return@ForgotPasswordLink
                        if (email.isBlank()) {
                            errorMessage = "Enter your email address above, then tap Forgot password."
                            return@ForgotPasswordLink
                        }
                        isLoading = true
                        errorMessage = null
                        noticeMessage = null
                        scope.launch {
                            when (val result = AuthManager.sendPasswordReset(email.trim())) {
                                is AuthResult.Success ->
                                    // Deliberately not "we found your account" — the reply is
                                    // identical whether or not the email is registered, so it
                                    // cannot be used to enumerate users.
                                    noticeMessage =
                                        "If an account exists for ${email.trim()}, a password reset link is on its way. Check your inbox and spam folder."
                                is AuthResult.Error -> errorMessage = normalizedError(result.message)
                                is AuthResult.Cancelled -> {}
                                is AuthResult.NeedsLegacyFallback -> {}
                            }
                            isLoading = false
                        }
                    },
                )
            }
        }
    }
}
