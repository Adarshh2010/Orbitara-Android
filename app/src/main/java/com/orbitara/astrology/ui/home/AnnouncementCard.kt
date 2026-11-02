package com.orbitara.astrology.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayCard
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * The Control Center announcement, at the top of Today. Renders nothing when there is none or
 * when this exact announcement was dismissed (remembered per announcement id / content hash).
 */
@Composable
fun ControlCenterAnnouncement(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val config by RemoteAppConfig.state.collectAsState()
    val announcement = config.announcement ?: return
    var dismissed by remember(announcement.id) {
        mutableStateOf(RemoteAppConfig.isAnnouncementDismissed(context, announcement))
    }
    if (dismissed) return

    val c = rememberTodayColors()
    val urgent = announcement.level.equals("critical", ignoreCase = true) ||
        announcement.level.equals("warning", ignoreCase = true)
    val link = announcement.link?.trim()?.takeIf { it.isNotEmpty() }

    Box(modifier = modifier) {
        TodayCard(contentPadding = PaddingValues(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    TodayEyebrow(
                        text = if (urgent) "Important" else "From Orbitara",
                        color = if (announcement.level.equals("critical", ignoreCase = true)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            c.gold
                        },
                    )
                    if (announcement.title.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = announcement.title,
                            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                            color = c.ink,
                        )
                    }
                    if (announcement.body.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = announcement.body,
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                            color = c.inkSecondary,
                        )
                    }
                    if (link != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Learn more",
                            style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = c.gold,
                            modifier = Modifier
                                .pressable(role = Role.Button) { openAnnouncementLink(context, link) }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .pressable(role = Role.Button) {
                            RemoteAppConfig.dismissAnnouncement(context, announcement)
                            dismissed = true
                        }
                        .semantics { contentDescription = "Dismiss announcement" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Close,
                        contentDescription = null,
                        tint = c.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** In-app `orbitara://` links route through DeepLinkRouter; https links open the browser. */
private fun openAnnouncementLink(context: android.content.Context, link: String) {
    val uri = runCatching { Uri.parse(link) }.getOrNull() ?: return
    when (uri.scheme?.lowercase()) {
        DeepLinkRouter.SCHEME -> DeepLinkRouter.handle(context, uri)
        "https" -> runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        else -> Unit
    }
}
