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
import com.orbitara.astrology.ui.components.UserAvatarView

/** Large title: the date, a greeting, and the way to the user's own profile. */
@Composable
fun TodayLargeHeader(
    dateLine: String,
    greeting: String,
    avatarId: String,
    userName: String,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            TodayEyebrow(dateLine, color = c.inkMuted)
            Spacer(Modifier.height(8.dp))
            Text(
                text = greeting,
                style = OrbitaraHeroHeadline.copy(fontSize = 34.sp, lineHeight = 40.sp),
                color = c.ink,
                modifier = Modifier.semantics { heading() },
            )
        }
        UserAvatarView(
            avatarId = avatarId,
            size = 42.dp,
            userName = userName,
            borderColor = c.hairline,
            onClick = onProfile,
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
            style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = c.ink,
        )
        TodayHairline(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = progress })
    }
}
