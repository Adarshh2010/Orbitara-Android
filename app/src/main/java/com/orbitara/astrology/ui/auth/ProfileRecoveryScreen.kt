package com.orbitara.astrology.ui.auth

import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.CloudBackupManager
import com.orbitara.astrology.data.ProfileRecoveryRoute
import com.orbitara.astrology.data.ProfileRestoreResult
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.profileRecoveryRoute
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.ui.components.OrbitaraRestoreScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun ProfileRecoveryScreen(
    onProfile: (UserProfile) -> Unit,
    onResumeSetup: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }
    val uid = user?.uid
    var attempt by remember(uid) { mutableIntStateOf(0) }
    var route by remember(uid) { mutableStateOf<ProfileRecoveryRoute?>(null) }
    var signingOut by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uid, attempt) {
        if (uid == null) {
            onSignedOut()
            return@LaunchedEffect
        }
        route = null
        val alreadySaved = UserManager.loadProfileForAccount(context, uid)
        val result = if (alreadySaved != null && !CloudBackupManager.isUploadBlocked(context)) {
            ProfileRestoreResult.RESTORED
        } else {
            withTimeoutOrNull(15_000L) { CloudBackupManager.restoreFromCloudIfAvailable(context, uid) }
                ?: ProfileRestoreResult.FAILED
        }
        if (AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid != uid) {
            onSignedOut()
            return@LaunchedEffect
        }
        val saved = UserManager.loadProfileForAccount(context, uid)
        val next = profileRecoveryRoute(result, saved != null, UserManager.isProfileSetupPending(context, uid))
        when (next) {
            ProfileRecoveryRoute.CHART -> if (saved != null) {
                UserManager.clearOnboardingDraft(context)
                onProfile(saved)
            }
            ProfileRecoveryRoute.SETUP -> onResumeSetup()
            ProfileRecoveryRoute.SIGN_IN -> onSignedOut()
            ProfileRecoveryRoute.RETRY, ProfileRecoveryRoute.MISSING -> route = next
        }
    }

    if (route == null) {
        OrbitaraRestoreScreen(detail = "We’re looking for the birth details saved to your account.")
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(SystemDarkBackground)
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Couldn’t load your saved chart", style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 30.sp, lineHeight = 36.sp), color = LabelPrimary)
        Text(
            if (route == ProfileRecoveryRoute.MISSING) {
                "We couldn’t find birth details for this account. If you originally used a different sign-in method, sign out and try it. If this is the right account, contact support."
            } else {
                "We couldn’t restore your birth details. Check your connection and try again."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = LabelSecondary,
        )
        user?.email?.let { Text(it, color = LabelSecondary) }
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
            text = "Try loading my chart again",
            onClick = {
                actionError = null
                route = null
                attempt += 1
            },
            enabled = !signingOut,
        )
        TextButton(
            onClick = {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@myorbitara.app"))
                try {
                    context.startActivity(intent)
                } catch (_: android.content.ActivityNotFoundException) {
                    actionError = "Email us at support@myorbitara.app."
                }
            },
        ) { Text("Contact support") }
        TextButton(
            enabled = !signingOut,
            onClick = {
                signingOut = true
                actionError = null
                scope.launch {
                    try {
                        AuthManager.logout(context)
                        onSignedOut()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        actionError = "Couldn’t sign out. Please try again."
                    } finally {
                        signingOut = false
                    }
                }
            },
        ) { Text("Sign out") }
        actionError?.let { Text(it, color = LabelSecondary) }
    }
}
