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
        title = "The sky went quiet for a second.",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "We couldn't reach your reading. Check your connection."
            ErrorContext.ASTROLOGY_DATA -> "Planetary data needs a connection to load."
            ErrorContext.CLOUD_SYNC -> "Your data couldn't sync right now."
            else -> "Check your connection and try again."
        },
        actionText = "Try again",
        isRetryable = true
    )
    
    data class NetworkTimeout(val context: ErrorContext) : AppError(
        title = "That took longer than expected.",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Your reading is still out there. Try again."
            ErrorContext.ASTROLOGY_DATA -> "The planetary data took too long to arrive."
            else -> "Something slowed down. Try once more."
        },
        actionText = "Try again",
        isRetryable = true
    )
    
    data class AuthenticationError(val context: ErrorContext) : AppError(
        title = "We couldn't verify who you are.",
        message = when (context) {
            ErrorContext.CLOUD_SYNC -> "Your session expired. Sign in again to sync."
            ErrorContext.SUBSCRIPTION -> "Sign in to manage your subscription."
            else -> "Try signing in again."
        },
        actionText = "Sign in",
        isRetryable = false
    )
    
    data class RateLimitError(val context: ErrorContext) : AppError(
        title = "Too many questions at once.",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Give it a moment. The sky isn't going anywhere."
            ErrorContext.ASTROLOGY_DATA -> "Too many requests. A moment, then try again."
            else -> "Slow down a little. Try again shortly."
        },
        actionText = "OK",
        isRetryable = true
    )
    
    data class ServerError(val context: ErrorContext) : AppError(
        title = "Something shifted unexpectedly.",
        message = when (context) {
            ErrorContext.AI_GENERATION -> "Your reading is temporarily out of reach."
            ErrorContext.ASTROLOGY_DATA -> "The data source is briefly unavailable."
            else -> "We're looking into it. Try again shortly."
        },
        actionText = "Try later",
        isRetryable = true
    )
    
    data class InsufficientTokens(val required: Int, val available: Int) : AppError(
        title = "You've used your questions for now.",
        message = "You need $required ${if (required == 1) "question" else "questions"} but have $available. Upgrade to Pro or add questions.",
        actionText = "See options",
        isRetryable = false
    )
    
    data class SubscriptionError(val details: String? = null) : AppError(
        title = "Something didn't go through.",
        message = details ?: "We couldn't process that. Try again or reach out to support.",
        actionText = "Try again",
        isRetryable = true
    )
    
    data class DataValidationError(val field: String) : AppError(
        title = "Something doesn't look right.",
        message = "Check your $field and try again.",
        actionText = "OK",
        isRetryable = false
    )
    
    data class CloudSyncError(val details: String? = null) : AppError(
        title = "Your data couldn't sync.",
        message = details ?: "Everything local is safe. We'll try again.",
        actionText = "Try again",
        isRetryable = true
    )
    
    data class UnknownError(val context: ErrorContext, val details: String? = null) : AppError(
        title = "Something didn't work.",
        message = details ?: "Try again — it usually does.",
        actionText = "Try again",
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
