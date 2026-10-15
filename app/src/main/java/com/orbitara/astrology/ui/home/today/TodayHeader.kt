package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.ui.components.UserAvatarView

/**
 * Top of Today: the day/night button and the profile on one line, then the date and the
 * greeting. The greeting is set a size below the reading's headline, so the day's line, not
 * the salutation, is what the page leads with.
 */
@Composable
fun TodayLargeHeader(
    dateLine: String,
    greeting: String,
    avatarId: String,
    userName: String,
    isDark: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemeGlyphButton(isDark = isDark, onToggle = onToggleTheme)
            Spacer(Modifier.weight(1f))
            UserAvatarView(
                avatarId = avatarId,
                size = 40.dp,
                userName = userName,
                borderColor = c.hairline,
                onClick = onProfile,
            )
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            TodayEyebrow(dateLine, color = c.inkMuted)
            Spacer(Modifier.height(8.dp))
            Text(
                text = greeting,
                style = OrbitaraHeroHeadline.copy(fontSize = 27.sp, lineHeight = 32.sp),
                color = c.ink,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

/**
 * The compact bar that takes over once the large title scrolls away, as on iOS.
 * [progress] is 0 while the large title is visible and 1 once it has gone.
 */
@Composable
fun TodayCompactBar(progress: Float, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val canvas = OrbitaraTheme.colors.canvas
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = progress }
            .background(canvas.copy(alpha = 0.94f))
            .statusBarsPadding()
            .height(44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Today",
            style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = c.ink,
        )
        TodayHairline(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = progress })
    }
}

/**
 * Day or night: a hairline circle with the glyph for the mode a tap switches to. Plain line
 * icons, like the rest of the page, in place of the illustrated sky switch.
 */
@Composable
private fun ThemeGlyphButton(isDark: Boolean, onToggle: (Boolean) -> Unit) {
    val c = rememberTodayColors()
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.9f else 1f), CircleShape)
            .pressable(haptic = HapticFeedbackType.Light, role = Role.Switch) { onToggle(!isDark) }
            .semantics { contentDescription = if (isDark) "Switch to day colours" else "Switch to night colours" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isDark) OrbitaraIcons.Sun else OrbitaraIcons.Moon,
            contentDescription = null,
            tint = c.inkSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}
