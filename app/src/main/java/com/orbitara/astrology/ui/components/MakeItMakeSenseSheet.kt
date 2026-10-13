package com.orbitara.astrology.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.theme.*

/**
 * An haute-couture educational modal sheet that demystifies complex birth chart
 * geometry into crystal-clear psychological drives, inspired by CHANI's "Make It Make Sense".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakeItMakeSenseSheet(
    chartData: NatalChartData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Planets, 1 = Angles, 2 = Houses
    val isDark = OrbitaraTheme.colors.isDark

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF0C0A15) else OrbitaraTheme.colors.cardElevated,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isDark) AccentGold.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.2f))
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header Row: Eyebrow + Title + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "• ASTRONOMY DECODED",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Make It Make Sense",
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                            color = LabelPrimary
                        )
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF1B172C) else Color(0xFFF0EBE1))
                ) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = LabelPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = "Every placement translated into plain human psychology. No obscure jargon.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            // Segment Tabs (Planets · Angles · Houses)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) Color(0xFF161224) else Color(0xFFF1ECE1))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Planets", "The Angles", "The Houses").forEachIndexed { index, label ->
                    val isSelected = selectedTab == index
                    val tabActiveBg = if (isDark) AccentGold.copy(alpha = 0.20f) else Color(0xFFFFFFFF)
                    val tabActiveText = if (isDark) StardustGold else OrbitaraTheme.colors.accentGold
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) tabActiveBg else Color.Transparent)
                            .clickable { selectedTab = index }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) tabActiveText else LabelTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tab Content
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(250)) togetherWith fadeOut(tween(150))
                },
                label = "decodedTabContent"
            ) { tabIndex ->
                when (tabIndex) {
                    0 -> PlanetsDecodedList(chartData = chartData)
                    1 -> AnglesDecodedList(chartData = chartData)
                    else -> HousesDecodedList()
                }
            }
        }
    }
}

@Composable
private fun PlanetsDecodedList(chartData: NatalChartData?) {
    val items = remember {
        listOf(
            DecodedItem("☉", "Sun", "Who you are at your core, and what you want your life to be about.", "Sun", R.drawable.planet_sun),
            DecodedItem("☽", "Moon", "How you feel, what calms you down, and how you react under stress.", "Moon", R.drawable.planet_moon),
            DecodedItem("☿", "Mercury", "How you think, talk, text and learn.", "Mercury", R.drawable.planet_mercury),
            DecodedItem("♀", "Venus", "What you find attractive, how you love, and how you spend on yourself.", "Venus", R.drawable.planet_venus),
            DecodedItem("♂", "Mars", "How you go after what you want, and how you handle anger.", "Mars", R.drawable.planet_mars),
            DecodedItem("♃", "Jupiter", "Where things grow easily for you, and where luck tends to show up.", "Jupiter", R.drawable.planet_jupiter),
            DecodedItem("♄", "Saturn", "Where life asks for patience and hard work, and pays it back slowly.", "Saturn", R.drawable.planet_saturn),
            DecodedItem("♅", "Uranus", "Where you need freedom and do things your own way.", "Uranus", R.drawable.planet_uranus),
            DecodedItem("♆", "Neptune", "Where you daydream, idealise, and sometimes see what you want to see.", "Neptune", R.drawable.planet_neptune),
            DecodedItem("♇", "Pluto", "Where big, slow changes happen in your life, the ones you can't undo.", "Pluto", R.drawable.planet_pluto),
            DecodedItem("⚷", "Chiron", "An old sore spot, and the area where you end up helping others most.", "Chiron", null)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxHeight(0.78f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(
            items = items,
            key = { it.title },
            contentType = { "decoded_card" }
        ) { item ->
            val userPlacement = chartData?.getPlanet(item.planetKey)
            DecodedCard(
                glyph = item.glyph,
                title = item.title,
                description = item.description,
                userPlacementText = userPlacement?.let { "In your chart: ${it.name} in ${it.rasiName} (${it.house}th House)" },
                illustrationRes = item.illustrationRes
            )
        }
    }
}

@Composable
private fun AnglesDecodedList(chartData: NatalChartData?) {
    val items = remember {
        listOf(
            DecodedItem("AC", "Ascendant (Rising / AC)", "The lens through which you meet reality and the energetic aura people first perceive when you enter a room.", ""),
            DecodedItem("MC", "Midheaven (MC)", "Your public reputation, legacy, career calling, and the contribution you are destined to offer the world.", ""),
            DecodedItem("DC", "Descendant (DC)", "Your relationship mirror. It shows the qualities you seek and attract in committed one-on-one partnerships.", ""),
            DecodedItem("IC", "Imum Coeli (IC)", "Your emotional foundation, private sanctuary, ancestral roots, and what restores you in quiet solitude.", "")
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxHeight(0.78f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(
            items = items,
            key = { it.title },
            contentType = { "decoded_angle" }
        ) { item ->
            val userPlacement = when (item.title) {
                "Ascendant (Rising / AC)" -> chartData?.ascendant?.takeIf { it.isNotBlank() }?.let { "In your chart: Rising in $it" }
                else -> null
            }
            DecodedCard(
                glyph = item.glyph,
                title = item.title,
                description = item.description,
                userPlacementText = userPlacement,
                illustrationRes = null
            )
        }
    }
}

@Composable
private fun HousesDecodedList() {
    val houses = remember {
        listOf(
            Triple("I", "1st House", "You, your body, your looks and first impressions."),
            Triple("II", "2nd House", "Your own money, savings, income and what you value."),
            Triple("III", "3rd House", "Siblings, short trips, messages, everyday learning and your neighbourhood."),
            Triple("IV", "4th House", "Home, mother, family, property and vehicles."),
            Triple("V", "5th House", "Romance, dating, children, hobbies and fun."),
            Triple("VI", "6th House", "Daily work, routines, health habits, and problems you have to solve."),
            Triple("VII", "7th House", "Marriage, partners, business partnerships and contracts."),
            Triple("VIII", "8th House", "Shared money, loans, inheritance, intimacy and big changes."),
            Triple("IX", "9th House", "Higher studies, long journeys, travel abroad, beliefs and teachers."),
            Triple("X", "10th House", "Career, reputation, your boss and how the world sees your work."),
            Triple("XI", "11th House", "Income, gains, friends, networks and the goals you're working toward."),
            Triple("XII", "12th House", "Sleep, expenses, time alone, foreign places and letting go.")
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxHeight(0.78f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(
            items = houses,
            key = { it.second },
            contentType = { "decoded_house" }
        ) { (romanNumeral, houseName, houseDesc) ->
            DecodedCard(
                glyph = romanNumeral,
                title = houseName,
                description = houseDesc,
                userPlacementText = null,
                illustrationRes = null
            )
        }
    }
}

@Composable
private fun DecodedCard(
    glyph: String,
    title: String,
    description: String,
    userPlacementText: String?,
    @DrawableRes illustrationRes: Int? = null,
) {
    val isDark = OrbitaraTheme.colors.isDark
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color(0xFF141122) else OrbitaraTheme.colors.card)
            .border(0.8.dp, if (isDark) AccentGold.copy(alpha = 0.22f) else OrbitaraTheme.colors.separator, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (illustrationRes != null) {
                    Image(
                        painter = painterResource(id = illustrationRes),
                        contentDescription = title,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .border(1.dp, AccentGold.copy(alpha = 0.55f), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF1E1933) else Color(0xFFFAF6EE))
                            .border(1.dp, AccentGold.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = glyph,
                            fontSize = if (glyph.length > 1) 10.5.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    }
                }

                Text(
                    text = title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelPrimary
                    )
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )

            if (!userPlacementText.isNullOrBlank()) {
                Surface(
                    color = AccentGold.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = userPlacementText,
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private data class DecodedItem(
    val glyph: String,
    val title: String,
    val description: String,
    val planetKey: String,
    @field:DrawableRes val illustrationRes: Int? = null,
)
