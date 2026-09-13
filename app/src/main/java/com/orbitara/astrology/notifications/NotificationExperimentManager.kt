package com.orbitara.astrology.notifications

import android.content.Context
import com.orbitara.astrology.data.UserManager

object NotificationExperimentManager {

    /**
     * Deterministically returns the experiment variant for a given experiment key ("variant_a" or "variant_b").
     * Stably partitions users 50/50 using their profile or device seed.
     */
    fun getExperimentVariant(context: Context, experimentGroup: String): String {
        val user = UserManager.loadProfile(context)
        val seed = user?.name?.ifBlank { null }
            ?: context.getSharedPreferences("orbitara_exp_prefs", Context.MODE_PRIVATE)
                .getString("device_seed", null)
            ?: java.util.UUID.randomUUID().toString().also {
                context.getSharedPreferences("orbitara_exp_prefs", Context.MODE_PRIVATE)
                    .edit().putString("device_seed", it).apply()
            }

        val hash = (seed + experimentGroup).hashCode()
        return if (Math.abs(hash) % 2 == 0) "variant_a" else "variant_b"
    }
}
