package com.orbitara.astrology.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.CredentialManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.orbitara.astrology.notifications.FCMManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

object AuthManager {
    private const val TAG = "CosmicAuth"

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val authScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isLoggedIn(): Boolean = auth.currentUser?.isAnonymous == false

    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    private fun onAuthenticated(user: FirebaseUser) {
        com.orbitara.astrology.data.partner.YourPerson.accountAuthenticated(user.uid)
        AnalyticsManager.setUserId(user.uid)
        SubscriptionManager.billingManager?.bindToUser(user.uid)
        FCMManager.syncCurrentToken()
        authScope.launch {
            try {
                val data = hashMapOf<String, Any>(
                    "uid" to user.uid,
                    "userId" to user.uid,
                    "email" to user.email.orEmpty().take(320),
                    "lastActiveAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                )
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users").document(user.uid)
                    .set(data, com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync auth user profile", e)
            }
            BackendApiClient.refreshAccountState(reconcilePurchases = true)
        }
    }

    fun syncCurrentSession() {
        auth.currentUser?.let(::onAuthenticated)
    }

    /**
     * True when the signed-in user has a Google provider linked.
     * Used by the UI to show the correct "manage account" affordances.
     */
    fun hasGoogleProvider(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == GoogleAuthProvider.PROVIDER_ID } == true

    suspend fun signIn(context: Context, email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Please enter both your email and password.")
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return AuthResult.Error(BAD_EMAIL)
        }

        // No fetchSignInMethodsForEmail pre-check. With Firebase's email-enumeration
        // protection (on by default for new projects) it always returns an empty list,
        // which told every real user "no account found". Firebase's own answer is the truth.
        return try {
            UserManager.closeLegacyProfileMigration(context)
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user?.takeIf { it.uid == auth.currentUser?.uid && !it.isAnonymous }
                ?: return AuthResult.Error(GENERIC_EMAIL_ERROR)
            AnalyticsManager.logLogin("email")
            onAuthenticated(user)
            AuthResult.Success
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            AuthResult.Error(describeEmailError(e, isSignup = false))
        }
    }

    suspend fun signUp(context: Context, email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Please enter both your email and password.")
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return AuthResult.Error(BAD_EMAIL)
        }
        if (password.length < 6) {
            return AuthResult.Error("Please choose a stronger password with at least 6 characters.")
        }

        return try {
            UserManager.closeLegacyProfileMigration(context)
            val previous = auth.currentUser
            val anonymousUser = previous?.takeIf { it.isAnonymous }
            val result = if (anonymousUser != null) {
                // Upgrading the anonymous session keeps the questions already used.
                anonymousUser.linkWithCredential(EmailAuthProvider.getCredential(cleanEmail, password)).await()
            } else {
                auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            }
            val user = result.user?.takeIf { it.uid == auth.currentUser?.uid && !it.isAnonymous }
                ?: return AuthResult.Error("Your account was created. Please log in to continue.")
            UserManager.beginProfileSetup(context, user.uid)
            AnalyticsManager.logSignUp("email")
            onAuthenticated(user)
            if (previous?.isAnonymous != false) {
                runCatching {
                    com.orbitara.astrology.data.partner.YourPerson.claimGuestForSignup(context, anonymousUser?.uid, user.uid)
                }.onFailure { Log.w(TAG, "Could not transfer saved person after signup", it) }
            }
            AuthResult.Success
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed", e)
            AuthResult.Error(describeEmailError(e, isSignup = true))
        }
    }

    private const val BAD_EMAIL = "That email doesn't look quite right. Please check it and try again."
    private const val GENERIC_EMAIL_ERROR = "That didn't go through. Try again in a moment."

    private fun describeEmailError(e: Exception, isSignup: Boolean): String = when {
        e is FirebaseNetworkException ->
            "Network issue. Please check your connection and try again."
        e is com.google.firebase.FirebaseTooManyRequestsException ->
            "Too many attempts. Please wait a minute and try again."
        e is FirebaseAuthUserCollisionException ->
            "An account with this email already exists. Please log in instead."
        e is FirebaseAuthWeakPasswordException ->
            "Please choose a stronger password with at least 6 characters."
        e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" ->
            "This account has been disabled. Please contact support."
        e is FirebaseAuthInvalidUserException && !isSignup ->
            "We couldn’t sign you in with that email. Check the address or use the method you originally used."
        e is FirebaseAuthInvalidCredentialsException && !isSignup ->
            "That email and password don't match. If you joined with Google, tap Continue with Google."
        e is FirebaseAuthInvalidCredentialsException ->
            BAD_EMAIL
        else -> GENERIC_EMAIL_ERROR
    }

