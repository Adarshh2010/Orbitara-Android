package com.orbitara.astrology.data

import android.content.res.AssetManager
import java.io.IOException

/** A named reference location for a geographic time zone, not the reader's location. */
internal data class SkyHorizon(val label: String, val latitude: Double, val longitude: Double) {
    companion object {
        fun catalog(assets: AssetManager): Map<String, SkyHorizon> = try {
            assets.open("moon_horizons.txt").bufferedReader().use { catalog(it.lineSequence()) }
        } catch (_: IOException) {
            emptyMap()
        }

        fun catalog(lines: Sequence<String>): Map<String, SkyHorizon> = buildMap {
            for (line in lines) {
                if (line.startsWith('#')) continue
                val fields = line.split('\t')
                if (fields.size != 4 || fields[0].isEmpty() || fields[1].isEmpty()) continue
                val latitude = fields[2].toDoubleOrNull() ?: continue
                val longitude = fields[3].toDoubleOrNull() ?: continue
                if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) continue
                put(fields[0], SkyHorizon(fields[1], latitude, longitude))
            }
        }
    }
}
