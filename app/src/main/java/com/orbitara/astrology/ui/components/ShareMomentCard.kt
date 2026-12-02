package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * An invitation to share what is right above it, as one quiet card rather than a section:
 * a small night tile holding the engraving the card will carry, a serif line, one line of
 * why, the action in gold, and a round share button. The whole card is the target.
 */
@Composable
fun ShareMomentCard(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    plate: SkyPlate = SkyPlate.CYGNUS,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.cardTop)
            .border(0.8.dp, c.hairline, shape)
            .pressable(scaleTo = 0.98f, haptic = HapticFeedbackType.Light, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title. $action" }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (c.isDark) c.night else com.orbitara.astrology.theme.OrbitaraTheme.colors.cardInset)
                .border(0.6.dp, c.hairline, RoundedCornerShape(16.dp)),
        ) {
            Image(
                painter = painterResource(if (c.isDark) plate.night else plate.day),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.9f,
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (body.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(body, style = TodayCaption, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(6.dp))
            Text(action, style = TodayCaption.copy(fontWeight = FontWeight.SemiBold), color = c.gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(c.primaryFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(OrbitaraIcons.Share, contentDescription = null, tint = c.primaryInk, modifier = Modifier.size(17.dp))
        }
    }
}

/**
 * Offered once at a completed-reading milestone (see SharePromptPolicy): the same three choices
 * as Profile's invite, a friend, a partner or a story. [onDismiss] means "Not now".
 */
@Composable
fun ShareMomentDialog(onShare: () -> Unit, onDismiss: () -> Unit) {
    InviteShareSheet(onDismiss = onShare, onDecline = onDismiss)
}
