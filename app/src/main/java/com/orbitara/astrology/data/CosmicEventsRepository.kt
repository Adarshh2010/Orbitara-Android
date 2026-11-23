package com.orbitara.astrology.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Sky events from September 2026 to the end of 2028, every one computed or checked against
 * an ephemeris rather than typed in by hand.
 *
 * ## Where each kind of event comes from
 *
 * - Equinoxes, solstices, full Moons, retrogrades, oppositions and planet meetings were
 *   computed with PyEphem (VSOP87 / ELP lunar theory) and cross-checked against published
 *   dates: Mercury retrograde 24 Oct – 13 Nov 2026, Venus retrograde 3 Oct – 14 Nov 2026,
 *   Mars retrograde 10 Jan – 1 Apr 2027, Saturn opposition 4–5 Oct 2026.
 * - Supermoons: full Moons nearer than 361,500 km.
 * - Eclipses: NASA's Five Millennium Canon, each date confirmed by the Moon's ecliptic
 *   latitude at the new or full Moon. Faint penumbral lunar eclipses are left out.
 * - Meteor showers: International Meteor Organization peak nights and rates, with the Moon's
 *   phase on that night computed, so "dark sky" or "bright Moon" is true.
 *
 * The list this replaces had a total lunar eclipse on 7 Sep 2026 (it was 2025), a supermoon
 * on 5 Nov 2026 (no full Moon that day), a total lunar eclipse on 20 Feb 2027 (penumbral
 * only), a Venus–Jupiter conjunction that does not happen and a Saturn opposition five weeks
 * early.
 *
 * Instants are stored in UTC and shown in the phone's current time zone, so a full Moon
 * at 01:28 UTC on 24 December is 23 December in Los Angeles.
 *
 * To extend past 2028: rerun design_assets/tools/sky_events (the generator) and paste.
 */
object CosmicEventsRepository {

    private val displayFormatter: DateTimeFormatter
        get() = DateTimeFormatter.ofPattern(
            android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMdyyyy"),
            Locale.getDefault(),
        )

    private val shortFormatter: DateTimeFormatter
        get() = DateTimeFormatter.ofPattern(
            android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd"),
            Locale.getDefault(),
        )

    data class CelestialEvent(
        val id: String,
        val title: String,
        val subtitle: String,
        private val catalogueDate: LocalDate,
        /** Last day of a window (retrograde, meteor night); null for a single moment. */
        private val catalogueEndDate: LocalDate? = null,
        val type: EventType,
        val description: String,
        val impact: String,
        val startEpochMs: Long? = null,
        val endEpochMs: Long? = null,
    ) {
        fun dateIn(zone: ZoneId): LocalDate =
            startEpochMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: catalogueDate

        fun endDateIn(zone: ZoneId): LocalDate? =
            endEpochMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: catalogueEndDate

        val date: LocalDate get() = dateIn(ZoneId.systemDefault())
        val endDate: LocalDate? get() = endDateIn(ZoneId.systemDefault())

        val displayDate: String
            get() {
                val zone = ZoneId.systemDefault()
                val start = dateIn(zone)
                val end = endDateIn(zone)
                return if (end != null && end != start) {
                    val startFormat = if (start.year == end.year) shortFormatter else displayFormatter
                    "${start.format(startFormat)} \u2013 ${end.format(displayFormatter)}"
                } else start.format(displayFormatter)
            }

        /** True while the event is happening (inside its window, or on its day). */
        val isActive: Boolean
            get() {
                val today = LocalDate.now()
                return !today.isBefore(date) && !today.isAfter(endDate ?: date)
            }

        /** True until the event has finished. */
        val isUpcoming: Boolean
            get() = !LocalDate.now().isAfter(endDate ?: date)

        /** Starts within the next seven days. */
        val isImminent: Boolean
            get() = ChronoUnit.DAYS.between(LocalDate.now(), date) in 1..7

        val daysUntil: Long
            get() = ChronoUnit.DAYS.between(LocalDate.now(), date)

        val statusLabel: String
            get() = when {
                isActive -> "HAPPENING NOW"
                daysUntil == 1L -> "TOMORROW"
                daysUntil in 2..13 -> "IN $daysUntil DAYS"
                daysUntil in 14..60 -> "IN ${daysUntil / 7} WEEKS"
                isUpcoming -> displayDate
                else -> "PAST EVENT"
            }
    }

