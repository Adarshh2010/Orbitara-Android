package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.cosmicPressable

@Composable
fun SoulMetricsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Compute the three core numbers immediately from birth data — no API call needed,
    // deterministic, always available even offline.
    val initialSlides = remember(userProfile) { realNumerologySlides(userProfile) }
    var metrics by remember { mutableStateOf(initialSlides) }

    LaunchedEffect(userProfile) {
        // Try Claude for richer, personalized commentary on the already-computed numbers.
        // On failure we keep the deterministic numerology slides shown from the start.
        val response = com.orbitara.astrology.data.ClaudeApiClient.getSoulMetrics(userProfile)
        if (response != null) {
            val enhanced = parseMetricSlides(response)
            if (enhanced != null) metrics = enhanced
        }
    }

    val pagerState = rememberPagerState(pageCount = { if (metrics.isEmpty()) 1 else metrics.size })

    Box(modifier = modifier.fillMaxSize().background(BackgroundDark)) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = LabelSecondary, modifier = Modifier.size(24.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentIvory.copy(alpha = 0.12f))
                        .border(0.5.dp, AccentIvory.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "SUPER+",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentIvory,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Soul Metrics",
                style = MaterialTheme.typography.displaySmall,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Discover the numerological frequencies shaping your existence.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (metrics.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(300.dp).padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Your general soul metrics are being prepared.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            } else if (metrics.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxWidth().height(420.dp)
                ) { page ->
                    val slide = metrics.getOrNull(page) ?: metrics.firstOrNull()
                    if (slide != null) {
                        MetricCard(slide = slide)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    val safeCurrentPage = pagerState.currentPage.coerceIn(0, (metrics.size - 1).coerceAtLeast(0))
                    repeat(metrics.size) { iteration ->
                        val color = if (safeCurrentPage == iteration) AccentIvory else CardBackgroundElevated
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(color)
                                .size(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                ExploreDeeperRail(onOpen = { category, question ->
                    SubscriptionManager.autoCategory.value = category
                    onAskQuestion(question)
                })

                Spacer(modifier = Modifier.height(110.dp))
            }
        }
    }
}

@Composable
private fun MetricCard(slide: MetricSlide) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackground)
            .border(1.dp, SeparatorColor.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = slide.title.uppercase(),
                style = OrbitaraEyebrow,
                color = AccentBlue,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(CardBackgroundElevated)
                    .border(1.dp, AccentIvory.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slide.number,
                    style = MaterialTheme.typography.serifDisplayLarge,
                    color = AccentIvory,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Normal
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = slide.subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = slide.description,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp
            )
            
            Spacer(modifier = Modifier.height(14.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentBlue.copy(alpha = 0.1f))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "Did you know?",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentIvory,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = slide.didYouKnow,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

// ── Explore Deeper rail ─────────────────────────────────────────────────────
// A horizontal set of premium cards shown beneath every numerology report. Each
// opens a private chat pre-loaded with the correct category + a tailored question,
// so the conversation starts with the right system context already applied.

private data class ExploreDestination(
    val label: String,
    val hint: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val category: String,
    val question: String,
)

@Composable
private fun ExploreDeeperRail(onOpen: (category: String, question: String) -> Unit) {
    val destinations = remember {
        listOf(
            ExploreDestination(
                label = "Explore Numerology",
                hint = "Your full number chart",
                icon = Icons.Rounded.Numbers,
                accent = AccentBlue,
                category = "Numerology",
                question = "Give me a complete numerology reading based on my Life Path, Soul Urge, and Destiny numbers — what do they reveal about my purpose and the road ahead?",
            ),
            ExploreDestination(
                label = "Soul Urge",
                hint = "Your heart's desire",
                icon = Icons.Rounded.Favorite,
                accent = AccentPurple,
                category = "Soul Urge",
                question = "What does my Soul Urge number reveal about my deepest desires and what truly motivates me beneath the surface?",
            ),
            ExploreDestination(
                label = "Destiny Number",
                hint = "Your life's calling",
                icon = Icons.Rounded.Public,
                accent = AccentIvory,
                category = "Numerology",
                question = "Explain my Destiny number in depth — the calling, talents, and opportunities it points me toward, and how to make the most of them.",
            ),
            ExploreDestination(
                label = "Lucky Stone",
                hint = "Your power gemstone",
                icon = Icons.Rounded.Diamond,
                accent = AccentBlue,
                category = "Numerology",
                question = "Based on my numerology and birth chart, which lucky gemstone should I wear, how should I wear it, and how does it strengthen me?",
            ),
            ExploreDestination(
                label = "Compatibility",
                hint = "Who matches you",
                icon = Icons.Rounded.People,
                accent = AccentPurple,
                category = "Compatibility",
                question = "Using my numerology and zodiac, what kind of partner am I most compatible with, and which signs should I be cautious with?",
            ),
            ExploreDestination(
                label = "Palm Reading",
                hint = "Read your hands",
                icon = Icons.Rounded.BackHand,
                accent = AccentIvory,
                category = "Astrology",
                question = "Guide me through what palmistry reveals — the heart line, head line, life line, and fate line — and how they connect with my numerology.",
            ),
        )
    }

    Column {
        Text(
            text = "EXPLORE DEEPER",
            style = MaterialTheme.typography.labelMedium,
            color = LabelSecondary,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(destinations) { destination ->
                ExploreCard(destination = destination, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun ExploreCard(
    destination: ExploreDestination,
    onOpen: (category: String, question: String) -> Unit
) {
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    Column(
        modifier = Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackground)
            .border(1.dp, destination.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .cosmicPressable {
                haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Medium)
                onOpen(destination.category, destination.question)
            }
            .padding(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(destination.accent.copy(alpha = 0.14f))
                .border(1.dp, destination.accent.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = destination.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.titleSmall,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = destination.hint,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            fontSize = 12.sp
        )
    }
}

private data class MetricSlide(
    val title: String,
    val number: String,
    val subtitle: String,
    val description: String,
    val didYouKnow: String
)

private fun parseMetricSlides(response: String): List<MetricSlide>? {
    val scores = response.split("|")
    return if (scores.size >= 3) {
        listOf(
            MetricSlide(
                title = "Intuition Index",
                number = scores[0],
                subtitle = "Your Inner Knowing",
                description = "Your connection to the unseen world and subtle energies around you.",
                didYouKnow = "A high Intuition Index means you should trust your gut above all logic."
            ),
            MetricSlide(
                title = "Grounding Force",
                number = scores[1],
                subtitle = "Your Earth Connection",
                description = "Your ability to manifest spiritual energy into physical reality.",
                didYouKnow = "Grounding anchors your cosmic energy so it doesn't overwhelm your nervous system."
            ),
            MetricSlide(
                title = "Aura Resonance",
                number = scores[2],
                subtitle = "Your Energetic Field",
                description = "The strength and clarity of the energetic field you project to others.",
                didYouKnow = "Your Aura Resonance dictates how heavily your presence affects a room."
            )
        )
    } else {
        null
    }
}

private fun realNumerologySlides(userProfile: UserProfile): List<MetricSlide> {
    val lifePath = calculateLifePath(
        userProfile.birthDay.takeIf { it > 0 } ?: 1,
        userProfile.birthMonth.takeIf { it > 0 } ?: 1,
        userProfile.birthYear.toIntOrNull()?.takeIf { it > 0 } ?: 1990
    )
    val destiny = calculateDestiny(userProfile.name)
    val soulUrge = calculateSoulUrge(userProfile.name)

    val lifePathDesc = getLifePathDescription(lifePath)

    return listOf(
        MetricSlide(
            title = "Life Path Number",
            number = lifePath.toString(),
            subtitle = lifePathDesc.substringBefore(".").removePrefix("The ").trim(),
            description = lifePathDesc,
            didYouKnow = "Calculated by reducing your birth date (${userProfile.birthDay}/${userProfile.birthMonth}/${userProfile.birthYear}). It is the most important number in your chart."
        ),
        MetricSlide(
            title = "Soul Urge Number",
            number = soulUrge.toString(),
            subtitle = "Your Heart's Deepest Desire",
            description = getSoulUrgeDescription(soulUrge),
            didYouKnow = "Derived from the vowels in your name. It reveals what you truly crave beneath your public persona — your real inner motivation."
        ),
        MetricSlide(
            title = "Destiny Number",
            number = destiny.toString(),
            subtitle = "Your Life's True Calling",
            description = getDestinyDescription(destiny),
            didYouKnow = "Comes from every letter in your full name. It shows the opportunities and challenges you are destined to encounter on your path."
        )
    )
}

private fun reduceToSingleDigitOrMaster(n: Int): Int {
    var num = n
    while (num > 9 && num != 11 && num != 22 && num != 33) {
        var sum = 0
        var temp = num
        while (temp > 0) {
            sum += temp % 10
            temp /= 10
        }
        num = sum
    }
    return num
}

private fun calculateLifePath(day: Int, month: Int, year: Int): Int {
    val dayReduced = reduceToSingleDigitOrMaster(day)
    val monthReduced = reduceToSingleDigitOrMaster(month)
    val yearReduced = reduceToSingleDigitOrMaster(year)
    return reduceToSingleDigitOrMaster(dayReduced + monthReduced + yearReduced)
}

private fun calculateDestiny(name: String): Int {
    if (name.isBlank()) return 1
    val numerologyMap = mapOf(
        'A' to 1, 'J' to 1, 'S' to 1,
        'B' to 2, 'K' to 2, 'T' to 2,
        'C' to 3, 'L' to 3, 'U' to 3,
        'D' to 4, 'M' to 4, 'V' to 4,
        'E' to 5, 'N' to 5, 'W' to 5,
        'F' to 6, 'O' to 6, 'X' to 6,
        'G' to 7, 'P' to 7, 'Y' to 7,
        'H' to 8, 'Q' to 8, 'Z' to 8,
        'I' to 9, 'R' to 9
    )
    val sum = name.uppercase().filter { it.isLetter() }.sumOf { numerologyMap[it] ?: 0 }
    return reduceToSingleDigitOrMaster(sum)
}

private fun calculateSoulUrge(name: String): Int {
    if (name.isBlank()) return 1
    val vowels = setOf('A', 'E', 'I', 'O', 'U', 'Y')
    val numerologyMap = mapOf(
        'A' to 1, 'E' to 5, 'I' to 9, 'O' to 6, 'U' to 3, 'Y' to 7
    )
    val sum = name.uppercase().filter { it in vowels }.sumOf { numerologyMap[it] ?: 0 }
    return reduceToSingleDigitOrMaster(sum)
}

private fun getLifePathDescription(number: Int): String {
    return when (number) {
        1 -> "The Independent Leader. You are meant to take the initiative and pioneer new paths."
        2 -> "The Peacemaker. You bring harmony and balance into the lives of others through diplomacy."
        3 -> "The Communicator. You inspire through creative expression and joyful optimism."
        4 -> "The Builder. You establish solid foundations and value hard work and stability."
        5 -> "The Freedom Seeker. You crave adventure, change, and experiencing life to the fullest."
        6 -> "The Nurturer. You are deeply responsible and protective, finding joy in serving others."
        7 -> "The Seeker. You are a philosopher analyzing the deeper meaning of life and spirituality."
        8 -> "The Powerhouse. You are driven by ambition and meant to master material success."
        9 -> "The Humanitarian. You possess global consciousness and seek to make the world better."
        11 -> "The Illuminator. A master number bringing high spiritual intuition and enlightenment."
        22 -> "The Master Builder. You have the potential to turn grand dreams into massive realities."
        33 -> "The Master Teacher. You focus on healing and uplifting the spiritual consciousness of humanity."
        else -> "A unique energetic signature guiding you forward."
    }
}

private fun getDestinyDescription(number: Int): String {
    return "Your destiny number vibrates at $number, revealing your natural calling and the talents you must utilize to achieve your ultimate goals."
}

private fun getSoulUrgeDescription(number: Int): String {
    return "With a soul urge of $number, your innermost desires and secret motivations drive you towards fulfilling relationships and career paths."
}
