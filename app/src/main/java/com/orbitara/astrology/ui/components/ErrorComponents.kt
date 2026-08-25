package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.orbitara.astrology.data.AppError
import com.orbitara.astrology.data.ErrorHandler
import com.orbitara.astrology.theme.*
import kotlinx.coroutines.delay

/**
 * Global error display that observes ErrorHandler
 */
@Composable
fun GlobalErrorHandler(
    onRetry: ((AppError) -> Unit)? = null,
    onDismiss: () -> Unit = { ErrorHandler.clearError() }
) {
    val currentError by ErrorHandler.currentError.collectAsState()
    
    currentError?.let { error ->
        ErrorDialog(
            error = error,
            onRetry = { onRetry?.invoke(error) ?: ErrorHandler.clearError() },
            onDismiss = onDismiss
        )
    }
}

/**
 * Error dialog with context-aware messaging
 */
@Composable
fun ErrorDialog(
    error: AppError,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SystemDarkBackground,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 320.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Error icon
                val icon = when (error) {
                    is AppError.NetworkError, is AppError.NetworkTimeout -> Icons.Rounded.CloudOff
                    is AppError.AuthenticationError -> Icons.Rounded.Lock
                    is AppError.RateLimitError -> Icons.Rounded.Warning
                    is AppError.ServerError -> Icons.Rounded.ErrorOutline
                    is AppError.InsufficientTokens -> Icons.Rounded.AccountBalanceWallet
                    is AppError.SubscriptionError -> Icons.Rounded.CardMembership
                    else -> Icons.Rounded.Error
                }
                
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = AccentOrange
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Title
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AccentIvory,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Message
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dismiss button
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = AccentIvory
                        )
                    ) {
                        Text("Dismiss")
                    }
                    
                    // Action button
                    if (error.actionText != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                if (error.isRetryable) {
                                    onRetry()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentOrange,
                                contentColor = SystemDarkBackground
                            )
                        ) {
                            Text(error.actionText)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inline error message for forms and inputs
 */
@Composable
fun InlineErrorMessage(
    message: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = AccentOrange.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = AccentOrange,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = AccentOrange
        )
    }
}

/**
 * Toast-style snackbar notification
 */
@Composable
fun ErrorSnackbar(
    message: String,
    isVisible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        Snackbar(
            modifier = Modifier.padding(16.dp),
            containerColor = SystemDarkBackground,
            contentColor = AccentIvory,
            action = {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss", color = AccentOrange)
                }
            }
        ) {
            Text(message)
        }
    }
    
    // Auto-dismiss after 5 seconds
    LaunchedEffect(isVisible) {
        if (isVisible) {
            delay(5000)
            onDismiss()
        }
    }
}

/**
 * Empty state with error illustration
 */
@Composable
fun EmptyStateError(
    title: String,
    message: String,
    icon: ImageVector = Icons.Rounded.ErrorOutline,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = LabelSecondary.copy(alpha = 0.5f)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AccentIvory,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            textAlign = TextAlign.Center
        )
        
        if (actionText != null && onAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentOrange,
                    contentColor = SystemDarkBackground
                )
            ) {
                Text(actionText)
            }
        }
    }
}

/**
 * Loading state with error fallback
 */
@Composable
fun <T> LoadingState(
    isLoading: Boolean,
    error: AppError?,
    data: T?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    loadingContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AccentOrange)
        }
    },
    content: @Composable (T) -> Unit
) {
    when {
        isLoading -> loadingContent()
        error != null -> {
            EmptyStateError(
                title = error.title,
                message = error.message,
                actionText = if (error.isRetryable) "Try Again" else null,
                onAction = if (error.isRetryable) onRetry else null,
                modifier = modifier
            )
        }
        data != null -> content(data)
        else -> {
            EmptyStateError(
                title = "No Data",
                message = "Nothing to display here yet.",
                modifier = modifier
            )
        }
    }
}
