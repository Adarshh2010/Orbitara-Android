package com.orbitara.astrology.data

import androidx.annotation.DrawableRes
import com.orbitara.astrology.R

/**
 * Curated catalog of real, high-resolution aesthetic profile pictures for Orbitara.
 *
 * Provides gender-aligned avatar selection (5 female, 8 male), fallback handling,
 * and retrieval for in-app UI and card sharing.
 */
object AvatarCatalog {

    data class AvatarItem(
        val id: String,
        @param:DrawableRes val drawableRes: Int,
        val gender: String,
        val title: String,
    )

    val femaleAvatars: List<AvatarItem> = listOf(
        AvatarItem("avatar_female_1", R.drawable.avatar_female_1, "Female", "Chibi Hana"),
        AvatarItem("avatar_female_2", R.drawable.avatar_female_2, "Female", "Daisy Lofi"),
        AvatarItem("avatar_female_3", R.drawable.avatar_female_3, "Female", "Serene Ghibli"),
        AvatarItem("avatar_female_4", R.drawable.avatar_female_4, "Female", "Nami Navigator"),
        AvatarItem("avatar_female_5", R.drawable.avatar_female_5, "Female", "Empress Boa"),
    )

    val maleAvatars: List<AvatarItem> = listOf(
        AvatarItem("avatar_male_1", R.drawable.avatar_male_1, "Male", "Luffy Sun"),
        AvatarItem("avatar_male_2", R.drawable.avatar_male_2, "Male", "Cloud Lofi"),
        AvatarItem("avatar_male_3", R.drawable.avatar_male_3, "Male", "Zoro Blade"),
        AvatarItem("avatar_male_4", R.drawable.avatar_male_4, "Male", "Sanji Cook"),
        AvatarItem("avatar_male_5", R.drawable.avatar_male_5, "Male", "Trafalgar Law"),
        AvatarItem("avatar_male_6", R.drawable.avatar_male_6, "Male", "Kakashi Shadow"),
        AvatarItem("avatar_male_7", R.drawable.avatar_male_7, "Male", "Shanks Emperor"),
        AvatarItem("avatar_male_8", R.drawable.avatar_male_8, "Male", "Itachi Uchiha"),
        AvatarItem("avatar_male_9", R.drawable.avatar_male_9, "Male", "Master Rayleigh"),
    )

    val allAvatars: List<AvatarItem> = femaleAvatars + maleAvatars

    private val avatarMap: Map<String, AvatarItem> = allAvatars.associateBy { it.id }

    /**
     * Returns an avatar by its unique ID, or falls back to a default avatar.
     */
    fun getAvatar(id: String?): AvatarItem {
        if (!id.isNullOrBlank()) {
            avatarMap[id]?.let { return it }
        }
        return maleAvatars.first()
    }

    /**
     * Returns the drawable resource ID for an avatar ID, with safe fallback.
     */
    @DrawableRes
    fun getDrawableRes(id: String?): Int = getAvatar(id).drawableRes

    /**
     * Randomly assigns an avatar ID matching the user's gender.
     * - "Female" picks from the 5 female avatars.
     * - "Male" picks from the 8 male avatars.
     * - Otherwise picks from all 13 avatars.
     */
    fun getRandomAvatarId(gender: String?): String {
        val pool = when (gender?.trim()?.lowercase()) {
            "female" -> femaleAvatars
            "male" -> maleAvatars
            else -> allAvatars
        }
        return pool.random().id
    }

    /**
     * Returns all avatars suitable for the given gender catalog.
     */
    fun getCatalogForGender(gender: String?): List<AvatarItem> {
        return when (gender?.trim()?.lowercase()) {
            "female" -> femaleAvatars
            "male" -> maleAvatars
            else -> allAvatars
        }
    }
}
