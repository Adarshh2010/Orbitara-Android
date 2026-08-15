package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import kotlinx.coroutines.launch

data class TeaserSlide(
    val title: String,
    val description: String,
)

data class TeaserCategory(
    val name: String,
    val imageRes: Int,
    val slides: List<TeaserSlide>,
    val actionText: String
)

/**
 * The upsell copy for each premium category.
 *
 * ### What this replaces
 *
 * Every one of the four categories was written to the same three-beat structure: a promise, a
 * **threat**, and a **borrowed endorsement**. Verbatim examples of the middle and last beats:
 *
 * - *"But if you choose the wrong partner, they will drain your energy. It causes stress, holds you
 *   back, and ruins your peace of mind."*
 * - *"If you don't know your numbers, you are walking in the dark. You will keep repeating the same
 *   mistakes and missing lucky moments."*
 * - *"Bill Gates built his empire with the right partner by his side. Elon Musk achieved his biggest
 *   goals during his first marriage."*
 * - *"Nikola Tesla, a genius inventor, said that numbers are the secret key to the universe."*
 * - *"Child geniuses like Mozart didn't just 'learn' to play music at age 5. They remembered what
 *   they already knew from a past life."*
 *
 * Three separate problems there. The threats are fear tactics aimed at anxiety about relationships,
 * money and unbreakable habits — on a screen whose only purpose is to sell. The named-person claims
 * put words and beliefs into the mouths of real, identifiable people to endorse a product they have
 * no association with; the Tesla quote is a misattribution that circulates online, and the Mozart
 * one is stated as fact. And "Success Leaves Clues" invited the reader to attribute two billionaires'
 * outcomes to partner choice, which is not a claim anything in this app supports.
 *
 * ### What replaces it
 *
 * The same three-beat rhythm, because the pager structure is good — but the beats are now *what the
 * reading looks at*, *what it can tell you*, and *what it cannot*. That last slide is new and
 * deliberate: naming a limit is the most persuasive thing an astrology product can do, because it is
 * the one thing a reader does not expect and cannot get from a horoscope column.
 *
 * No named third parties. No consequence-of-not-buying. Nothing the app does not compute.
 */
