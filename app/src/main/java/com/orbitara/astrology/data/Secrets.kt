package com.orbitara.astrology.data

import com.orbitara.astrology.BuildConfig

object Secrets {
    val ASTROLOGY_CLIENT_ID: String
        get() = BuildConfig.ASTROLOGY_CLIENT_ID

    val ASTROLOGY_CLIENT_SECRET: String
        get() = BuildConfig.ASTROLOGY_CLIENT_SECRET
}