    enum class EventType(val label: String) {
        SOLAR_ECLIPSE("Solar Eclipse"),
        LUNAR_ECLIPSE("Lunar Eclipse"),
        METEOR_SHOWER("Meteor Shower"),
        CONJUNCTION("Planetary Conjunction"),
        OPPOSITION("Opposition"),
        SUPERMOON("Supermoon"),
        EQUINOX("Equinox / Solstice"),
        FULL_MOON("Full Moon"),
        RETROGRADE("Retrograde"),
    }

    private class Window(val start: LocalDate, val end: LocalDate?, val startMs: Long? = null, val endMs: Long? = null)

    private fun localDate(epochSecond: Long): LocalDate =
        Instant.ofEpochSecond(epochSecond).atZone(java.time.ZoneOffset.UTC).toLocalDate()

    /** A moment in UTC (and optionally the end of a window), as the reader's local dates. */
    private fun at(start: Long, end: Long? = null) =
        Window(localDate(start), end?.let(::localDate), start * 1000, end?.times(1000))

    /** A night-sky event: the evening of [date] into the next morning. */
    private fun night(date: LocalDate) = Window(date, date.plusDays(1))

    private fun ev(
        id: String, title: String, subtitle: String, w: Window, type: EventType,
        description: String, impact: String,
    ) = CelestialEvent(id, title, subtitle, w.start, w.end, type, description, impact, w.startMs, w.endMs)

