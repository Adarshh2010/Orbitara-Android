package com.orbitara.astrology.utils

object UserFriendlyErrorFormatter {

    fun format(rawError: String?): String {
        if (rawError.isNullOrBlank()) {
            return "The cosmic connection is taking a brief moment. Please try again."
        }

        val lower = rawError.lowercase()

        return when {
            // Authentication Errors
            lower.contains("no account found") || lower.contains("user-not-found") || lower.contains("user_not_found") ->
                "No account found with this email. Please tap 'Sign Up' to create your profile."

            lower.contains("already in use") || lower.contains("email-already-in-use") ->
                "An account with this email already exists. Please tap 'Log In' to access your profile."

            lower.contains("wrong-password") || lower.contains("invalid-credential") || lower.contains("invalid email or password") || lower.contains("malformed") ->
                "Invalid email or password. Please check your credentials and try again."

            lower.contains("weak-password") || lower.contains("weak password") ->
                "Please choose a stronger password with at least 6 characters."

            lower.contains("registered with google") || lower.contains("google.com") ->
                "This account was registered with Google. Please tap 'Continue with Google'."

            lower.contains("sha-1") || lower.contains("sha1") || lower.contains("developer error") ||
                lower.contains("developer console") || lower.contains("10:") || lower.contains("16:") ||
                lower.contains("28444") || lower.contains("not configured for this build") ||
                lower.contains("isn't configured for this build") ->
                if (com.orbitara.astrology.BuildConfig.DEBUG) {
                    "Google Sign-In isn't set up for this build yet. Check logcat for GOOGLE_SIGNIN_CONFIG: it names the SHA-1 to add in Firebase."
                } else {
                    "Google sign-in isn't available right now. Please continue with email; your account works exactly the same."
                }

            lower.contains("no google account") || lower.contains("no credential") ||
                lower.contains("type_no_credential") ->
                "No Google account is available on this device. Add one in Settings, or sign up with email instead."

            lower.contains("google play") || lower.contains("play services") ->
                "Google Play Services is required for Google Sign-In. Please update Google Play Services."

            lower.contains("already registered with a password") ->
                "This email is already registered with a password. Please log in with your email and password."

            // Network & Connectivity Errors
            lower.contains("network") || lower.contains("unknownhost") || lower.contains("timeout") || lower.contains("connect") || lower.contains("offline") || lower.contains("socket") || lower.contains("unable to resolve host") || lower.contains("address associated") ->
                "Internet connection issue. Please check your network connection and try again."

            // Camera & Palmistry Errors
            lower.contains("camera") || lower.contains("permission") ->
                "Camera access is needed to scan your palm. Please enable camera permission in Settings."

            lower.contains("palm") || lower.contains("hand") ->
                "No human palm detected. Please capture a clear photo of an open palm under good lighting."

            // General Fallback
            else -> rawError.ifBlank { "The stars are taking a brief moment to update. Please try again." }
        }
    }
}