val TeaserData = mapOf(
    "Compatibility" to TeaserCategory(
        name = "Compatibility",
        imageRes = R.drawable.premium_compatibility,
        // Every claim on this card used to describe an engine that does not exist.
        //
        // The first slide read: "Compatibility here is calculated between both birth charts —
        // their Venus against your Mars, their Moon against your Saturn. Not a grid of sun signs."
        // CompatibilityEngine compares two *sun signs*: the angle between them, their elements,
        // and whether they share a modality. It never sees a Venus, a Mars, a Moon or a Saturn,
        // and it cannot, because CompatibilityMatcher only ever collects the partner's name and
        // date of birth — no birth time, no birth place, so no second chart to compare against.
        //
        // So the card promised the one thing the feature demonstrably does not do, and denied the
        // one thing it does. A reader who knows any astrology can catch this in a minute by
        // entering two partners born on the same day and seeing identical output.
        //
        // The replacement sells what is actually computed. It is a real, traditional method with
        // a name, and stating it accurately is a stronger position than a claim that collapses
        // under the first check. See CompatibilityEngine.METHODOLOGY, which the reading screen
        // now prints next to the score.
        actionText = "want to see how your signs read together?",
        slides = listOf(
            TeaserSlide(
                "The sign-level reading, done properly",
                "The angle between your two signs, your elements, and your modalities — the traditional comparison, scored the same way every time so it means something.",
            ),
            TeaserSlide(
                "Both kinds of aspect",
                "The trines and sextiles you can lean on, and the squares and oppositions that take work — each one named, with what it tends to look like in an ordinary week.",
            ),
            TeaserSlide(
                "What it won't tell you",
                "It reads your signs, not your birth times, so it describes a dynamic rather than two full charts. And it won't tell you whether to stay or go — that decision is yours, and no chart can make it.",
            ),
        ),
    ),
    "Numerology" to TeaserCategory(
        name = "Numerology",
        imageRes = R.drawable.premium_numerology,
        actionText = "shall we work out your numbers?",
        slides = listOf(
            TeaserSlide(
                "Derived from your full birth date",
                "Your life path, expression and personality numbers are calculated from the whole date you were born — not just the year or the month.",
            ),
            TeaserSlide(
                "Read alongside your chart",
                "Your numbers are interpreted next to your placements, so the two either agree or they don't — and where they disagree is usually the interesting part.",
            ),
            TeaserSlide(
                "A lens, not a forecast",
                "Numerology here is a way of describing tendencies. It does not predict events, and this reading won't pretend to.",
            ),
        ),
    ),
    "Past Life" to TeaserCategory(
        name = "Past Life",
        imageRes = R.drawable.premium_soulurge,
        actionText = "shall we look at what your chart carries?",
        slides = listOf(
            TeaserSlide(
                "Read from the lunar nodes",
                "This reading works from Rahu and Ketu — the nodes of the Moon — which classical jyotish treats as the axis of what is carried in and what is being worked out.",
            ),
            TeaserSlide(
                "Told as a story",
                "The placements are interpreted as a narrative about inherited strengths and recurring patterns, rather than a list of positions.",
            ),
            TeaserSlide(
                "Take it as symbolism",
                "This is a traditional symbolic reading, not a historical record. It is offered as a way to think about yourself, and it is worth reading in that spirit.",
            ),
        ),
    ),
    "Soul Urge" to TeaserCategory(
        name = "Soul Urge",
        imageRes = R.drawable.premium_soulurge,
        actionText = "shall we find what your chart keeps pointing at?",
        slides = listOf(
            TeaserSlide(
                "Where your chart keeps pointing",
                "Drawn from your Moon, your ascendant and the vowels of your full birth name — the places both traditions locate motivation rather than behaviour.",
            ),
            TeaserSlide(
                "Motivation, not achievement",
                "It describes what tends to feel satisfying to you and what tends to feel hollow, which is a different question from what you are good at.",
            ),
            TeaserSlide(
                "Yours to disagree with",
                "You know your own life better than a chart does. If a reading doesn't fit, that is useful information too.",
            ),
        ),
    ),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PremiumCategoryTeaserDialog(
    categoryName: String,
    userName: String,
    onDismissRequest: () -> Unit,
    onUnlockClicked: () -> Unit
) {
    val teaser = TeaserData[categoryName] ?: return
    val pagerState = rememberPagerState(pageCount = { teaser.slides.size + 1 })
    val coroutineScope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
        ) {
            StarfieldBackground(modifier = Modifier.alpha(0.7f))
            
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .fillMaxHeight(0.85f) // Responsive height instead of fixed 600.dp
                        .clip(RoundedCornerShape(24.dp))
                        .background(CardBackgroundElevated.copy(alpha = 0.75f))
                        .border(1.dp, AccentIvory.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Image Header
                        Image(
                            painter = painterResource(id = teaser.imageRes),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp) // Reduced height so text has more room
                                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                            contentScale = ContentScale.Crop
                        )
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(SeparatorColor.copy(alpha = 0.5f))
                        )

                        // Pager Content
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) { page ->
                            if (page < teaser.slides.size) {
                                val slide = teaser.slides[page]
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 32.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = slide.title,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 32.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = slide.description,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = LabelSecondary,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 24.sp
                                    )
                                }
                            } else {
                                // Final Call to Action Page
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$userName, ${teaser.actionText}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(42.dp))
                                    GoldenButton(
                                        text = "Ask Now",
                                        onClick = onUnlockClicked,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        // Pager Indicators
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 24.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            repeat(pagerState.pageCount) { iteration ->
                                val color = if (pagerState.currentPage == iteration) AccentIvory else LabelSecondary.copy(alpha=0.3f)
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .size(8.dp)
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // "I'll risk missing today's guidance" was here.
                //
                // That is confirmshaming: the dismiss control is worded so that declining requires
                // the user to assert something negative about their own choice. It is a named dark
                // pattern, it is restricted under the EU Digital Services Act and California's
                // dark-pattern provisions, and Play's own design guidance treats a manipulative
                // dismissal on a purchase surface as a policy matter.
                //
                // Also a 36dp-tall target sitting under a purchase button. Now 48dp, which is the
                // documented minimum and matters most on exactly this control: a mis-tap here lands
                // on "Ask Now".
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable { onDismissRequest() }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Not now",
                        color = LabelSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
