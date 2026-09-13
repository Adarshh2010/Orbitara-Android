package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.orbitara.astrology.ui.components.SacredNumerologySeal
import com.orbitara.astrology.ui.components.cosmicPressable

@Composable
fun SoulMetricsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler(onBack = onBack)

    // Fail-safe numerology computation: 100% offline-resilient, never crashes
    val metrics = remember(userProfile) {
        try {
            realNumerologySlides(userProfile)
        } catch (e: Exception) {
            fallbackNumerologySlides()
        }
    }

    val pageCount = metrics.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })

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
                text = "Discover the sacred numerological frequencies shaping your existence.",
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
            } else {
                // Swipeable Carousel of Numerology Archetypes with safe auto-sizing
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 400.dp, max = 460.dp)
                ) { page ->
                    val slide = metrics.getOrNull(page) ?: metrics.firstOrNull() ?: return@HorizontalPager
                    MetricCard(slide = slide)
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Carousel Indicator Dots
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    val safeCurrentPage = pagerState.currentPage.coerceIn(0, metrics.lastIndex.coerceAtLeast(0))
                    repeat(metrics.size) { iteration ->
                        val isSelected = safeCurrentPage == iteration
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) AccentGold else CardBackgroundElevated)
                                .size(if (isSelected) 8.dp else 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Robust horizontal scroll rail that never crashes with nested scrolling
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
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackground)
            .border(1.dp, SeparatorColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = slide.title.uppercase(),
                style = OrbitaraEyebrow,
                color = AccentGold,
                letterSpacing = 1.8.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            SacredNumerologySeal(
                number = slide.number,
                size = 88.dp,
                primaryColor = AccentGold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = slide.subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = slide.description,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                fontSize = 13.sp
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardBackgroundElevated)
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "THE ESOTERIC SIGNIFICANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = slide.didYouKnow,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

// ── Explore Deeper rail with safe horizontal scroll ─────────────────────────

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
                label = "Full Numerology",
                hint = "Your number chart",
                icon = Icons.Rounded.Numbers,
                accent = AccentGold,
                category = "Numerology",
                question = "Give me a complete numerology reading based on my Life Path, Soul Urge, and Destiny numbers — what do they reveal about my purpose and the road ahead?",
            ),
            ExploreDestination(
                label = "Soul Urge",
                hint = "Heart's true desire",
                icon = Icons.Rounded.Favorite,
                accent = AccentPurple,
                category = "Soul Urge",
                question = "What does my Soul Urge number reveal about my deepest desires and what truly motivates me beneath the surface?",
            ),
            ExploreDestination(
                label = "Destiny Calling",
                hint = "Vocation & potential",
                icon = Icons.Rounded.Public,
                accent = AccentBlue,
                category = "Numerology",
                question = "Explain my Destiny number in depth — the calling, talents, and opportunities it points me toward, and how to make the most of them.",
            ),
            ExploreDestination(
                label = "Lucky Gemstone",
                hint = "Resonant crystals",
                icon = Icons.Rounded.Diamond,
                accent = AccentGold,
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
                label = "Hand & Palm Lines",
                hint = "The 4 life lines",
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

        // Using safe Row with horizontalScroll to completely eliminate nested LazyRow crashes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            destinations.forEach { destination ->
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

private fun fallbackNumerologySlides(): List<MetricSlide> = listOf(
    MetricSlide(
        title = "Life Path Number",
        number = "7",
        subtitle = "The Seeker & Philosopher",
        description = "You are guided by a profound intellectual intuition and a desire to understand the deeper universal laws governing human existence.",
        didYouKnow = "Number 7 is the sacred frequency of contemplation, spiritual depth, and truth discernment."
    ),
    MetricSlide(
        title = "Soul Urge Number",
        number = "9",
        subtitle = "The Humanitarian Idealist",
        description = "Beneath the surface, your heart craves leaving the world more conscious and compassionate than you found it.",
        didYouKnow = "Derived from the vowels in your name, representing your core emotional driving force."
    ),
    MetricSlide(
        title = "Destiny Number",
        number = "1",
        subtitle = "The Sovereign Leader",
        description = "Your vocation calls you to pioneer untrod paths, trust your autonomy, and lead others through example.",
        didYouKnow = "Calculated from all consonants and vowels in your full name, outlining your life's destination."
    )
)

private fun realNumerologySlides(userProfile: UserProfile): List<MetricSlide> {
    val day = if (userProfile.birthDay in 1..31) userProfile.birthDay else 14
    val month = if (userProfile.birthMonth in 1..12) userProfile.birthMonth else 7
    val year = userProfile.birthYear.toIntOrNull()?.takeIf { it in 1900..2030 } ?: 1995

    val lifePath = calculateLifePath(day, month, year).coerceAtLeast(1)
    val destiny = calculateDestiny(userProfile.name).coerceAtLeast(1)
    val soulUrge = calculateSoulUrge(userProfile.name).coerceAtLeast(1)

    val lifePathDesc = getLifePathDescription(lifePath)
    val lifePathSubtitle = lifePathDesc.substringBefore(".").removePrefix("The ").trim().ifEmpty { "Leader" }

    return listOf(
        MetricSlide(
            title = "Life Path Number",
            number = lifePath.toString(),
            subtitle = lifePathSubtitle,
            description = lifePathDesc,
            didYouKnow = "Calculated by reducing your birth date ($day/$month/$year). It represents the central blueprint and primary lessons of your lifetime."
        ),
        MetricSlide(
            title = "Soul Urge Number",
            number = soulUrge.toString(),
            subtitle = "Your Heart's Deepest Desire",
            description = getSoulUrgeDescription(soulUrge),
            didYouKnow = "Derived from the resonant vowels in your name. It reveals what you truly crave beneath public persona and social conditioning."
        ),
        MetricSlide(
            title = "Destiny Number",
            number = destiny.toString(),
            subtitle = "Your Sovereign Calling",
            description = getDestinyDescription(destiny),
            didYouKnow = "Synthesized from every letter in your full name. It illuminates the specific vocation and talents you are equipped to master."
        )
    )
}

private fun reduceToSingleDigitOrMaster(n: Int): Int {
    var num = kotlin.math.abs(n)
    if (num == 0) return 1
    var guard = 0
    while (num > 9 && num != 11 && num != 22 && num != 33 && guard < 10) {
        var sum = 0
        var temp = num
        while (temp > 0) {
            sum += temp % 10
            temp /= 10
        }
        num = if (sum <= 0) 1 else sum
        guard++
    }
    return num.coerceAtLeast(1)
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
    val sum = name.uppercase().filter { it.isLetter() }.sumOf { numerologyMap[it] ?: 1 }
    return reduceToSingleDigitOrMaster(if (sum <= 0) 1 else sum)
}

private fun calculateSoulUrge(name: String): Int {
    if (name.isBlank()) return 2
    val vowels = setOf('A', 'E', 'I', 'O', 'U', 'Y')
    val numerologyMap = mapOf(
        'A' to 1, 'E' to 5, 'I' to 9, 'O' to 6, 'U' to 3, 'Y' to 7
    )
    val letters = name.uppercase().filter { it in vowels }
    if (letters.isEmpty()) return 2
    val sum = letters.sumOf { numerologyMap[it] ?: 1 }
    return reduceToSingleDigitOrMaster(if (sum <= 0) 2 else sum)
}

private fun getLifePathDescription(number: Int): String {
    return when (number) {
        1 -> "The Independent Pioneer. You are destined to initiate original ventures, embrace self-reliance, and lead with quiet certainty."
        2 -> "The Harmonic Mediator. You bring balance and emotional cohesion through high empathy, patience, and collaborative wisdom."
        3 -> "The Luminous Communicator. You channel creative inspiration, expressive optimism, and the ability to elevate collective spirits."
        4 -> "The Master Builder. You construct durable foundations through disciplined craftsmanship, practical loyalty, and methodic dedication."
        5 -> "The Sovereign Adventurer. You embody dynamic evolution, adaptability, and the courage to explore uncharted frontiers of life."
        6 -> "The Sacred Caregiver. You protect community and family harmony through deep responsibility, aesthetic grace, and unselfish service."
        7 -> "The Mystical Seeker. You possess penetrating analytical and intuitive vision, delving into life's esoteric and scientific mysteries."
        8 -> "The Sovereign Strategist. You are equipped to master material abundance, executive stewardship, and long-term legacy building."
        9 -> "The Universal Humanitarian. You carry global compassion, philosophical wisdom, and the grace to release the old for the collective good."
        11 -> "The Intuitive Illuminator. A master vibration bringing visionary spiritual insight, electric intuition, and inspirational leadership."
        22 -> "The Cosmic Architect. A master vibration turning transcendent ideals into tangible, large-scale structures that serve generations."
        33 -> "The Compassionate Master Teacher. A master vibration devoted to spiritual upliftment, emotional healing, and unconditional grace."
        else -> "A unique, multidimensional signature guiding your spiritual evolution."
    }
}

private fun getDestinyDescription(number: Int): String {
    return when (number) {
        1 -> "Your path calls for establishing personal authority, trusting unverified ideas, and pioneering independent paths."
        2 -> "Your calling thrives in harmonious alliances, diplomacy, intuitive psychology, and facilitating win-win agreements."
        3 -> "Your destiny unfolds through written or spoken articulation, theatrical/artistic expression, and illuminating truth."
        4 -> "Your calling requires building stable systems, organizational rigor, and establishing institutions that endure."
        5 -> "Your destiny expands through progressive ideas, travel, cross-cultural connections, and catalytic change."
        6 -> "Your calling centers on healing, mentorship, creating sanctuaries of beauty, and nurturing human potential."
        7 -> "Your destiny is that of the specialized scholar, investigative researcher, or contemplative philosophical teacher."
        8 -> "Your calling aligns with large-scale finance, ethical authority, commercial enterprise, and material sovereignty."
        9 -> "Your destiny lies in selfless global contributions, arts, environmental stewardship, or spiritual philosophy."
        11 -> "Your master calling is to act as an antenna for higher consciousness and inspire transformative breakthroughs."
        22 -> "Your master calling is to manifest monumental, practical dreams that transform the material landscape."
        33 -> "Your master calling is to embody universal compassion, healing deep emotional wounds across communities."
        else -> "Your destiny invites you to synthesize all your gifts into an authentic, sovereign life expression."
    }
}

private fun getSoulUrgeDescription(number: Int): String {
    return when (number) {
        1 -> "Beneath external accomplishments, you desire unconditional autonomy and the freedom to forge your own direction."
        2 -> "Your inner heart longs for peaceful communion, profound emotional safety, and a loyal partner who honors your softness."
        3 -> "Your soul hungers for joyful creative expression, being genuinely seen and appreciated for your unique warmth."
        4 -> "At root, your spirit craves predictability, order, loyal consistency, and a tangible sanctuary called home."
        5 -> "Your inner nature desires unconstrained freedom of movement, sensory exploration, and liberation from rigid routines."
        6 -> "Your deepest longing is to cherish and be cherished, establishing an environment filled with beauty, warmth, and peace."
        7 -> "Your soul desires sacred solitary space, deep philosophical contemplation, and immersion in timeless truth."
        8 -> "Beneath everything, you desire self-determination, material freedom, and the power to protect those you love."
        9 -> "Your heart's desire is universal resonance—knowing that your brief time on Earth made a lasting, compassionate difference."
        11 -> "Your soul hungers to live in alignment with higher intuition and to help awaken the consciousness of your peers."
        22 -> "Your inner spirit longs to build lasting physical or intellectual structures that stand the test of centuries."
        33 -> "Your deepest desire is to serve as a beacon of selfless love, soothing suffering wherever you walk."
        else -> "Your soul urge represents your purest, unconditioned emotional longing."
    }
}
