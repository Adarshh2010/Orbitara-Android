package com.orbitara.astrology.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Centralized error handling with user-friendly messages
 */
object ErrorHandler {
    
    private val _currentError = MutableStateFlow<AppError?>(null)
    val currentError: StateFlow<AppError?> = _currentError.asStateFlow()
    
    fun showError(error: AppError) {
        _currentError.value = error
    }
    
    fun clearError() {
        _currentError.value = null
    }
    
    /**
     * Convert exception to user-friendly error
     */
    fun handleException(
        exception: Exception,
        context: ErrorContext = ErrorContext.GENERAL
    ): AppError {
        val error = when {
            // Type before message. This used to match only the literal substring
            // "timeout", which meant the most common timeout in the app was misclassified:
            // a read timeout from OkHttp arrives as SocketTimeoutException("Read timed
            // out") — "timed out", not "timeout" — so it fell through to UnknownError and
            // the user was shown "Something Went Wrong" instead of "Request Timeout" with
            // a Retry action. A failing unit test had been recording this the whole time.
            //
            // Matching the exception type is also simply more reliable than matching prose:
            // the message is a JDK implementation detail that varies by platform and
            // locale, while the type is a contract.
            exception is java.net.SocketTimeoutException -> {
                AppError.NetworkTimeout(context)
            }
            exception is java.util.concurrent.TimeoutException ||
            exception is kotlinx.coroutines.TimeoutCancellationException -> {
                AppError.NetworkTimeout(context)
            }
            // Both spellings, since a timeout can also surface wrapped in a generic
            // IOException whose message is the only evidence of what happened.
            exception.message?.contains("timeout", ignoreCase = true) == true ||
            exception.message?.contains("timed out", ignoreCase = true) == true -> {
                AppError.NetworkTimeout(context)
            }
            // No host and no route are connectivity failures, not unknown ones. Checked
            // before the broad IOException below because both are subclasses of it.
            exception is java.net.UnknownHostException ||
            exception is java.net.ConnectException ||
            exception is java.net.NoRouteToHostException -> {
                AppError.NetworkError(context)
            }
            exception.message?.contains("network", ignoreCase = true) == true ||
            exception.message?.contains("connection", ignoreCase = true) == true ||
            exception.message?.contains("unable to resolve host", ignoreCase = true) == true -> {
                AppError.NetworkError(context)
            }
            exception.message?.contains("401") == true ||
            exception.message?.contains("unauthorized", ignoreCase = true) == true -> {
                AppError.AuthenticationError(context)
            }
            exception.message?.contains("429") == true -> {
                AppError.RateLimitError(context)
            }
            exception.message?.contains("500") == true ||
            exception.message?.contains("503") == true -> {
                AppError.ServerError(context)
            }
            // Anything still unclassified that is an I/O failure is a connectivity problem,
            // whatever its message says. Placed last among the specific branches so an
            // IOException carrying an HTTP status in its message is still read as a server
            // error. This matters because "Connection Issue · Retry" tells the user
            // something true and actionable, whereas "Something Went Wrong" tells them
            // nothing and, being the default, was where most real failures landed.
            exception is java.io.IOException -> {
                AppError.NetworkError(context)
            }
            else -> {
                AppError.UnknownError(context, exception.message)
            }
        }
        
        showError(error)
        return error
    }
}

enum class ErrorContext {
    GENERAL,
    AI_GENERATION,
    ASTROLOGY_DATA,
    AUTHENTICATION,
    SUBSCRIPTION,
    CLOUD_SYNC,
    JOURNAL,
    COMPATIBILITY
}

