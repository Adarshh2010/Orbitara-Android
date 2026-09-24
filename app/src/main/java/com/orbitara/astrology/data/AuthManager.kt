package com.orbitara.astrology.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

object AuthManager {
    private const val TAG = "CosmicAuth"

    private val auth = FirebaseAuth.getInstance()
    private val authScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isLoggedIn(): Boolean = auth.currentUser?.isAnonymous == false

    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    private fun onAuthenticated(user: FirebaseUser) {
        AnalyticsManager.setUserId(user.uid)
        SubscriptionManager.billingManager?.bindToUser(user.uid)
        FCMManager.syncCurrentToken()
        authScope.launch {
            try {
                val data = hashMapOf<String, Any>(
                    "uid" to user.uid,
                    "userId" to user.uid,
                    "email" to (user.email ?: ""),
                    "lastActiveAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                )
                user.displayName?.takeIf { it.isNotBlank() }?.let { data["name"] = it }
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users").document(user.uid)
                    .set(data, com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync auth user profile to users/${user.uid}", e)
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

    suspend fun signIn(email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Please enter both your email and password.")
        }

        // Check if user exists in Firebase Auth before attempting sign in
        try {
            val methods = auth.fetchSignInMethodsForEmail(cleanEmail).await().signInMethods
            if (methods.isNullOrEmpty()) {
                return AuthResult.Error("No account found with this email. Please sign up first.")
            }
        } catch (e: Exception) {
            // In case email enumeration protection is on, fall through to signInWithEmailAndPassword
        }

        return suspendCancellableCoroutine { continuation ->
            auth.signInWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener
                    val user = auth.currentUser
                    if (user != null) {
                        AnalyticsManager.logLogin("email")
                        onAuthenticated(user)
                        continuation.resume(AuthResult.Success)
                    } else {
                        continuation.resume(AuthResult.Error("Authentication succeeded but no user is available. Please try again."))
                    }
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e(TAG, "Email sign-in failed", e)
                    val message = when (e) {
                        is FirebaseAuthInvalidUserException ->
                            "No account found with this email. Please sign up first."
                        is FirebaseAuthInvalidCredentialsException ->
                            "Incorrect password. If you signed up with Google, use 'Continue with Google' instead."
                        else -> e.message ?: "Authentication failed"
                    }
                    continuation.resume(AuthResult.Error(message))
                }
        }
    }

    suspend fun signUp(email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Please enter both your email and password.")
        }
        if (password.length < 6) {
            return AuthResult.Error("Please choose a stronger password with at least 6 characters.")
        }

        // Pre-check if email already exists
        try {
            val methods = auth.fetchSignInMethodsForEmail(cleanEmail).await().signInMethods
            if (!methods.isNullOrEmpty()) {
                return AuthResult.Error("An account with this email already exists. Please log in instead.")
            }
        } catch (e: Exception) {
            // Proceed to creation which will catch collisions
        }

        return suspendCancellableCoroutine { continuation ->
            val anonymousUser = auth.currentUser?.takeIf { it.isAnonymous }
            val task = if (anonymousUser != null) {
                anonymousUser.linkWithCredential(
                    EmailAuthProvider.getCredential(cleanEmail, password)
                )
            } else {
                auth.createUserWithEmailAndPassword(cleanEmail, password)
            }

            task
                .addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener
                    val user = auth.currentUser
                    if (user != null) {
                        AnalyticsManager.logSignUp("email")
                        onAuthenticated(user)
                        continuation.resume(AuthResult.Success)
                    } else {
                        continuation.resume(AuthResult.Error("Account created but sign-in did not complete. Please log in."))
                    }
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e(TAG, "Email sign-up failed", e)
                    val message = when (e) {
                        is FirebaseAuthUserCollisionException ->
                            "An account with this email already exists. Please log in instead."
                        is FirebaseAuthWeakPasswordException ->
                            "Please choose a stronger password with at least 6 characters."
                        else -> e.message ?: "Signup failed"
                    }
                    continuation.resume(AuthResult.Error(message))
                }
        }
    }

    /**
     * Sends a password reset email. Always reports success so the response cannot be
     * used to probe which emails are registered.
     */
    suspend fun sendPasswordReset(email: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            return AuthResult.Error("Please enter your email address first.")
        }

        return suspendCancellableCoroutine { continuation ->
            auth.sendPasswordResetEmail(cleanEmail)
                .addOnCompleteListener {
                    if (continuation.isActive) continuation.resume(AuthResult.Success)
                }
        }
    }