    /** Every event, in date order. */
    val allEvents: List<CelestialEvent> = listOf(
        ev("season_2026-09-23", "September equinox", "Autumn begins in the north, spring in the south", at(1790121909L), EventType.EQUINOX,
            "The Sun crosses the equator heading south and day and night are close to equal everywhere on Earth.",
            "The Sun enters Libra. A season for balance, fairness and the relationships you rely on."),
        ev("full_2026-09-26", "Full Moon in Aries", "Harvest Moon", at(1790441337L), EventType.FULL_MOON,
            "The Harvest Moon is full in Aries, 379,435 km from Earth. The Harvest Moon is the full Moon closest to the September equinox.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Aries, the focus is courage and independence."),
        ev("rx_venus_2026-10-03", "Venus retrograde", "In Scorpio and Libra", at(1791007200L, 1794614400L), EventType.RETROGRADE,
            "Venus appears to move backwards against the stars for 41 days, in Scorpio and Libra. It is an optical effect of Earth overtaking, or being overtaken by, Venus in its orbit.",
            "Traditionally a time to review love and money rather than make big moves in either. Old flames and past spending habits tend to come back up for reconsideration."),
        ev("opp_saturn_2026-10-05", "Saturn at opposition", "Brightest of the year · up all night", at(1791158400L), EventType.OPPOSITION,
            "Earth passes between the Sun and Saturn. Saturn rises at sunset, is up all night and is at its brightest of the year (magnitude 0.3), in Aries.",
            "An opposition is a peak: whatever Saturn stands for in your life reaches full visibility. With Saturn in Aries, the theme is courage and independence."),
        ev("meteor_orionids_2026", "Orionid meteor shower", "Up to 20 an hour · bright Moon", night(LocalDate.of(2026, 10, 21)), EventType.METEOR_SHOWER,
            "The Orionids peak tonight, radiating from Orion. Under a dark sky you can see up to about 20 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("rx_mercury_2026-10-24", "Mercury retrograde", "In Scorpio", at(1792821600L, 1794592800L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 20 days, in Scorpio. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("full_2026-10-26", "Full Moon in Taurus", "Hunter's Moon", at(1792987904L), EventType.FULL_MOON,
            "The Hunter's Moon is full in Taurus, 368,872 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Taurus, the focus is comfort, money and the body."),
        ev("conj_mars_jupiter_2026-11-16", "Mars meets Jupiter", "1.2° apart · morning sky", at(1794787200L), EventType.CONJUNCTION,
            "Mars and Jupiter pass 1.2° apart in the sky, about a finger's width apart at arm's length. Look before sunrise, in the east.",
            "When Mars and Jupiter meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("meteor_leonids_2026", "Leonid meteor shower", "Up to 15 an hour · half Moon", night(LocalDate.of(2026, 11, 17)), EventType.METEOR_SHOWER,
            "The Leonids peak tonight, radiating from Leo. Under a dark sky you can see up to about 15 an hour at best; the Moon is half lit, so expect fewer faint meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2026-11-24", "Full Moon in Gemini", "Beaver Moon · Supermoon", at(1795532009L), EventType.SUPERMOON,
            "The Beaver Moon is full in Gemini, 360,765 km from Earth. That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Gemini, the focus is conversation and ideas."),
        ev("meteor_geminids_2026", "Geminid meteor shower", "Up to 150 an hour · dark sky", night(LocalDate.of(2026, 12, 14)), EventType.METEOR_SHOWER,
            "The Geminids peak tonight, radiating from Gemini. Under a dark sky you can see up to about 150 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("season_2026-12-21", "December solstice", "Shortest day in the north, longest in the south", at(1797886199L), EventType.EQUINOX,
            "The Sun reaches its most southerly point in the sky. In the Northern Hemisphere this is the shortest day of the year; in the Southern Hemisphere, the longest.",
            "The Sun enters Capricorn. A season for long-term plans, commitment and steady work."),
        ev("full_2026-12-24", "Full Moon in Cancer", "Cold Moon · Supermoon", at(1798075689L), EventType.SUPERMOON,
            "The Cold Moon is full in Cancer, 356,738 km from Earth. That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon. It is the closest full Moon of 2026.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Cancer, the focus is home and family."),
        ev("meteor_quadrantids_2027", "Quadrantid meteor shower", "Up to 120 an hour · dark sky", night(LocalDate.of(2027, 1, 3)), EventType.METEOR_SHOWER,
            "The Quadrantids peak tonight, radiating from Boötes. Under a dark sky you can see up to about 120 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("rx_mars_2027-01-10", "Mars retrograde", "In Virgo and Leo", at(1799582400L, 1806580800L), EventType.RETROGRADE,
            "Mars appears to move backwards against the stars for 81 days, in Virgo and Leo. It is an optical effect of Earth overtaking, or being overtaken by, Mars in its orbit.",
            "Traditionally a time when drive turns inward. Projects stall and tempers run short; better for rethinking plans than forcing them."),
        ev("full_2027-01-22", "Full Moon in Leo", "Wolf Moon · Supermoon", at(1800620238L), EventType.SUPERMOON,
            "The Wolf Moon is full in Leo, 357,644 km from Earth. That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon. It is the closest full Moon of 2027.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Leo, the focus is pride, play and being seen."),
        ev("eclipse_2027-02-06", "Annular solar eclipse", "A ring of sunlight over South America and West Africa", at(1801929360L), EventType.SOLAR_ECLIPSE,
            "The Moon covers the centre of the Sun, leaving a bright ring. The ring is seen along a path across Chile, Argentina, the Atlantic and West Africa; much of South America and Africa see a partial eclipse. Never look at the Sun without proper eclipse glasses.",
            "Solar eclipses are read as fresh starts that arrive before you feel ready. Something new opens in the area of life ruled by Aquarius: friends, groups and plans for the future."),
        ev("rx_mercury_2027-02-09", "Mercury retrograde", "In Pisces and Aquarius", at(1802196000L, 1804075200L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 21 days, in Pisces and Aquarius. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("opp_jupiter_2027-02-11", "Jupiter at opposition", "Brightest of the year · up all night", at(1802304000L), EventType.OPPOSITION,
            "Earth passes between the Sun and Jupiter. Jupiter rises at sunset, is up all night and is at its brightest of the year (magnitude -2.4), in Leo.",
            "An opposition is a peak: whatever Jupiter stands for in your life reaches full visibility. With Jupiter in Leo, the theme is pride, play and being seen."),
        ev("opp_mars_2027-02-20", "Mars at opposition", "Brightest of the year · up all night", at(1803081600L), EventType.OPPOSITION,
            "Earth passes between the Sun and Mars. Mars rises at sunset, is up all night and is at its brightest of the year (magnitude -1.1), in Virgo.",
            "An opposition is a peak: whatever Mars stands for in your life reaches full visibility. With Mars in Virgo, the theme is health, work and small details."),
        ev("full_2027-02-20", "Full Moon in Virgo", "Snow Moon", at(1803165814L), EventType.FULL_MOON,
            "The Snow Moon is full in Virgo, 363,306 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Virgo, the focus is health, work and small details."),
        ev("season_2027-03-20", "March equinox", "Spring begins in the north, autumn in the south", at(1805574272L), EventType.EQUINOX,
            "The Sun crosses the equator heading north and day and night are close to equal everywhere on Earth.",
            "The Sun enters Aries, the start of the astrological year. A natural point to begin something new and give it your full attention."),
        ev("full_2027-03-22", "Full Moon in Libra", "Worm Moon", at(1805712223L), EventType.FULL_MOON,
            "The Worm Moon is full in Libra, 372,527 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Libra, the focus is relationships and fairness."),
        ev("full_2027-04-20", "Full Moon in Scorpio", "Pink Moon", at(1808260024L), EventType.FULL_MOON,
            "The Pink Moon is full in Scorpio, 383,430 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Scorpio, the focus is intimacy, trust and what is hidden."),
        ev("meteor_lyrids_2027", "Lyrid meteor shower", "Up to 18 an hour · bright Moon", night(LocalDate.of(2027, 4, 22)), EventType.METEOR_SHOWER,
            "The Lyrids peak tonight, radiating from Lyra. Under a dark sky you can see up to about 18 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("meteor_eta_aquariids_2027", "Eta Aquariid meteor shower", "Up to 50 an hour · dark sky", night(LocalDate.of(2027, 5, 6)), EventType.METEOR_SHOWER,
            "The Eta Aquariids peak tonight, radiating from Aquarius. Under a dark sky you can see up to about 50 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("conj_venus_saturn_2027-05-08", "Venus meets Saturn", "0.7° apart · morning sky", at(1809734400L), EventType.CONJUNCTION,
            "Venus and Saturn pass 0.7° apart in the sky, close enough to cover both with a fingertip held at arm's length. Look before sunrise, in the east.",
            "When Venus and Saturn meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("full_2027-05-20", "Full Moon in Scorpio", "Flower Moon", at(1810810735L), EventType.FULL_MOON,
            "The Flower Moon is full in Scorpio, 393,902 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Scorpio, the focus is intimacy, trust and what is hidden."),
        ev("rx_mercury_2027-06-10", "Mercury retrograde", "In Cancer and Gemini", at(1812650400L, 1814724000L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 24 days, in Cancer and Gemini. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("full_2027-06-19", "Full Moon in Sagittarius", "Strawberry Moon", at(1813365854L), EventType.FULL_MOON,
            "The Strawberry Moon is full in Sagittarius, 401,952 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Sagittarius, the focus is travel, beliefs and freedom."),
        ev("season_2027-06-21", "June solstice", "Longest day in the north, shortest in the south", at(1813587050L), EventType.EQUINOX,
            "The Sun reaches its most northerly point in the sky. In the Northern Hemisphere this is the longest day of the year; in the Southern Hemisphere, the shortest.",
            "The Sun enters Cancer. Attention turns to home, family and the people who make you feel safe."),
        ev("full_2027-07-18", "Full Moon in Capricorn", "Buck Moon", at(1815925488L), EventType.FULL_MOON,
            "The Buck Moon is full in Capricorn, 405,979 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Capricorn, the focus is career and responsibility."),
        ev("eclipse_2027-08-02", "Total solar eclipse", "Up to 6 minutes of totality over Spain, North Africa and Egypt", at(1817201100L), EventType.SOLAR_ECLIPSE,
            "One of the longest total eclipses of the century. Totality crosses southern Spain, Morocco, Algeria, Tunisia, Libya, Egypt (over six minutes at Luxor), Saudi Arabia and Yemen. Europe, Africa and the Middle East see a partial eclipse. Never look at the Sun without proper eclipse glasses.",
            "A total eclipse in Leo is read as a turning point for confidence, creativity and being seen. Beginnings made around now tend to matter for years."),
        ev("meteor_perseids_2027", "Perseid meteor shower", "Up to 100 an hour · bright Moon", night(LocalDate.of(2027, 8, 12)), EventType.METEOR_SHOWER,
            "The Perseids peak tonight, radiating from Perseus. Under a dark sky you can see up to about 100 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2027-08-17", "Full Moon in Aquarius", "Sturgeon Moon", at(1818487715L), EventType.FULL_MOON,
            "The Sturgeon Moon is full in Aquarius, 405,080 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Aquarius, the focus is friends, community and the future."),
        ev("full_2027-09-15", "Full Moon in Pisces", "Harvest Moon", at(1821049406L), EventType.FULL_MOON,
            "The Harvest Moon is full in Pisces, 399,353 km from Earth. The Harvest Moon is the full Moon closest to the September equinox.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Pisces, the focus is rest, dreams and compassion."),
        ev("season_2027-09-23", "September equinox", "Autumn begins in the north, spring in the south", at(1821679292L), EventType.EQUINOX,
            "The Sun crosses the equator heading south and day and night are close to equal everywhere on Earth.",
            "The Sun enters Libra. A season for balance, fairness and the relationships you rely on."),
        ev("rx_mercury_2027-10-07", "Mercury retrograde", "In Scorpio and Libra", at(1822910400L, 1824724800L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 21 days, in Scorpio and Libra. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("full_2027-10-15", "Full Moon in Aries", "Hunter's Moon", at(1823608015L), EventType.FULL_MOON,
            "The Hunter's Moon is full in Aries, 389,938 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Aries, the focus is courage and independence."),
        ev("opp_saturn_2027-10-18", "Saturn at opposition", "Brightest of the year · up all night", at(1823817600L), EventType.OPPOSITION,
            "Earth passes between the Sun and Saturn. Saturn rises at sunset, is up all night and is at its brightest of the year (magnitude 0.1), in Aries.",
            "An opposition is a peak: whatever Saturn stands for in your life reaches full visibility. With Saturn in Aries, the theme is courage and independence."),
        ev("meteor_orionids_2027", "Orionid meteor shower", "Up to 20 an hour · half Moon", night(LocalDate.of(2027, 10, 21)), EventType.METEOR_SHOWER,
            "The Orionids peak tonight, radiating from Orion. Under a dark sky you can see up to about 20 an hour at best; the Moon is half lit, so expect fewer faint meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2027-11-14", "Full Moon in Taurus", "Beaver Moon", at(1826162750L), EventType.FULL_MOON,
            "The Beaver Moon is full in Taurus, 378,766 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Taurus, the focus is comfort, money and the body."),
        ev("meteor_leonids_2027", "Leonid meteor shower", "Up to 15 an hour · bright Moon", night(LocalDate.of(2027, 11, 17)), EventType.METEOR_SHOWER,
            "The Leonids peak tonight, radiating from Leo. Under a dark sky you can see up to about 15 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("conj_venus_mars_2027-11-25", "Venus meets Mars", "0.3° apart · evening sky", at(1827100800L), EventType.CONJUNCTION,
            "Venus and Mars pass 0.3° apart in the sky, close enough to cover both with a fingertip held at arm's length. Look after sunset, in the west.",
            "When Venus and Mars meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("full_2027-12-13", "Full Moon in Gemini", "Cold Moon", at(1828714122L), EventType.FULL_MOON,
            "The Cold Moon is full in Gemini, 368,141 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Gemini, the focus is conversation and ideas."),
        ev("meteor_geminids_2027", "Geminid meteor shower", "Up to 150 an hour · bright Moon", night(LocalDate.of(2027, 12, 14)), EventType.METEOR_SHOWER,
            "The Geminids peak tonight, radiating from Gemini. Under a dark sky you can see up to about 150 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("season_2027-12-22", "December solstice", "Shortest day in the north, longest in the south", at(1829443313L), EventType.EQUINOX,
            "The Sun reaches its most southerly point in the sky. In the Northern Hemisphere this is the shortest day of the year; in the Southern Hemisphere, the longest.",
            "The Sun enters Capricorn. A season for long-term plans, commitment and steady work."),
        ev("meteor_quadrantids_2028", "Quadrantid meteor shower", "Up to 120 an hour · half Moon", night(LocalDate.of(2028, 1, 3)), EventType.METEOR_SHOWER,
            "The Quadrantids peak tonight, radiating from Boötes. Under a dark sky you can see up to about 120 an hour at best; the Moon is half lit, so expect fewer faint meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("conj_mercury_mars_2028-01-09", "Mercury meets Mars", "0.7° apart · evening sky", at(1830988800L), EventType.CONJUNCTION,
            "Mercury and Mars pass 0.7° apart in the sky, close enough to cover both with a fingertip held at arm's length. Look after sunset, in the west.",
            "When Mercury and Mars meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("eclipse_2028-01-12", "Partial lunar eclipse", "A small bite from the Wolf Moon, seen from the Americas, Europe and Africa", at(1831262580L), EventType.LUNAR_ECLIPSE,
            "A small part of the full Moon passes through Earth's shadow. Visible where the Moon is up: the Americas, Europe and Africa.",
            "Lunar eclipses bring endings and release. In Cancer, the focus is home, family and old emotional patterns."),
        ev("rx_mercury_2028-01-24", "Mercury retrograde", "In Aquarius", at(1832328000L, 1834142400L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 21 days, in Aquarius. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("eclipse_2028-01-26", "Annular solar eclipse", "A ring of sunlight over Ecuador, Peru, Brazil, Spain and Portugal", at(1832512320L), EventType.SOLAR_ECLIPSE,
            "The Moon covers the centre of the Sun, leaving a bright ring along a path from Ecuador and Peru across Brazil and the Atlantic to Portugal and Spain at sunset. The Americas and Western Europe see a partial eclipse. Never look at the Sun without proper eclipse glasses.",
            "A solar eclipse in Aquarius opens a new chapter with friends, communities and your hopes for the future."),
        ev("full_2028-02-10", "Full Moon in Leo", "Snow Moon · Supermoon", at(1833807820L), EventType.SUPERMOON,
            "The Snow Moon is full in Leo, 356,721 km from Earth. That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon. It is the closest full Moon of 2028.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Leo, the focus is pride, play and being seen."),
        ev("full_2028-03-11", "Full Moon in Virgo", "Worm Moon · Supermoon", at(1836349559L), EventType.SUPERMOON,
            "The Worm Moon is full in Virgo, 358,071 km from Earth. That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Virgo, the focus is health, work and small details."),
        ev("opp_jupiter_2028-03-13", "Jupiter at opposition", "Brightest of the year · up all night", at(1836518400L), EventType.OPPOSITION,
            "Earth passes between the Sun and Jupiter. Jupiter rises at sunset, is up all night and is at its brightest of the year (magnitude -2.3), in Virgo.",
            "An opposition is a peak: whatever Jupiter stands for in your life reaches full visibility. With Jupiter in Virgo, the theme is health, work and small details."),
        ev("season_2028-03-20", "March equinox", "Spring begins in the north, autumn in the south", at(1837131417L), EventType.EQUINOX,
            "The Sun crosses the equator heading north and day and night are close to equal everywhere on Earth.",
            "The Sun enters Aries, the start of the astrological year. A natural point to begin something new and give it your full attention."),
        ev("full_2028-04-09", "Full Moon in Libra", "Pink Moon", at(1838888791L), EventType.FULL_MOON,
            "The Pink Moon is full in Libra, 363,866 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Libra, the focus is relationships and fairness."),
        ev("meteor_lyrids_2028", "Lyrid meteor shower", "Up to 18 an hour · dark sky", night(LocalDate.of(2028, 4, 22)), EventType.METEOR_SHOWER,
            "The Lyrids peak tonight, radiating from Lyra. Under a dark sky you can see up to about 18 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("meteor_eta_aquariids_2028", "Eta Aquariid meteor shower", "Up to 50 an hour · bright Moon", night(LocalDate.of(2028, 5, 6)), EventType.METEOR_SHOWER,
            "The Eta Aquariids peak tonight, radiating from Aquarius. Under a dark sky you can see up to about 50 an hour at best; a bright Moon will wash out the fainter meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2028-05-08", "Full Moon in Scorpio", "Flower Moon", at(1841428130L), EventType.FULL_MOON,
            "The Flower Moon is full in Scorpio, 372,913 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Scorpio, the focus is intimacy, trust and what is hidden."),
        ev("rx_venus_2028-05-11", "Venus retrograde", "In Gemini", at(1841616000L, 1845331200L), EventType.RETROGRADE,
            "Venus appears to move backwards against the stars for 43 days, in Gemini. It is an optical effect of Earth overtaking, or being overtaken by, Venus in its orbit.",
            "Traditionally a time to review love and money rather than make big moves in either. Old flames and past spending habits tend to come back up for reconsideration."),
        ev("rx_mercury_2028-05-21", "Mercury retrograde", "In Gemini", at(1842501600L, 1844575200L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 24 days, in Gemini. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("full_2028-06-07", "Full Moon in Sagittarius", "Strawberry Moon", at(1843970921L), EventType.FULL_MOON,
            "The Strawberry Moon is full in Sagittarius, 383,575 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Sagittarius, the focus is travel, beliefs and freedom."),
        ev("season_2028-06-20", "June solstice", "Longest day in the north, shortest in the south", at(1845144120L), EventType.EQUINOX,
            "The Sun reaches its most northerly point in the sky. In the Northern Hemisphere this is the longest day of the year; in the Southern Hemisphere, the shortest.",
            "The Sun enters Cancer. Attention turns to home, family and the people who make you feel safe."),
        ev("eclipse_2028-07-06", "Partial lunar eclipse", "Seen from Africa, Asia and Australia", at(1846519800L), EventType.LUNAR_ECLIPSE,
            "Part of the full Moon passes through Earth's shadow. Visible where the Moon is up: Africa, Europe in the east, Asia and Australia.",
            "Lunar eclipses bring endings and release. In Capricorn, the focus is work, ambition and responsibilities you have outgrown."),
        ev("eclipse_2028-07-22", "Total solar eclipse", "Totality over Australia, including Sydney, and New Zealand", at(1847847660L), EventType.SOLAR_ECLIPSE,
            "The path of totality crosses Western Australia, the Northern Territory, Queensland and New South Wales, passing over Sydney, then the South Island of New Zealand. All of Australia and New Zealand see at least a partial eclipse. Never look at the Sun without proper eclipse glasses.",
            "A total eclipse in Cancer is read as a new beginning at home and in family life, one whose effects unfold over the following year."),
        ev("full_2028-08-05", "Full Moon in Aquarius", "Sturgeon Moon", at(1849075782L), EventType.FULL_MOON,
            "The Sturgeon Moon is full in Aquarius, 402,068 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Aquarius, the focus is friends, community and the future."),
        ev("meteor_perseids_2028", "Perseid meteor shower", "Up to 100 an hour · half Moon", night(LocalDate.of(2028, 8, 12)), EventType.METEOR_SHOWER,
            "The Perseids peak tonight, radiating from Perseus. Under a dark sky you can see up to about 100 an hour at best; the Moon is half lit, so expect fewer faint meteors. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2028-09-03", "Full Moon in Pisces", "Corn Moon", at(1851637649L), EventType.FULL_MOON,
            "The Corn Moon is full in Pisces, 406,158 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Pisces, the focus is rest, dreams and compassion."),
        ev("rx_mercury_2028-09-19", "Mercury retrograde", "In Libra", at(1852999200L, 1854878400L), EventType.RETROGRADE,
            "Mercury appears to move backwards against the stars for 21 days, in Libra. It is an optical effect of Earth overtaking, or being overtaken by, Mercury in its orbit.",
            "Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting."),
        ev("season_2028-09-22", "September equinox", "Autumn begins in the north, spring in the south", at(1853235916L), EventType.EQUINOX,
            "The Sun crosses the equator heading south and day and night are close to equal everywhere on Earth.",
            "The Sun enters Libra. A season for balance, fairness and the relationships you rely on."),
        ev("full_2028-10-03", "Full Moon in Aries", "Harvest Moon", at(1854203093L), EventType.FULL_MOON,
            "The Harvest Moon is full in Aries, 405,157 km from Earth. The Harvest Moon is the full Moon closest to the September equinox.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Aries, the focus is courage and independence."),
        ev("meteor_orionids_2028", "Orionid meteor shower", "Up to 20 an hour · dark sky", night(LocalDate.of(2028, 10, 21)), EventType.METEOR_SHOWER,
            "The Orionids peak tonight, radiating from Orion. Under a dark sky you can see up to about 20 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("conj_mercury_jupiter_2028-10-22", "Mercury meets Jupiter", "1.0° apart · morning sky", at(1855828800L), EventType.CONJUNCTION,
            "Mercury and Jupiter pass 1.0° apart in the sky, about a finger's width apart at arm's length. Look before sunrise, in the east.",
            "When Mercury and Jupiter meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("opp_saturn_2028-10-31", "Saturn at opposition", "Brightest of the year · up all night", at(1856563200L), EventType.OPPOSITION,
            "Earth passes between the Sun and Saturn. Saturn rises at sunset, is up all night and is at its brightest of the year (magnitude -0.1), in Taurus.",
            "An opposition is a peak: whatever Saturn stands for in your life reaches full visibility. With Saturn in Taurus, the theme is comfort, money and the body."),
        ev("full_2028-11-02", "Full Moon in Taurus", "Beaver Moon", at(1856769435L), EventType.FULL_MOON,
            "The Beaver Moon is full in Taurus, 399,076 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Taurus, the focus is comfort, money and the body."),
        ev("conj_venus_jupiter_2028-11-10", "Venus meets Jupiter", "0.6° apart · morning sky", at(1857427200L), EventType.CONJUNCTION,
            "Venus and Jupiter pass 0.6° apart in the sky, close enough to cover both with a fingertip held at arm's length. Look before sunrise, in the east.",
            "When Venus and Jupiter meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."),
        ev("meteor_leonids_2028", "Leonid meteor shower", "Up to 15 an hour · dark sky", night(LocalDate.of(2028, 11, 17)), EventType.METEOR_SHOWER,
            "The Leonids peak tonight, radiating from Leo. Under a dark sky you can see up to about 15 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("full_2028-12-02", "Full Moon in Gemini", "Cold Moon", at(1859334008L), EventType.FULL_MOON,
            "The Cold Moon is full in Gemini, 389,147 km from Earth.",
            "A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting. In Gemini, the focus is conversation and ideas."),
        ev("meteor_geminids_2028", "Geminid meteor shower", "Up to 150 an hour · dark sky", night(LocalDate.of(2028, 12, 14)), EventType.METEOR_SHOWER,
            "The Geminids peak tonight, radiating from Gemini. Under a dark sky you can see up to about 150 an hour at best; dark skies, the Moon is thin. Look after midnight, away from city lights.",
            "Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."),
        ev("season_2028-12-21", "December solstice", "Shortest day in the north, longest in the south", at(1860999563L), EventType.EQUINOX,
            "The Sun reaches its most southerly point in the sky. In the Northern Hemisphere this is the shortest day of the year; in the Southern Hemisphere, the longest.",
            "The Sun enters Capricorn. A season for long-term plans, commitment and steady work."),
        ev("eclipse_2028-12-31", "Total lunar eclipse", "A red Moon on New Year's Eve, and a Blue Moon", at(1861894080L), EventType.LUNAR_ECLIPSE,
            "The whole full Moon passes into Earth's shadow and turns copper-red. Visible where the Moon is up: Europe, Africa, Asia and Australia. It is also the second full Moon of December, a Blue Moon.",
            "A total lunar eclipse in Cancer closes a chapter at home and in family life, right as the year turns."),
    ).sortedBy { it.date }

    fun activeEvents(): List<CelestialEvent> = allEvents.filter { it.isActive }

    fun upcomingEvents(): List<CelestialEvent> = allEvents.filter { it.isUpcoming && !it.isActive }

    fun imminentEvents(): List<CelestialEvent> = allEvents.filter { it.isImminent }

    /**
     * What is happening now and what is coming, in date order.
     *
     * Chronological, not shuffled: the previous version shuffled future events by day and cut
     * the list at eight, so the "next" event shown was often not the next one.
     */
    fun displayEvents(limit: Int = 24): List<CelestialEvent> =
        allEvents.filter { it.isUpcoming }.sortedBy { it.date }.take(limit)

    fun hasNoteworthyEvents(): Boolean = activeEvents().isNotEmpty() || imminentEvents().isNotEmpty()

    fun findById(id: String): CelestialEvent? = allEvents.find { it.id == id }
}