sealed class AppError(
    val title: String,
    val message: String,
    val actionText: String? = null,
    val isRetryable: Boolean = true
) {
    data class NetworkError(val context: ErrorContext) : AppError(
        title = "Connection Issue",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Unable to connect right now. Check your internet connection."
            ErrorContext.ASTROLOGY_DATA -> "Can't load planetary data right now. Check your connection."
            ErrorContext.CLOUD_SYNC -> "Can't sync your data. Check your internet."
            else -> "Network connection unavailable. Please check your internet."
        },
        actionText = "Retry",
        isRetryable = true
    )
    
    data class NetworkTimeout(val context: ErrorContext) : AppError(
        title = "Request Timeout",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Your reading is taking too long. Please try again."
            ErrorContext.ASTROLOGY_DATA -> "Planetary data is taking too long to load."
            else -> "Request timed out. Please try again."
        },
        actionText = "Retry",
        isRetryable = true
    )
    
    data class AuthenticationError(val context: ErrorContext) : AppError(
        title = "Authentication Failed",
        message = when (context) {
            ErrorContext.CLOUD_SYNC -> "Session expired. Please sign in again to sync your data."
            ErrorContext.SUBSCRIPTION -> "Please sign in to manage your subscription."
            else -> "Authentication error. Please sign in again."
        },
        actionText = "Sign In",
        isRetryable = false
    )
    
    data class RateLimitError(val context: ErrorContext) : AppError(
        title = "Too Many Requests",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "You're asking too quickly! Take a breath and try again in a moment."
            ErrorContext.ASTROLOGY_DATA -> "Too many requests. Please wait a moment."
            else -> "Rate limit reached. Please wait a moment and try again."
        },
        actionText = "OK",
        isRetryable = true
    )
    
    data class ServerError(val context: ErrorContext) : AppError(
        title = "Service Unavailable",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Your reading is temporarily unavailable. Try again soon."
            ErrorContext.ASTROLOGY_DATA -> "Astrological services are temporarily down. Try again soon."
            else -> "Service temporarily unavailable. Please try again later."
        },
        actionText = "Try Later",
        isRetryable = true
    )
    
    data class InsufficientTokens(val required: Int, val available: Int) : AppError(
        title = "Not Enough Credits",
        message = "You need $required credits but only have $available. Get more credits or upgrade to Premium.",
        actionText = "Get Credits",
        isRetryable = false
    )
    
    data class SubscriptionError(val details: String? = null) : AppError(
        title = "Subscription Issue",
        message = details ?: "Unable to process subscription. Please try again or contact support.",
        actionText = "Retry",
        isRetryable = true
    )
    
    data class DataValidationError(val field: String) : AppError(
        title = "Invalid Data",
        message = "Please check your $field and try again.",
        actionText = "OK",
        isRetryable = false
    )
    
    data class CloudSyncError(val details: String? = null) : AppError(
        title = "Sync Failed",
        message = details ?: "Unable to sync your data with the cloud. Your local data is safe.",
        actionText = "Retry Sync",
        isRetryable = true
    )
    
    data class UnknownError(val context: ErrorContext, val details: String? = null) : AppError(
        title = "Something Went Wrong",
        message = details ?: "An unexpected error occurred. Please try again.",
        actionText = "Retry",
        isRetryable = true
    )
}

/**
 * Result wrapper for operations that can fail
 */
sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val error: AppError) : Result<Nothing>()
    
    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }
    
    fun isSuccess(): Boolean = this is Success
    fun isError(): Boolean = this is Error
}

/**
 * Retry mechanism with exponential backoff
 */
class RetryPolicy(
    private val maxAttempts: Int = 3,
    private val initialDelayMs: Long = 1000,
    private val maxDelayMs: Long = 10000,
    private val factor: Double = 2.0
) {
    suspend fun <T> execute(block: suspend (attempt: Int) -> T): T {
        var currentDelay = initialDelayMs
        var lastException: Exception? = null
        
        repeat(maxAttempts) { attempt ->
            try {
                return block(attempt + 1)
            } catch (e: Exception) {
                lastException = e
                if (attempt < maxAttempts - 1) {
                    kotlinx.coroutines.delay(currentDelay)
                    currentDelay = (currentDelay * factor).toLong().coerceAtMost(maxDelayMs)
                }
            }
        }
        
        throw lastException ?: Exception("Retry failed after $maxAttempts attempts")
    }
}
