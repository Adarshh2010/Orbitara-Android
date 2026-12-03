package com.orbitara.astrology.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PasswordResetTest {
    @Test fun anUnknownAddressLooksLikeAKnownOne() {
        assertNull(AuthManager.passwordResetError(null))
        assertNull(AuthManager.passwordResetError(FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "x")))
    }

    @Test fun aFailureToSendIsSaid() {
        assertTrue(AuthManager.passwordResetError(FirebaseNetworkException("x"))!!.contains("connection"))
        assertTrue(AuthManager.passwordResetError(FirebaseTooManyRequestsException("x"))!!.contains("wait"))
        assertTrue(AuthManager.passwordResetError(IllegalStateException())!!.contains("try again"))
    }
}
