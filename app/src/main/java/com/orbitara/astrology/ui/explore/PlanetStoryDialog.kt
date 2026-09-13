package com.orbitara.astrology.ui.explore

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.PlanetTransitStory
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlanetStoryDialog(
    stories: List<PlanetTransitStory>,
    initialIndex: Int,
    isPremiumUser: Boolean,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { stories.size })
    val coroutineScope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        // Swipe down to dismiss (only if significant downward vertical drag)
                        if (dragAmount > 25f) {
                            change.consume()
                            onDismiss()
                        }
                    }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val story = stories.getOrNull(page) ?: return@HorizontalPager
                val isLocked = story.isPremium && !isPremiumUser
                
                // Only play story if it's the active page and not locked
                val isActivePage = pagerState.currentPage == page
                
                StoryPage(
                    story = story,
                    isLocked = isLocked,
                    isActive = isActivePage,
                    onNext = {
                        if (page < stories.size - 1) {
                            coroutineScope.launch { pagerState.animateScrollToPage(page + 1) }
                        } else {
                            onDismiss()
                        }
                    },
                    onPrevious = {
                        if (page > 0) {
                            coroutineScope.launch { pagerState.animateScrollToPage(page - 1) }
                        }
                    },
                    onDismiss = onDismiss,
                    onUnlockPro = {
                        onDismiss()
                        SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Planetary Story"))
                    }
                )
            }
        }
    }
}

@Composable
fun StoryPage(
    story: PlanetTransitStory,
    isLocked: Boolean,
    isActive: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit,
    onUnlockPro: () -> Unit
) {
    var currentSlideIndex by remember { mutableIntStateOf(0) }
    val slideCount = story.slides.size

    var progressTicks by remember { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = progressTicks,
        animationSpec = tween(50),
        label = "progress"
    )

    // Reset slide index when page becomes active or inactive
    LaunchedEffect(isActive) {
        if (!isActive) {
            currentSlideIndex = 0
            progressTicks = 0f
        }
    }

    LaunchedEffect(currentSlideIndex, isPaused, isActive, isLocked) {
        if (isActive && !isPaused && !isLocked) {
            val slideDurationMs = 5000L
            val tickIntervalMs = 50L
            val remainingTicks = ((1f - progressTicks) * (slideDurationMs / tickIntervalMs)).toInt()
            
            for (i in 0 until remainingTicks) {
                delay(tickIntervalMs)
                progressTicks += 1f / (slideDurationMs / tickIntervalMs)
            }
            
            if (progressTicks >= 0.99f) {
                progressTicks = 0f
                if (currentSlideIndex < slideCount - 1) {
                    currentSlideIndex++
                } else {
                    onNext()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Hyper-realistic background image
        if (story.backgroundImageRes != 0) {
            Image(
                painter = painterResource(id = story.backgroundImageRes),
                contentDescription = "Cosmic Background",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isLocked) Modifier.blur(25.dp) else Modifier)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF090B10))
            )
        }

        // Dim overlay to make text readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isLocked) (if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) 0.92f else 0.6f) else 0.4f))
        )

        // Main Content Area
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Segmented Progress Indicators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in 0 until slideCount) {
                    val barProgress = when {
                        isLocked -> 0f
                        i < currentSlideIndex -> 1f
                        i == currentSlideIndex -> animatedProgress
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(barProgress)
                                .background(Color.White)
                        )
                    }
                }
            }

            // Header details (Planet Name + Placement + Close Cross)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = story.symbol,
                        fontSize = 20.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = story.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                        )
                        if (story.isPremium) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(AccentIvory)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "PRO",
                                    color = Color.Black,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = story.placement,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Close indicator
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDismiss() }
                        .padding(8.dp)
                        .size(22.dp)
                )
            }

            // Interactive zone / Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (!isLocked) {
                    // Tap / Hold Gestures for unlocked stories
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = { offset ->
                                        isPaused = true
                                        try {
                                            awaitRelease()
                                        } finally {
                                            isPaused = false
                                        }
                                    },
                                    onTap = { offset ->
                                        val isRightSide = offset.x > size.width / 2
                                        if (isRightSide) {
                                            progressTicks = 0f
                                            if (currentSlideIndex < slideCount - 1) {
                                                currentSlideIndex++
                                            } else {
                                                onNext()
                                            }
                                        } else {
                                            progressTicks = 0f
                                            if (currentSlideIndex > 0) {
                                                currentSlideIndex--
                                            } else {
                                                onPrevious()
                                            }
                                        }
                                    }
                                )
                            }
                    )

                    // Unlocked Story Text Content
                    val currentSlide = story.slides.getOrNull(currentSlideIndex) ?: story.slides.firstOrNull()
                    if (currentSlide != null) {
                        Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 40.dp, start = 16.dp, end = 16.dp),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = currentSlide.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = currentSlide.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            lineHeight = 26.sp,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                    // Premium Locked Overlay
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Premium",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = "Premium Transit",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Unlock deep cosmic insights for ${story.name} and all other planetary transits.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = onUnlockPro,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentIvory),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.height(56.dp).padding(horizontal = 32.dp).fillMaxWidth()
                        ) {
                            Text(
                                text = "Unlock Orbitara Premium",
                                color = Color.Black,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
