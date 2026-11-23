package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.HapticFeedbackType

/**
 * Your person on Today: one slim iOS inset-grouped cell, never a big box. Two small sign seals touch, the names in serif, one caption, a
 * chevron. With nobody added, their seal is an open dotted ring. All colour from the theme.
 */
@Composable
fun YourPersonCard(
    yourSign: String,
    @Suppress("UNUSED_PARAMETER") yourName: String?,
    person: YourPerson.Person?,
    onAsk: (YourPerson.Person) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val theirSign = remember(person) { person?.let { sunSignOf(it.month, it.day) } }
    // An iOS inset-grouped cell: continuous 18dp corners, the page's card colour, a hairline
    // edge by night, a soft lift by day, the tertiary chevron at the trailing edge.
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    val lift = if (c.isDark) Modifier else Modifier.shadow(8.dp, shape, ambientColor = androidx.compose.ui.graphics.Color(0x10503C28), spotColor = androidx.compose.ui.graphics.Color(0x18503C28))
    Row(
        modifier
            .fillMaxWidth()
            .then(lift)
            .clip(shape)
            .background(c.cardTop)
            .border(0.6.dp, c.hairline, shape)
            .heightIn(min = 68.dp)
            .pressable(scaleTo = 0.98f, haptic = HapticFeedbackType.Light) {
                if (person != null) onAsk(person) else onAdd()
            }
            .semantics(mergeDescendants = true) {
                contentDescription = if (person != null) "You and ${person.name}. Ask about the two of you" else "Add your person"
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(58.dp).height(36.dp)) {
            SignSeal(sign = theirSign, size = 36.dp, modifier = Modifier.offset(x = 22.dp), empty = person == null)
            SignSeal(sign = yourSign, size = 36.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (person != null) "You & ${person.name}" else "Someone on your mind?",
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 25.sp),
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (person != null && theirSign != null) "$yourSign and $theirSign · ask about you two" else "Add their birthday to ask about the two of you",
                style = TodayCaption,
                color = c.inkSecondary,
                // Two lines when it needs them: on one line it was cut off with "…" on most phones.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (person != null) OrbitaraIcons.ChevronRight else OrbitaraIcons.Plus,
            contentDescription = null,
            tint = c.inkMuted,
            modifier = Modifier.size(15.dp),
        )
    }
}

/**
 * A sign as a small seal in the theme's own colours: the page's inset paper with a gold ring
 * by day, the night card by night, the glyph in gold. The text variation selector keeps
 * Android from drawing a coloured emoji. [empty] is an open dotted ring with a plus.
 */
@Composable
fun SignSeal(sign: String?, size: Dp, modifier: Modifier = Modifier, empty: Boolean = false) {
    val c = rememberTodayColors()
    val page = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas
    val fill = if (c.isDark) com.orbitara.astrology.theme.OrbitaraTheme.colors.cardElevated else com.orbitara.astrology.theme.OrbitaraTheme.colors.cardInset
    if (empty || sign == null) {
        val ring = c.inkMuted
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(page)
                .drawBehind {
                    val w = 1.dp.toPx()
                    drawRoundRect(
                        color = ring,
                        topLeft = Offset(w / 2, w / 2),
                        size = Size(this.size.width - w, this.size.height - w),
                        cornerRadius = CornerRadius(this.size.width / 2),
                        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(OrbitaraIcons.Plus, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(size * 0.38f))
        }
        return
    }
    val glyph = remember(sign) { zodiacSigns.firstOrNull { it.name.equals(sign, ignoreCase = true) }?.symbol.orEmpty() }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(page)
            .padding(1.5.dp)
            .clip(CircleShape)
            .background(fill)
            .border(0.8.dp, c.gold.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph + "︎",
            style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSerifFamily, fontSize = (size.value * 0.44f).sp, textAlign = TextAlign.Center),
            color = c.gold,
        )
    }
}

/** Western Sun sign from a birthday, by the usual tropical dates. */
internal fun sunSignOf(month: Int, day: Int): String {
    val md = month * 100 + day
    return when {
        md >= 1222 || md <= 119 -> "Capricorn"
        md <= 218 -> "Aquarius"
        md <= 320 -> "Pisces"
        md <= 419 -> "Aries"
        md <= 520 -> "Taurus"
        md <= 620 -> "Gemini"
        md <= 722 -> "Cancer"
        md <= 822 -> "Leo"
        md <= 922 -> "Virgo"
        md <= 1022 -> "Libra"
        md <= 1121 -> "Scorpio"
        else -> "Sagittarius"
    }
}