    suspend fun logout(context: Context) {
        UserManager.clear(context)
        ReferralManager.onSignedOut(context)
        SubscriptionManager.billingManager?.logOutCurrentUser()
        auth.signOut()
        AnalyticsManager.clearUserId()
        clearGoogleCredentialState(context)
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

        if (!BackendApiClient.deleteAccountData()) {
            return DeleteAccountResult.Error(
                "We couldn't erase your cloud data. Check your connection and try again."
            )
        }

        return try {
            user.delete().await()
            // Local prefs and the cached Google account go last: only once the account is
            // genuinely gone, so a failed delete never leaves the user logged out of an
            // account that still exists.
            UserManager.clear(context)
            ReferralManager.onSignedOut(context)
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

    private const val CONFIG_ERROR =
        "Google Sign-In isn't configured for this build (developer console)."
    private const val GENERIC_GOOGLE_ERROR =
        "We couldn't finish signing you in with Google. Please try again in a moment."

    suspend fun signInWithGoogle(context: Context, isSignup: Boolean = false): AuthResult {
        // A second tap while the first request is still opening would cancel it, which
        // reads to the person as "nothing happened". Ignore it instead.
        if (!googleSignInLock.tryLock()) return AuthResult.Cancelled
        return try {
            runGoogleSignIn(context, isSignup)
        } finally {
            googleSignInLock.unlock()
        }
    }

    private suspend fun runGoogleSignIn(context: Context, isSignup: Boolean): AuthResult {
        val activity = context.findActivity()
            ?: return AuthResult.Error("Google Sign-In could not start. Please reopen the app and try again.")
        diagnosticsContext = activity.applicationContext

        val webClientId = try {
            context.getString(com.orbitara.astrology.R.string.default_web_client_id)
        } catch (e: Exception) {
            ""
        }

        if (webClientId.isBlank()) {
            val sha1 = signingSha1(activity) ?: "unknown"
            logSigningDiagnostics(activity, null, "default_web_client_id is missing: check app/google-services.json")
            return AuthResult.Error("Google Sign-In configuration error: default_web_client_id is missing. (Signing SHA-1: $sha1)")
        }

        val credentialManager = CredentialManager.create(activity)

        // Request Google ID token with a single, clear Credential Manager pass
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        try {
            val result = credentialManager.getCredential(activity, request)
            val idToken = extractIdToken(result.credential)

            if (idToken.isNullOrBlank()) {
                Log.w(TAG, "Credential Manager returned no Google id token (type=${result.credential.type})")
                return AuthResult.Error("Google Sign-In was unable to retrieve your account token. Please try again.")
            }

            return firebaseSignInWithGoogleToken(idToken, isSignup)
        } catch (e: GetCredentialCancellationException) {
            // User tapped outside or pressed back: cleanly cancel without opening a second picker
            Log.d(TAG, "Credential Manager dismissed by user: ${e.message}")
            return AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            // No credentials on device: allow fallback to legacy full-screen picker with 'Add account'
            Log.w(TAG, "No credential on device in Credential Manager: ${e.message}")
            return AuthResult.NeedsLegacyFallback
        } catch (e: GetCredentialInterruptedException) {
            Log.w(TAG, "Credential Manager interrupted: ${e.message}")
            return AuthResult.Error("Google Sign-In was interrupted. Please try again.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException: ${e.type} | ${e.message}", e)
            val sha1 = signingSha1(activity) ?: "unknown"
            logSigningDiagnostics(activity, e, "developer console / fingerprint mismatch")
            if (isDeveloperConfigError(e)) {
                return AuthResult.Error(
                    "Google Sign-In configuration error: Signing SHA-1 ($sha1) is not registered in Firebase Console. Please add it to Firebase > Project Settings."
                )
            }
            return AuthResult.Error(describeCredentialError(e, activity))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In unexpected exception: ${e.message}", e)
            return AuthResult.Error(e.message ?: GENERIC_GOOGLE_ERROR)
        }
    }

    private fun extractIdToken(credential: androidx.credentials.Credential): String? {
        if (credential is GoogleIdTokenCredential) {
            return credential.idToken.takeIf { it.isNotBlank() }
        }
        if (credential is CustomCredential) {
            if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
            ) {
                val parsed = runCatching { GoogleIdTokenCredential.createFrom(credential.data).idToken }.getOrNull()
                if (!parsed.isNullOrBlank()) return parsed
            }
            val raw = credential.data.getString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN")
                ?: credential.data.getString("id_token")
                ?: credential.data.getString("google_id_token")
            if (!raw.isNullOrBlank()) return raw
        }
        return null
    }

    private fun isDeveloperConfigError(e: GetCredentialException): Boolean {
        val details = "${e.type} ${e.message.orEmpty()}".lowercase()
        return details.contains("28444") || details.contains("developer console") ||
            details.contains("developer_error") || details.contains("[10]") || details.contains("status 10")
    }

    /**
     * Logs the exact signing fingerprint this install runs with, so a logcat from a
     * failed sign-in says which SHA-1 is missing from Firebase.
     */
    private fun logSigningDiagnostics(context: Context, cause: Throwable?, reason: String) {
        val sha1 = runCatching { signingSha1(context) }.getOrNull() ?: "unknown"
        Log.e(
            TAG,
            "GOOGLE_SIGNIN_CONFIG reason=$reason package=${context.packageName} signingSha1=$sha1. " +
                "This SHA-1 must be registered for ${context.packageName} in Firebase > Project settings " +
                "(Play installs use the Play App Signing key), the Google provider must be enabled in " +
                "Firebase Authentication, and the OAuth consent screen must be published.",
            cause,
        )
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

    private suspend fun firebaseSignInWithGoogleToken(idToken: String, isSignup: Boolean): AuthResult {
        val authCredential = GoogleAuthProvider.getCredential(idToken, null)
        return try {
            val anonymousUser = auth.currentUser?.takeIf { it.isAnonymous }
            val result = try {
                if (anonymousUser != null) {
                    anonymousUser.linkWithCredential(authCredential).await()
                } else {
                    auth.signInWithCredential(authCredential).await()
                }
            } catch (linkError: Exception) {
                Log.w(TAG, "Link with credential failed (${linkError.message}), falling back to direct signInWithCredential")
                auth.signInWithCredential(authCredential).await()
            }

            val user = auth.currentUser
                ?: return AuthResult.Error("Google Sign-In completed but no user session was created. Please try again.")

            val isNewUser = result.additionalUserInfo?.isNewUser == true

            // Strict Login vs Signup enforcement:
            // If user clicked "Continue with Google" on the LOGIN screen (isSignup = false)
            // but this Google account did not exist in Firebase, do NOT create an empty/dummy profile.
            // Tell the user no account was found and advise them to create an account.
            if (!isSignup && isNewUser) {
                try {
                    user.delete().await()
                } catch (e: Exception) {
                    auth.signOut()
                }
                return AuthResult.Error("No account found for this Google account. Please create an account first.")
            }

            if (isNewUser) {
                AnalyticsManager.logSignUp("google")
            } else {
                AnalyticsManager.logLogin("google")
            }
            onAuthenticated(user)
            AuthResult.Success
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.e(TAG, "Google account collides with a password account", e)
            AuthResult.Error(
                "This email is already registered with a password. Please log in with your email and password."
            )
        } catch (e: FirebaseNetworkException) {
            Log.e(TAG, "Firebase signInWithCredential network failure", e)
            AuthResult.Error("Network issue during Google Sign-In. Please check your connection and try again.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Firebase signInWithCredential failed: ${e.errorCode}", e)
            val sha1 = diagnosticsContext?.let { signingSha1(it) } ?: "unknown"
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> {
                    diagnosticsContext?.let { logSigningDiagnostics(it, e, "Google provider disabled in Firebase Authentication") }
                    AuthResult.Error("Google Sign-In is disabled in Firebase Authentication console. Please enable it.")
                }
                "ERROR_INVALID_CREDENTIAL" -> {
                    diagnosticsContext?.let { logSigningDiagnostics(it, e, "id token rejected: web client id mismatch or SHA-1 missing") }
                    AuthResult.Error("Google Sign-In credential rejected (Signing SHA-1: $sha1). Please verify Firebase Console configuration.")
                }
                "ERROR_USER_DISABLED" ->
                    AuthResult.Error("This account has been disabled. Please contact support.")
                else -> AuthResult.Error(e.message ?: GENERIC_GOOGLE_ERROR)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase signInWithCredential failed", e)
            AuthResult.Error(e.message ?: GENERIC_GOOGLE_ERROR)
        }
    }

    // ---------------------------------------------------------------------------
    // Legacy GoogleSignInClient fallback
    //
    // Used only when Credential Manager returns NoCredentialException. This is the
    // classic full-screen account picker: it reliably enumerates every Google
    // account on the device and shows an inline "Add account" row, so a user who
    // hit the "No Google account" wall can still get in. The UI launches
    // `legacyGoogleSignInIntent()` through an ActivityResultLauncher and feeds the
    // returned Intent back into `handleLegacyGoogleResult()`.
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
    suspend fun handleLegacyGoogleResult(data: Intent?, isSignup: Boolean = false): AuthResult {
        if (data == null) return AuthResult.Cancelled
        return try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data).await()
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                AuthResult.Error("Google Sign-In did not return a valid account. Please try again.")
            } else {
                firebaseSignInWithGoogleToken(idToken, isSignup)
            }
        } catch (e: ApiException) {
            // 12501 = user explicitly closed/dismissed the account picker
            if (e.statusCode == 12501) {
                AuthResult.Cancelled
            } else {
                Log.e(TAG, "Legacy Google Sign-In failed: code=${e.statusCode} ${e.message}", e)
                if (e.statusCode == 10 || e.statusCode == 12500) {
                    diagnosticsContext?.let {
                        logSigningDiagnostics(it, e, "legacy picker status ${e.statusCode}")
                    }
                }
                AuthResult.Error(describeLegacyError(e.statusCode, diagnosticsContext))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Legacy Google Sign-In unexpected failure: ${e.message}", e)
            AuthResult.Error(GENERIC_GOOGLE_ERROR)
        }
    }

