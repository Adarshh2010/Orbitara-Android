package com.orbitara.astrology.data

import com.orbitara.astrology.reference.avatars.AvatarCatalog as AndroidCatalog
import kotlin.test.*

class AvatarCatalogTest {
    @Test fun catalogAndFallbackMatchAndroid() {
        assertEquals(AndroidCatalog.allAvatars.map { listOf(it.id, it.gender, it.title) },
            AvatarCatalog.allAvatars.map { listOf(it.id, it.gender, it.title) })
        assertEquals(14, AvatarCatalog.allAvatars.size)
        assertEquals(14, AvatarCatalog.allAvatars.map { it.id }.toSet().size)
        for (id in listOf(null, "", "unknown", "../../portrait") + AvatarCatalog.allAvatars.map { it.id }) {
            assertEquals(AndroidCatalog.getAvatar(id).id, AvatarCatalog.getAvatar(id).id)
        }
    }

    @Test fun genderPoolsAndRandomSelectionMatchAndroid() {
        for (gender in listOf(null, "", "Female", " female ", "MALE", "Non-binary", "Other")) {
            val expected = AndroidCatalog.getCatalogForGender(gender).map { it.id }
            assertEquals(expected, AvatarCatalog.getCatalogForGender(gender).map { it.id })
            repeat(100) { assertTrue(AvatarCatalog.getRandomAvatarId(gender) in expected) }
        }
    }
}
