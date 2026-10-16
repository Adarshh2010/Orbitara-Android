package com.orbitara.astrology.ui.components.sky

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Which constellation each page shows, so the app does not open on the same sky every time.
 *
 * Today shows the reader's own sign the first time an account opens it on this device (after
 * sign-up or a fresh sign-in), because that first sky should be theirs. From the next launch on,
 * every page that carries a decorative sky draws one at random from the eighteen engraved
 * plates. A draw holds for the whole launch (switching tabs never changes it), no two pages show
 * the same plate in one launch, and a page does not repeat any of its last three plates. Each new
 * plate also plays its draw-in once per launch (see [EngravedSky]).
 *
 * Pages whose plate means something keep it: Profile and the paywalls show the reader's sign,
 * Your person shows theirs, a sign's detail sheet shows that sign, Ask's topics their own signs.
 */
object SkyRotation {

    private const val PREFS = "orbitara_sky_rotation"
    private const val RECENT = 3

    /** The foot of a page stays quiet: the six non-zodiac companions. */
    val COMPANIONS = listOf(
        SkyPlate.CYGNUS, SkyPlate.PEGASUS, SkyPlate.ARGO,
        SkyPlate.CASSIOPEIA, SkyPlate.DRACO, SkyPlate.ORION,
    )

    private val random = kotlin.random.Random(System.nanoTime())
    private val picks = HashMap<String, SkyPlate>()
    private val used = HashSet<SkyPlate>()

    /** Today's top plate: the reader's sign on an account's first open here, then a fresh draw. */
    fun today(context: Context, sign: SkyPlate?): SkyPlate = synchronized(picks) {
        picks[SLOT_TODAY]?.let { return it }
        val prefs = prefs(context)
        val shownKey = "sign_shown_" + accountKey()
        if (!prefs.getBoolean(shownKey, false)) {
            // The profile may not have loaded on the first frame: show a quiet plate without
            // keeping it, and draw the sign once it arrives.
            if (sign == null) return SkyPlate.ORION
            prefs.edit().putBoolean(shownKey, true).apply()
            remember(prefs, SLOT_TODAY, sign)
            return keep(SLOT_TODAY, sign)
        }
        return draw(context, SLOT_TODAY, SkyPlate.entries)
    }

    /** A random plate for [slot], fixed for this launch. */
    fun forSlot(context: Context, slot: String, pool: List<SkyPlate> = SkyPlate.entries): SkyPlate =
        synchronized(picks) { picks[slot] ?: draw(context, slot, pool) }

    /** The next account to sign in sees its own sign first again. */
    fun onSignedOut(context: Context) {
        val prefs = prefs(context)
        prefs.edit().apply {
            prefs.all.keys.filter { it.startsWith("sign_shown_") }.forEach { remove(it) }
        }.apply()
        synchronized(picks) { picks.remove(SLOT_TODAY) }
    }

    /** Forgets this launch's draws, as a new launch would. Tests only. */
    internal fun newLaunchForTest() = synchronized(picks) {
        picks.clear()
        used.clear()
    }

    private fun draw(context: Context, slot: String, pool: List<SkyPlate>): SkyPlate {
        val prefs = prefs(context)
        val recent = recentOf(prefs, slot)
        val choice = (pool.filter { it.key !in recent && it !in used }
            .ifEmpty { pool.filter { it.key !in recent } }
            .ifEmpty { pool })
            .random(random)
        remember(prefs, slot, choice)
        return keep(slot, choice)
    }

    private fun keep(slot: String, plate: SkyPlate): SkyPlate {
        picks[slot] = plate
        used += plate
        return plate
    }

    private fun recentOf(prefs: android.content.SharedPreferences, slot: String): List<String> =
        prefs.getString("recent_$slot", null)?.split(',')?.filter { it.isNotBlank() } ?: emptyList()

    private fun remember(prefs: android.content.SharedPreferences, slot: String, plate: SkyPlate) {
        val recent = (listOf(plate.key) + recentOf(prefs, slot).filter { it != plate.key }).take(RECENT)
        prefs.edit().putString("recent_$slot", recent.joinToString(",")).apply()
    }

    private fun accountKey(): String = runCatching {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull() ?: "local"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private const val SLOT_TODAY = "today"
}

/** This launch's plate for [slot]; see [SkyRotation]. */
@Composable
fun rememberSkyPlate(slot: String, pool: List<SkyPlate> = SkyPlate.entries): SkyPlate {
    val context = LocalContext.current
    return remember(slot) { SkyRotation.forSlot(context, slot, pool) }
}