    private fun describeLegacyError(statusCode: Int, context: Context?): String {
        val sha1 = context?.let { signingSha1(it) } ?: "unknown"
        return when (statusCode) {
            10 -> "Google Sign-In configuration error (Code 10): Signing SHA-1 ($sha1) is not registered in Firebase Console. Please add it to Firebase > Project Settings."
            7 -> "Network issue during Google Sign-In. Please check your connection and try again."
            16 -> "Sign-in was interrupted. Please select your account again or try email sign-in."
            12500 -> "Google Sign-In internal error (Code 12500): Check if Google Play Services is updated and Signing SHA-1 ($sha1) is in Firebase."
            else -> GENERIC_GOOGLE_ERROR
        }
    }

    private fun describeCredentialError(e: GetCredentialException, context: Context?): String {
        val details = "${e.type} ${e.message.orEmpty()}".lowercase()
        val sha1 = context?.let { signingSha1(it) } ?: "unknown"
        return when {
            details.contains("developer") || details.contains("10:") || details.contains("28444") ->
                "Google Sign-In configuration error: Signing SHA-1 ($sha1) is not registered in Firebase Console. Please add it to Firebase > Project Settings."
            details.contains("network") || details.contains("timeout") ->
                "Network issue during Google Sign-In. Please check your connection and try again."
            details.contains("provider") || details.contains("play services") ->
                "Google Play Services needs an update before Google Sign-In can run."
            else -> e.message?.takeIf { it.isNotBlank() } ?: GENERIC_GOOGLE_ERROR
        }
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
