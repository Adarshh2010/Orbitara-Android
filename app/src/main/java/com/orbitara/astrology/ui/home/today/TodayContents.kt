package com.orbitara.astrology.ui.home.today

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons

/** One place to go from Today: its name, its engraving (night, day) and where it opens. */
private data class Destination(
    val title: String,
    val about: String,
    @DrawableRes val night: Int,
    @DrawableRes val day: Int,
    val open: () -> Unit,
)

/**
 * Where to go from Today, as a row of engraved plates.
 *
 * Under the reading, the places a reader most often wants next, each the same constellation it
 * wears in Explore (Orion for the week, which has no tile there) over its name, in one row the
 * thumb slides along. One row keeps the page short however many places there are; the fourth
 * plate is cut by the edge so the row reads as something to swipe. No captions under the names:
 * what each holds is read aloud to screen readers. For free readers one quiet line to Pro
 * follows; a Pro reader is sold nothing here.
 */
@Composable
internal fun TodayContents(
    isPro: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val context = LocalContext.current
    fun open(link: String) { DeepLinkRouter.handle(context, Uri.parse(link)) }

    val places = buildList {
        add(Destination("Your week", "See the next seven days in your chart",
            R.drawable.engraving_orion, R.drawable.engraving_orion_ink) { open("orbitara://week") })
        add(Destination("Birth chart", "Sun, Moon and rising, read in full",
            R.drawable.engraving_cassiopeia, R.drawable.engraving_cassiopeia_ink) { open("orbitara://natal") })
        // The year, month by month: its free opening, then the full report to buy.
        if (RemoteAppConfig.isEnabled("forecast2027") || com.orbitara.astrology.data.SubscriptionManager.hasForecast2027Access) {
            add(Destination("Your 2027", "Your year, month by month",
                R.drawable.engraving_phoenix, R.drawable.engraving_phoenix_ink) { open("orbitara://year-2027") })
        }
        if (RemoteAppConfig.isEnabled("tarot")) {
            add(Destination("Tarot", "One card or three",
                R.drawable.engraving_draco, R.drawable.engraving_draco_ink) { open("orbitara://tarot") })
        }
        if (RemoteAppConfig.isEnabled("compatibility")) {
            add(Destination("Match", "Two birthdays, one honest reading",
                R.drawable.engraving_hounds, R.drawable.engraving_hounds_ink) { open("orbitara://compatibility") })
        }
        if (RemoteAppConfig.isEnabled("palmistry")) {
            add(Destination("Palmistry", "Your palm, read from a photo of your hand",
                R.drawable.engraving_hercules, R.drawable.engraving_hercules_ink) { open("orbitara://palm") })
        }
        add(Destination("Wellness", "Breathing, sound and your journal",
            R.drawable.engraving_dolphin, R.drawable.engraving_dolphin_ink) {
            open("orbitara://explore")
            DeepLinkRouter.pendingExploreTool.value = "wellness"
        })
    }
    val ink = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    // Plates grow with the reader's text size, so a name never clips, and the row keeps the
    // same rhythm on a small phone, a large one, a foldable or a tablet.
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    val plate = 124.dp * scale
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    val rowState = androidx.compose.foundation.lazy.rememberLazyListState()

    Column(modifier.fillMaxWidth()) {
        Text(
            "Go further",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        // The row runs to the screen's edges, past the page margin, so a plate slides out of
        // sight at the edge of the phone rather than being cut off at the margin; the first
        // plate still lines up with the text above.
        // Snaps plate by plate, and the next plate always shows at the edge.
        LazyRow(
            state = rowState,
            flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(rowState),
            modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
                val bleed = 24.dp.roundToPx()
                val wide = constraints.copy(minWidth = constraints.minWidth + bleed * 2, maxWidth = constraints.maxWidth + bleed * 2)
                val placeable = measurable.measure(wide)
                layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
            },
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(places, key = { it.title }) { p ->
                Column(
                    Modifier
                        .width(plate)
                        .clip(shape)
                        .background(c.ink.copy(alpha = if (c.isDark) 0.05f else 0.03f), shape)
                        .border(1.dp, c.hairline, shape)
                        .pressable(role = Role.Button, onClick = p.open)
                        .semantics(mergeDescendants = true) { contentDescription = "${p.title}. ${p.about}" }
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(84.dp * scale.coerceAtMost(1.2f)), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(if (c.isDark) p.night else p.day),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(ink),
                            contentScale = ContentScale.Fit,
                            alpha = 0.92f,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        p.title,
                        style = OrbitaraTitle.copy(fontSize = 16.sp, lineHeight = 21.sp),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
        if (!isPro) {
            Spacer(Modifier.height(18.dp))
            TodayHairline()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .pressable(role = Role.Button, onClick = { com.orbitara.astrology.data.SubscriptionManager.showPaywall() })
                    .semantics { contentDescription = "Orbitara Pro. Ten questions a day, Deep Readings and your full chart" }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Orbitara Pro", style = OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 26.sp), color = c.gold, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
            }
            TodayHairline()
        }
    }
}
