package com.orbitara.astrology.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AvatarCatalog
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * Renders a circular profile avatar picture from Orbitara's curated avatar catalog.
 *
 * Supports custom sizes, subtle celestial borders, and graceful fallback to initials.
 */
@Composable
fun UserAvatarView(
    avatarId: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    userName: String = "",
    borderColor: Color = SeparatorColor,
    borderWidth: Dp = 0.8.dp,
    onClick: (() -> Unit)? = null,
) {
    val avatarRes = remember(avatarId) {
        AvatarCatalog.getDrawableRes(avatarId)
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else Modifier

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SystemDarkElevated)
            .border(BorderStroke(borderWidth, borderColor), CircleShape)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        if (avatarRes != 0) {
            Image(
                painter = painterResource(id = avatarRes),
                contentDescription = "Profile Picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            val initial = userName.trim().take(1).uppercase().ifEmpty { "S" }
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = AccentIvory
            )
        }
    }
}
