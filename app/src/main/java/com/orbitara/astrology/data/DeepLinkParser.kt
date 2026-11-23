package com.orbitara.astrology.data

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

internal object DeepLinkParser {
    enum class Page {
        Home, Moon, Ask, Journal, Explore, Profile, Tarot, Sky, Events, Event, Read,
        BirthChart, ChartStudio, Palm, Numerology, Orba, Sound, Compatibility, Invite, Pro, Year2027,
        Week, SkyAhead, MoonRitual,
    }

    data class Link(val page: Page, val value: String? = null)

    fun parse(raw: String): Link? {
        val url = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!url.scheme.equals("orbitara", ignoreCase = true) || url.rawUserInfo != null ||
            url.port != -1 || url.rawFragment != null
        ) return null
        val host = url.host?.lowercase(Locale.ROOT) ?: return null
        val path = url.rawPath.orEmpty()
        if (path.isNotEmpty() && path != "/") return when {
            host == "natal" && path == "/pdf" -> Link(Page.ChartStudio)
            host == "compatibility" && path == "/report" -> Link(Page.Compatibility)
            else -> null
        }
        val fields = url.rawQuery?.split('&')?.map { item ->
            decode(item.substringBefore('=')) to decode(item.substringAfter('=', ""))
        }.orEmpty()
        fun first(key: String): String? = fields.firstOrNull { it.first == key }?.second

        return when (host) {
            "today", "home", "horoscope" -> Link(Page.Home)
            "moon" -> Link(Page.Moon)
            "journal" -> Link(Page.Journal)
            "explore" -> Link(Page.Explore)
            "profile" -> Link(Page.Profile)
            "tarot", "daily-card" -> Link(Page.Tarot)
            "sky", "celestial" -> {
                val event = first("event") ?: return Link(if (host == "sky") Page.Sky else Page.Events)
                event.takeIf(::validId)?.let { Link(Page.Event, it) }
            }
            "sky-event" -> singleId(fields)?.let { Link(Page.Event, it) }
            "read" -> singleId(fields)?.let { Link(Page.Read, it) }
            "natal" -> Link(Page.BirthChart, first("bigthree")?.lowercase(Locale.ROOT)
                ?.takeIf { it in setOf("sun", "moon", "rising") })
            "palm", "palmistry" -> Link(Page.Palm)
            "numerology" -> Link(Page.Numerology)
            "week", "your-week" -> Link(Page.Week)
            "sky-ahead", "transits" -> Link(Page.SkyAhead)
            "moon-ritual", "ritual" -> Link(Page.MoonRitual)
            "orba" -> Link(Page.Orba)
            "sound" -> Link(Page.Sound)
            "match", "compatibility" -> Link(Page.Compatibility)
            "invite" -> {
                val code = first("ref")
                if (code != null && code.length > 12) null else Link(Page.Invite, code)
            }
            "pro", "premium", "upgrade" -> Link(Page.Pro)
            "year-2027", "year2027", "forecast2027" -> Link(Page.Year2027)
            "ask" -> {
                val question = listOf("question", "q", "prefill").firstNotNullOfOrNull { key ->
                    first(key)?.trim()?.takeIf(String::isNotEmpty)?.let { bound(it, if (key == "question") 6000 else 300) }
                }
                Link(Page.Ask, question)
            }
            else -> null
        }
    }

    private fun decode(value: String): String = URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")

    private fun singleId(fields: List<Pair<String, String>>): String? =
        fields.singleOrNull()?.takeIf { it.first == "id" && validId(it.second) }?.second

    private fun validId(value: String): Boolean = value.length in 1..80 &&
        value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }

    private fun bound(text: String, max: Int): String {
        if (text.length <= max) return text
        val end = if (text[max - 1].isHighSurrogate()) max - 1 else max
        return text.substring(0, end)
    }
}
