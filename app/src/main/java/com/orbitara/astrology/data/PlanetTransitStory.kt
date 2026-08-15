package com.orbitara.astrology.data

data class StorySlide(
    val title: String,
    val description: String
)

data class PlanetTransitStory(
    val id: String,
    val name: String,
    val symbol: String,
    val placement: String,
    val isPremium: Boolean,
    val backgroundImageRes: Int,
    val slides: List<StorySlide>
)
