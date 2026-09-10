package com.orbitara.astrology.ui.premium

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityReportService
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.EnergyLove
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.premium.PurchaseResultBanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val isUnlocked = SubscriptionManager.canOpenCompatibilityReport || SubscriptionManager.isPremiumUser.value
    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val rawPrice = PricingFormatter.oneTimePrice(reportPackage)
    val price = if (rawPrice == PricingFormatter.PRICE_PENDING || rawPrice.isBlank()) "$9.99" else rawPrice

    LaunchedEffect(isUnlocked) {
        AnalyticsManager.logScreenView(
            if (isUnlocked) "Paywall_ExtraReport" else "Paywall_CompatibilityUpsell",
            "CompatibilityReportPaywall",
        )
    }

    LaunchedEffect(purchaseResult, isUnlocked) {
        if (purchaseResult is PurchaseResult.Success && isUnlocked) {
            billingManager?.consumePurchaseResult()
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val userProfile = remember { com.orbitara.astrology.data.UserManager.loadProfile(context) }
    val partnerProfile = remember { com.orbitara.astrology.data.PartnerManager.getPartner(context) }

    val actualUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "You"
    val actualPartnerName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Your Person"
    val actualUserSign = userProfile?.zodiacSign?.name ?: "Leo"
    val actualPartnerSign = partnerProfile?.zodiacSign?.name ?: "Libra"
    val actualUserBirthDate = if (userProfile != null && userProfile.birthDay > 0) {
        "${userProfile.birthDay} ${monthName(userProfile.birthMonth)} ${userProfile.birthYear}"
    } else "15 August 1996"
    val actualPartnerBirthDate = if (partnerProfile != null && partnerProfile.birthDay > 0) {
        "${partnerProfile.birthDay} ${monthName(partnerProfile.birthMonth)} ${partnerProfile.birthYear}"
    } else "7 October 1995"

    var sampleData by remember { mutableStateOf<com.orbitara.astrology.data.CompatibilityReportData?>(null) }

    LaunchedEffect(actualUserName, actualPartnerName) {
        val previewReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userProfile?.birthDay ?: 15,
            userMonth = userProfile?.birthMonth ?: 8,
            partnerDay = partnerProfile?.birthDay ?: 7,
            partnerMonth = partnerProfile?.birthMonth ?: 10,
        )
        val teaserInsight = CompatibilityEngine.teaser(actualPartnerName, previewReading)
        sampleData = CompatibilityReportService.assemble(
            userName = actualUserName,
            partnerName = actualPartnerName,
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userBirthDate = actualUserBirthDate,
            partnerBirthDate = actualPartnerBirthDate,
            reading = previewReading,
            aiInsight = "$teaserInsight How your two charts align reveals a rare gravitational pull—balancing lessons you learn together with a deep, effortless understanding.",
        )
    }

    val pagerState = rememberPagerState(pageCount = { 4 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        if (sampleData != null) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageNumber = pageIndex + 1
                val isLocked = pageNumber > 1 && !isUnlocked

                FullScreenPdfPageRenderer(
                    pageNumber = pageNumber,
                    reportData = sampleData!!,
                    isLocked = isLocked,
                    isProcessing = isProcessing,
                    price = price,
                    onUnlock = {
                        if (!isProcessing) {
                            haptic.play(HapticFeedbackType.Medium)
                            billingManager?.purchaseCompatibilityReport()
                        }
                    }
                )
            }
        } else {
            CircularProgressIndicator(
                color = EnergyLove,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Pager Indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == idx) Color.White else Color.White.copy(alpha = 0.3f))
                )
            }
        }

        // Close Button
        IconButton(
            onClick = {
                haptic.play(HapticFeedbackType.Light)
                onDismiss()
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Close",
                tint = Color.White
            )
        }
        
        PurchaseResultBanner(
            result = purchaseResult,
            onDismiss = { billingManager?.consumePurchaseResult() },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp)
        )
    }
}

@Composable
private fun FullScreenPdfPageRenderer(
    pageNumber: Int,
    reportData: com.orbitara.astrology.data.CompatibilityReportData,
    isLocked: Boolean,
    isProcessing: Boolean,
    price: String,
    onUnlock: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val density = LocalDensity.current
    val widthPx = with(density) { screenWidth.toPx() }.toInt().coerceAtMost(1600)

    var bitmap by remember(reportData, widthPx, pageNumber) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(reportData, widthPx, pageNumber) {
        if (bitmap == null && !isLocked) {
            bitmap = withContext(Dispatchers.IO) {
                CompatibilityPrintRenderer.renderPreview(reportData, PosterStock.Midnight, widthPx, pageNumber)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (isLocked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Page $pageNumber is locked",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(32.dp))
                
                Box(
                    modifier = Modifier
                        .height(56.dp)
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(Brush.horizontalGradient(listOf(EnergyLove, AccentPurple)))
                        .clickable(enabled = !isProcessing) { onUnlock() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Unlock Full Report • $price",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                    }
                }
            }
        } else {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Page $pageNumber",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                CircularProgressIndicator(color = EnergyLove, modifier = Modifier.size(32.dp))
            }
        }
    }
}

private fun monthName(month: Int): String {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return months.getOrNull(month - 1) ?: "January"
}
