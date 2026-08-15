package com.orbitara.astrology.ui.premium.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.ChartCacheManager
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.UserManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The user's chart, for a paywall hero — from cache only, never from the network.
 *
 * ### Why cache-only is a hard rule here
 *
 * Casting a chart means geocoding a birth place and calling the ephemeris service. A paywall
 * must not do either. Three reasons, in order of severity:
 *
 * 1. **It would gate the paywall on a network call.** A paywall that waits on an API before it
 *    can render its hero is a paywall that shows a spinner to somebody who is deciding whether
 *    to pay — and shows nothing at all on a poor connection, which is when they are most
 *    likely to be on this screen in the first place.
 * 2. **It is a paid call.** The ephemeris service is metered. Firing it because a user *looked*
 *    at a purchase screen spends money on people who do not convert.
 * 3. **The preview must never be the first cast.** If the chart has never been computed, the
 *    honest hero is an empty wheel, not a fabricated one — and a paywall is the worst place to
 *    discover that a birth place does not geocode.
 *
 * So this reads [ChartCacheManager] and nothing else. Any user who has opened their profile
 * once has a cached chart; anyone who has not gets the empty frame, which
 * [NatalChartHero] renders correctly and truthfully.
 *
 * Both reads touch [android.content.SharedPreferences] — encrypted, so the first access does
 * keystore work — and the cached JSON is deserialised. Off the main thread, therefore, with the
 * result published to state.
 */
@Composable
fun rememberCachedNatalChart(): State<NatalChartData?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<NatalChartData?>(null) }

    LaunchedEffect(context) {
        state.value = withContext(Dispatchers.IO) {
            runCatching {
                UserManager.loadProfile(context)?.let { profile ->
                    ChartCacheManager.getChart(context, profile)
                }
            }.getOrNull()
        }
    }

    return state
}

/**
 * The initial to put on an identity disc.
 *
 * Falls back to a bullet rather than to a letter, because a placeholder letter reads as
 * somebody's actual initial and a compatibility hero that shows the wrong person is worse than
 * one that shows an anonymous mark.
 */
fun initialFor(name: String?): String =
    name?.trim()?.firstOrNull()?.uppercase() ?: "\u2022"

/** The signed-in user's own initial, for the "you" side of a two-person hero. */
@Composable
fun rememberProfileInitial(): String {
    val context = LocalContext.current
    var initial by remember { mutableStateOf("\u2022") }
    LaunchedEffect(context) {
        val name = withContext(Dispatchers.IO) {
            runCatching { UserManager.loadProfile(context)?.name }.getOrNull()
        }
        initial = initialFor(name)
    }
    return initial
}
