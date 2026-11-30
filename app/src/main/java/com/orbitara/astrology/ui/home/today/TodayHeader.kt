package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.UserAvatarView

/**
 * Top of Today: the date and the streak and the profile on one line, then the greeting.
 *
 * The day/night switch lived here and read as a toy on the first screen people see; the theme
 * is set once, in Profile, and follows the system until then. Without it the reading starts a
 * line higher. The greeting is set a size below the reading's headline, so the day's line, not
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
    streak: @Composable () -> Unit = {},
    isPro: Boolean = false,
) {
    val c = rememberTodayColors()
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(
            // At least the avatar's height; taller when large text wraps the date.
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { TodayEyebrow(dateLine, color = c.inkMuted) }
            streak()
            Spacer(Modifier.width(12.dp))
            UserAvatarView(
                avatarId = avatarId,
                size = 40.dp,
                userName = userName,
                borderColor = c.hairline,
                onClick = onProfile,
            )
        }
        Spacer(Modifier.height(10.dp))
        // A Pro reader's greeting carries the gold seal, set into the line like a signature mark.
        val text = if (isPro) androidx.compose.ui.text.buildAnnotatedString {
            append(greeting); append(" ")
            appendInlineContent("pro", "Orbitara Pro")
        } else androidx.compose.ui.text.AnnotatedString(greeting)
        Text(
            text = text,
            style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 38.sp),
            color = c.ink,
            inlineContent = mapOf("pro" to androidx.compose.foundation.text.InlineTextContent(
                androidx.compose.ui.text.Placeholder(22.sp, 22.sp, androidx.compose.ui.text.PlaceholderVerticalAlign.Center),
            ) { com.orbitara.astrology.ui.components.ProBadge(size = 22.dp) }),
            modifier = Modifier.semantics { heading() },
        )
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
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
            color = c.ink,
        )
        TodayHairline(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = progress })
    }
}
