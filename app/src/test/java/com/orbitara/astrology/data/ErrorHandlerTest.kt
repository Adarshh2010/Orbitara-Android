package com.orbitara.astrology.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ErrorHandlerTest {
    
    @Before
    fun setup() {
        ErrorHandler.clearError()
    }
    
    @Test
    fun `handleException with timeout creates NetworkTimeout error`() = runTest {
        val exception = SocketTimeoutException("Request timed out")
        val error = ErrorHandler.handleException(exception, ErrorContext.AI_GENERATION)
        
        assertTrue(error is AppError.NetworkTimeout)
        assertEquals("That took longer than expected.", error.title)
        assertTrue(error.isRetryable)
    }
    
    @Test
    fun `handleException with network error creates NetworkError`() = runTest {
        val exception = IOException("Network connection failed")
        val error = ErrorHandler.handleException(exception, ErrorContext.ASTROLOGY_DATA)
        
        assertTrue(error is AppError.NetworkError)
        assertEquals("The sky went quiet for a second.", error.title)
        assertTrue(error.isRetryable)
    }
    
    @Test
    fun `handleException with 401 creates AuthenticationError`() = runTest {
        val exception = Exception("401 Unauthorized")
        val error = ErrorHandler.handleException(exception, ErrorContext.CLOUD_SYNC)
        
        assertTrue(error is AppError.AuthenticationError)
        assertEquals("We couldn't verify who you are.", error.title)
        assertFalse(error.isRetryable)
    }
    
    @Test
    fun `handleException with 429 creates RateLimitError`() = runTest {
        val exception = Exception("429 Too Many Requests")
        val error = ErrorHandler.handleException(exception, ErrorContext.AI_GENERATION)
        
        assertTrue(error is AppError.RateLimitError)
        assertEquals("Too many questions at once.", error.title)
        assertTrue(error.isRetryable)
    }
    
    @Test
    fun `showError updates currentError state`() = runTest {
        val error = AppError.NetworkError(ErrorContext.GENERAL)
        ErrorHandler.showError(error)
        
        assertEquals(error, ErrorHandler.currentError.value)
    }
    
    @Test
    fun `clearError resets currentError state`() = runTest {
        val error = AppError.NetworkError(ErrorContext.GENERAL)
        ErrorHandler.showError(error)
        ErrorHandler.clearError()
        
        assertNull(ErrorHandler.currentError.value)
    }
    
    @Test
    fun `RetryPolicy executes successfully on first attempt`() = runTest {
        val policy = RetryPolicy(maxAttempts = 3)
        var callCount = 0
        
        val result = policy.execute { attempt ->
            callCount++
            "success"
        }
        
        assertEquals("success", result)
        assertEquals(1, callCount)
    }
    
    @Test
    fun `RetryPolicy retries on failure`() = runTest {
        val policy = RetryPolicy(
            maxAttempts = 3,
            initialDelayMs = 10,
            factor = 1.5
        )
        var callCount = 0
        
        try {
            policy.execute<String> { attempt ->
                callCount++
                if (attempt < 3) throw Exception("Temporary failure")
                "success"
            }
        } catch (e: Exception) {
            // Expected on last attempt
        }
        
        assertEquals(3, callCount)
    }
}