    /**
     * Sends a password reset email. A registered and an unknown address get the same answer, so
     * it cannot be used to probe accounts; a failure to send is said, so nobody waits for an email
     * that is not coming.
     */
    suspend fun sendPasswordReset(email: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            return AuthResult.Error("Please enter your email address first.")
        }

        // Our server sends it from our own domain. Firebase is the spare, so a server problem
        // never leaves someone locked out.
        passwordResetAnswer(BackendApiClient.requestPasswordReset(cleanEmail))?.let { return it }
        return suspendCancellableCoroutine { continuation ->
            auth.sendPasswordResetEmail(cleanEmail)
                .addOnCompleteListener { task ->
                    if (continuation.isActive) continuation.resume(
                        passwordResetError(task.exception)?.let { AuthResult.Error(it) } ?: AuthResult.Success,
                    )
                }
        }
    }

    /** What our server's answer means; null when Firebase should be tried instead. */
    internal fun passwordResetAnswer(status: Int?): AuthResult? = when (status) {
        200 -> AuthResult.Success
        400 -> AuthResult.Error(BAD_EMAIL)
        429 -> AuthResult.Error("Too many attempts. Please wait an hour and try again.")
        else -> null
    }

    internal fun passwordResetError(error: Throwable?): String? = when (error) {
        null, is FirebaseAuthInvalidUserException -> null
        is FirebaseNetworkException -> "We couldn't send the reset email. Check your connection and try again."
        is com.google.firebase.FirebaseTooManyRequestsException -> "Too many attempts. Please wait a minute and try again."
        is FirebaseAuthInvalidCredentialsException -> BAD_EMAIL
        else -> "We couldn't send the reset email just now. Please try again."
    }

    suspend fun logout(context: Context) {
        val uid = auth.currentUser?.uid
        com.orbitara.astrology.notifications.FCMManager.detachFromAccount()
        UserManager.clear(context)
        if (uid != null) eraseAskRecovery(context, uid)
        ReferralManager.onSignedOut(context)
        com.orbitara.astrology.ui.components.sky.SkyRotation.onSignedOut(context)
        SubscriptionManager.billingManager?.logOutCurrentUser()
        auth.signOut()
        AnalyticsManager.clearUserId()
        clearGoogleCredentialState(context)
    }

    private suspend fun eraseAskRecovery(context: Context, uid: String) = withContext(Dispatchers.IO) {
        runCatching { AskRecoveryStore.onDevice(context).erase(uid) }
            .onFailure { Log.w(TAG, "Could not remove the saved Ask request") }
    }

    /**
     * Permanently deletes the signed-in account and everything stored against it.
     *
     * Play requires this: an app that lets a user create an account must let them destroy
     * it from inside the app, not only by emailing support. It is also the only honest
     * reading of the privacy copy on the profile screen.
     *
     * Cloud data goes first, while the user's token is still valid. The authenticated
     * backend endpoint recursively removes the user tree, wallet, entitlement, referral
     * records, and usage ledger before Firebase Auth removes the identity.
     *
     * If Firebase demands a fresh sign-in ([DeleteAccountResult.RequiresRecentLogin]) the
     * auth record survives this call and the user is asked to sign in again and retry. The
     * cloud wipe that already ran is not undone, which is the right trade: every step is
     * idempotent, the retry completes cleanly, and erasing the data is what was asked for
     * in the first place.
     */
    suspend fun deleteAccount(context: Context): DeleteAccountResult {
        val user = auth.currentUser
            ?: return DeleteAccountResult.Error("You're already signed out.")
        val uid = user.uid
        JournalCloudSync.suspendAccount(uid)
        if (!BackendApiClient.deleteAccountData()) {
            JournalCloudSync.resumeAccount(context, uid)
            return DeleteAccountResult.Error(
                "We couldn't erase your cloud data. Check your connection and try again."
            )
        }

        return try {
            user.delete().await()
            // Local prefs and the cached Google account go last: only once the account is
            // genuinely gone, so a failed delete never leaves the user logged out of an
            // account that still exists.
            JournalCloudSync.detach()
            JournalManager.eraseAccount(context, uid)
            UserManager.clearPendingProfileSetup(context, uid)
            UserManager.clear(context)
            eraseAskRecovery(context, uid)
            runCatching { QuestionCheckout(java.io.File(context.noBackupFilesDir, QuestionCheckout.FOLDER)).erase(uid) }
            ReferralManager.onSignedOut(context)
        com.orbitara.astrology.ui.components.sky.SkyRotation.onSignedOut(context)
            SubscriptionManager.billingManager?.logOutCurrentUser()
            clearGoogleCredentialState(context)
            auth.signOut()
            AnalyticsManager.clearUserId()
            DeleteAccountResult.Success
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Log.w(TAG, "Account deletion requires a recent login")
            DeleteAccountResult.RequiresRecentLogin
        } catch (e: Exception) {
            Log.e(TAG, "Account deletion failed", e)
            DeleteAccountResult.Error(
                e.message ?: "We couldn't delete your account. Please try again."
            )
        }
    }

    /**
     * Clears the Credential Manager's cached account selection so the next Google
     * sign-in shows the account picker instead of silently reusing the last account.
     * Safe to call even when no credential state exists.
     */
    suspend fun clearGoogleCredentialState(context: Context) {
        try {
            CredentialManager.create(context)
                .clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG, "Could not clear credential state: ${e.message}")
        }
    }

    /** One Google sign-in at a time; a second tap while the sheet opens is ignored. */
    private val googleSignInLock = Mutex()

    /** Application context of the last sign-in, used only for diagnostics in the legacy callback. */
    @Volatile
    private var diagnosticsContext: Context? = null

    private const val GENERIC_GOOGLE_ERROR =
        "We couldn't finish signing you in with Google. Please try again in a moment."
    const val GOOGLE_ALREADY_REGISTERED =
        "This Google account is already registered with Orbitara. Log in instead to open your account."
    private const val NO_ACCOUNT_FOR_GOOGLE =
        "There's no Orbitara account for this Google account yet. Go back and slide to begin to create yours; it only takes a minute."

    /**
     * Google Sign-In entry point. Always uses the legacy [GoogleSignInClient] full-screen
     * picker — it is the single most reliable Google Sign-In method on Android, handles
     * SHA-1 matching internally, and shows exactly ONE account picker popup.
     *
     * Returns [AuthResult.NeedsLegacyFallback] so the UI launches the picker via its
     * ActivityResultLauncher. The result flows back through [handleLegacyGoogleResult].
     */
    suspend fun signInWithGoogle(context: Context, isSignup: Boolean = false): AuthResult {
        if (!googleSignInLock.tryLock()) return AuthResult.Cancelled
        try {
            diagnosticsContext = context.applicationContext

            val webClientId = try {
                context.getString(com.orbitara.astrology.R.string.default_web_client_id)
            } catch (e: Exception) { "" }

            if (webClientId.isBlank()) {
                Log.e(TAG, "default_web_client_id is missing: check app/google-services.json")
                return AuthResult.Error(GENERIC_GOOGLE_ERROR)
            }

            // Log signing SHA-1 on every attempt so Play builds are easy to debug.
            val sha1 = context.findActivity()?.let { runCatching { signingSha1(it) }.getOrNull() } ?: "unknown"
            Log.i(TAG, "GOOGLE_SIGNIN_ATTEMPT package=${context.packageName} signingSha1=$sha1")

            return AuthResult.NeedsLegacyFallback
        } finally {
            googleSignInLock.unlock()
        }
    }

    /** SHA-1 of the certificate this app is signed with, as AA:BB:... */
    @Suppress("DEPRECATION")
    fun signingSha1(context: Context): String? {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val first = signatures?.lastOrNull() ?: signatures?.firstOrNull() ?: return null
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(first.toByteArray())
        return digest.joinToString(":") { "%02X".format(it) }
    }

    private suspend fun firebaseSignInWithGoogleToken(context: Context, idToken: String, isSignup: Boolean): AuthResult {
        val authCredential = GoogleAuthProvider.getCredential(idToken, null)
        return try {
            // Log in never links the anonymous session: linking would quietly turn a
            // brand-new Google account into an Orbitara account, and isNewUser is not
            // reliable after a link. Sign up links it so questions already used carry over.
            UserManager.closeLegacyProfileMigration(context)
            val previous = auth.currentUser
            val anonymousUser = previous?.takeIf { it.isAnonymous && isSignup }
            val result = if (anonymousUser != null) {
                try {
                    anonymousUser.linkWithCredential(authCredential).await()
                } catch (collision: FirebaseAuthUserCollisionException) {
                    // This Google account already has an Orbitara account. Sign-up must not
                    // walk into it with the details just typed; it is a log in, said plainly.
                    diagnosticsContext?.let { clearGoogleCredentialState(it) }
                    return AuthResult.Error(GOOGLE_ALREADY_REGISTERED)
                }
            } else {
                auth.signInWithCredential(authCredential).await()
            }

            val user = result.user?.takeIf { it.uid == auth.currentUser?.uid && !it.isAnonymous }
                ?: return AuthResult.Error(GENERIC_GOOGLE_ERROR)

            val isNewUser = anonymousUser != null || result.additionalUserInfo?.isNewUser == true

            // Strict Login vs Signup enforcement:
            // If user clicked "Continue with Google" on the LOGIN screen (isSignup = false)
            // but this Google account did not exist in Firebase, do NOT create an empty/dummy profile.
            // Tell the user no account was found and advise them to create an account.
            if (!isSignup && isNewUser) {
                // Only ever the empty record Firebase made a moment ago for this attempt.
                try {
                    user.delete().await()
                } catch (e: Exception) {
                    Log.w(TAG, "Could not remove the empty account made by a login attempt", e)
                }
                auth.signOut()
                diagnosticsContext?.let { clearGoogleCredentialState(it) }
                return AuthResult.Error(NO_ACCOUNT_FOR_GOOGLE)
            }

            // Sign-up with a Google account that already has an Orbitara account: say so and
            // stay signed out. Carrying on used to open the old account straight from the
            // sign-up step, under the birth details just typed for a new one.
            if (isSignup && !isNewUser) {
                auth.signOut()
                diagnosticsContext?.let { clearGoogleCredentialState(it) }
                return AuthResult.Error(GOOGLE_ALREADY_REGISTERED)
            }

            if (isNewUser) {
                UserManager.beginProfileSetup(context, user.uid)
                AnalyticsManager.logSignUp("google")
            } else {
                AnalyticsManager.logLogin("google")
            }
            onAuthenticated(user)
            if (isSignup && isNewUser && previous?.isAnonymous != false) {
                runCatching {
                    com.orbitara.astrology.data.partner.YourPerson.claimGuestForSignup(context, anonymousUser?.uid, user.uid)
                }.onFailure { Log.w(TAG, "Could not transfer saved person after signup", it) }
            }
            AuthResult.Success
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.e(TAG, "Google account collides with a password account", e)
            AuthResult.Error(
                "This email already belongs to an account. Log in using the method you used to create it."
            )
        } catch (e: FirebaseNetworkException) {
            Log.e(TAG, "Firebase signInWithCredential network failure", e)
            AuthResult.Error("Network issue during Google Sign-In. Please check your connection and try again.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Firebase signInWithCredential failed: ${e.errorCode}", e)
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    AuthResult.Error("Google sign-in is not enabled for this app. Please use email instead.")
                "ERROR_USER_DISABLED" ->
                    AuthResult.Error("This account has been disabled. Please contact support.")
                else -> AuthResult.Error(GENERIC_GOOGLE_ERROR)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase signInWithCredential failed", e)
            AuthResult.Error(GENERIC_GOOGLE_ERROR)
        }
    }

    // ---------------------------------------------------------------------------
    // Legacy GoogleSignInClient
    //
    // The primary Google Sign-In method. Uses the classic full-screen account
    // picker which reliably enumerates every Google account on the device and
    // shows an inline "Add account" row.
    // The UI launches `legacyGoogleSignInIntent()` through an ActivityResultLauncher
    // and feeds the returned Intent back into `handleLegacyGoogleResult()`.
    // ---------------------------------------------------------------------------

    private fun legacyClient(context: Context): GoogleSignInClient? {
        val webClientId = try {
            context.getString(com.orbitara.astrology.R.string.default_web_client_id)
        } catch (e: Exception) {
            ""
        }
        if (webClientId.isBlank()) return null

        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, options)
    }

    /**
     * Intent for the full-screen Google account picker. Null only when the web
     * client id is missing (misconfigured google-services.json). The caller must
     * sign the client out first so the picker always appears instead of silently
     * reusing the last account on a shared device.
     */
    fun legacyGoogleSignInIntent(context: Context): Intent? {
        diagnosticsContext = context.applicationContext
        val client = legacyClient(context) ?: return null
        // Force the picker rather than an auto-resolved cached account.
        try {
            client.signOut()
        } catch (e: Exception) {
            Log.w(TAG, "Legacy client signOut before picker failed: ${e.message}")
        }
        return client.signInIntent
    }

    /**
     * Completes the legacy flow from the Intent returned by the account picker.
     * Extracts the Google id token and exchanges it for a Firebase session.
     */
    suspend fun handleLegacyGoogleResult(context: Context, data: Intent?, isSignup: Boolean = false): AuthResult {
        if (data == null) return AuthResult.Cancelled
        return try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data).await()
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                AuthResult.Error(GENERIC_GOOGLE_ERROR)
            } else {
                firebaseSignInWithGoogleToken(context, idToken, isSignup)
            }
        } catch (e: ApiException) {
            // 12501 = user explicitly closed/dismissed the account picker
            if (e.statusCode == 12501 || e.statusCode == 16) {
                AuthResult.Cancelled
            } else {
                Log.e(TAG, "Legacy Google Sign-In failed: code=${e.statusCode} ${e.message}", e)
                val sha1 = diagnosticsContext?.let { runCatching { signingSha1(it) }.getOrNull() } ?: "unknown"
                if (e.statusCode == 10 || e.statusCode == 12500) {
                    Log.e(
                        TAG,
                        "GOOGLE_SIGNIN_CONFIG Legacy picker status ${e.statusCode}. " +
                            "signingSha1=$sha1. This SHA-1 MUST be registered in Firebase Console " +
                            "> Project settings > Your apps > SHA certificate fingerprints. " +
                            "For Play Store builds, use the Play App Signing key SHA-1 from " +
                            "Play Console > Setup > App signing.",
                    )
                }
                AuthResult.Error(describeLegacyError(e.statusCode, sha1))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Legacy Google Sign-In unexpected failure: ${e.message}", e)
            AuthResult.Error(GENERIC_GOOGLE_ERROR)
        }
    }

    private fun describeLegacyError(statusCode: Int, sha1: String): String = when (statusCode) {
        10 -> {
            // SHA-1 is already logged above for developer diagnostics.
            "Google Sign-In isn't available right now. Please try again or use email instead."
        }
        12500 -> "Google Sign-In failed. Please ensure Google Play Services is up to date."
        7 -> "Network issue during Google Sign-In. Please check your connection and try again."
        else -> "Google Sign-In failed. Please try again."
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

sealed class AuthResult {
    object Success : AuthResult()
    object Cancelled : AuthResult()
    /**
     * Credential Manager found no usable account. The UI should launch the legacy
     * full-screen Google picker via its ActivityResultLauncher rather than showing
     * an error, then feed the result into [AuthManager.handleLegacyGoogleResult].
     */
    object NeedsLegacyFallback : AuthResult()
    data class Error(val message: String) : AuthResult()
}

/**
 * The outcome of a permanent account deletion.
 *
 * [RequiresRecentLogin] is its own case rather than an error string because it is the one
 * failure the user can actually fix: Firebase refuses to delete an account whose session
 * has gone stale, and the fix is to sign in again and repeat the request.
 */
sealed class DeleteAccountResult {
    object Success : DeleteAccountResult()
    object RequiresRecentLogin : DeleteAccountResult()
    data class Error(val message: String) : DeleteAccountResult()
}
