package com.orbitara.astrology.ui.home.today

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Where to go from Today, set like the contents page of a printed almanac.
 *
 * Under the reading, the four places a reader most often wants next, each one line of name and
 * one line of what it holds, joined by hairlines: the week ahead, the birth chart, a match, and
 * the sky tonight. No tiles, no icons in coloured circles, no "Explore more" button: a reader
 * new to the app sees at once what is here and reaches any of it in one tap, and the bar below
 * stays for the five places they live.
 */
@Composable
internal fun TodayContents(
    moonLine: String?,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val context = LocalContext.current
    fun open(link: String) { DeepLinkRouter.handle(context, Uri.parse(link)) }

    val rows = buildList {
        add(Triple("Your week ahead", "Monday to Sunday, one day at a time", "orbitara://week"))
        add(Triple("Your birth chart", "Sun, Moon and rising, read in full", "orbitara://natal"))
        if (RemoteAppConfig.isEnabled("compatibility")) {
            add(Triple("Check a match", "Two birthdays, one honest reading", "orbitara://compatibility"))
        }
        add(Triple("The sky now", moonLine ?: "Where every planet is, right now", "orbitara://sky"))
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            "Go further",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        rows.forEachIndexed { i, (title, note, link) ->
            if (i > 0) TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .pressable(role = Role.Button, onClick = { open(link) })
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = OrbitaraTitle.copy(fontSize = 20.sp, lineHeight = 26.sp), color = c.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(note, style = TodayCaption, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    OrbitaraIcons.ChevronRight,
                    contentDescription = null,
                    tint = c.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
