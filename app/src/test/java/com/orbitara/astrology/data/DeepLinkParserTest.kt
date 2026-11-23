package com.orbitara.astrology.data

import com.orbitara.astrology.data.DeepLinkParser.Link
import com.orbitara.astrology.data.DeepLinkParser.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkParserTest {
    @Test fun `shared links and legacy notification routes reach the same destinations`() {
        val links = mapOf(
            "orbitara://moon" to Link(Page.Moon),
            "orbitara://sky" to Link(Page.Sky),
            "orbitara://celestial" to Link(Page.Events),
            "orbitara://sky-event?id=full_2026-10-26" to Link(Page.Event, "full_2026-10-26"),
            "orbitara://sky?event=full_2026-10-26" to Link(Page.Event, "full_2026-10-26"),
            "orbitara://read?id=planet_jupiter" to Link(Page.Read, "planet_jupiter"),
            "orbitara://natal?bigthree=Moon" to Link(Page.BirthChart, "moon"),
            "orbitara://natal/pdf" to Link(Page.ChartStudio),
            "orbitara://compatibility/report" to Link(Page.Compatibility),
            "orbitara://forecast2027" to Link(Page.Year2027),
            "orbitara://orba" to Link(Page.Orba),
            "orbitara://sound" to Link(Page.Sound),
            "orbitara://invite?ref=ABCD1234" to Link(Page.Invite, "ABCD1234"),
        )
        links.forEach { (url, expected) -> assertEquals(url, expected, DeepLinkParser.parse(url)) }
    }

    @Test fun `questions are decoded and bounded for an editable draft`() {
        assertEquals(Link(Page.Ask, "Work + home"), DeepLinkParser.parse("orbitara://ask?question=Work%20+%20home"))
        assertEquals(Link(Page.Ask, "Legacy prompt"), DeepLinkParser.parse("orbitara://ask?prefill=Legacy%20prompt"))
        assertEquals(Link(Page.Ask), DeepLinkParser.parse("orbitara://ask?q=%20"))
        assertEquals(Link(Page.Ask, "a".repeat(6000)), DeepLinkParser.parse("orbitara://ask?question=" + "a".repeat(6001)))
        assertEquals(Link(Page.Ask, "a".repeat(299)), DeepLinkParser.parse("orbitara://ask?q=" + "a".repeat(299) + "%F0%9F%8C%99"))
    }

    @Test fun `unknown or malformed URLs leave navigation alone`() {
        listOf(
            "https://myorbitara.app/ask",
            "orbitara:ask",
            "orbitara://user@ask?question=hello",
            "orbitara://ask:9999",
            "orbitara://profile/delete",
            "orbitara://moon#section",
            "orbitara://sky-event?id=x%2Fy",
            "orbitara://sky-event?id=x&id=y",
            "orbitara://read",
            "orbitara://read?id=x&extra=y",
            "orbitara://ask?question=%ZZ",
        ).forEach { url -> assertNull(url, DeepLinkParser.parse(url)) }
    }
}
