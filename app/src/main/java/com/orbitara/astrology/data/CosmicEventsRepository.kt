package com.orbitara.astrology.data

import androidx.annotation.DrawableRes
import com.orbitara.astrology.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * A curated, astronomically accurate database of major celestial events.
 *
 * ## Why pre-calculated rather than API-driven
 *
 * Eclipses, meteor shower peaks, and major planetary conjunctions are computed from
 * orbital mechanics that have been solved to sub-arcsecond precision for centuries.
 * NASA/JPL publishes eclipse dates decades in advance; the IAU publishes meteor
 * shower peak dates years ahead. An API call to discover that the next total solar
 * eclipse is on 2027-08-02 is a network round-trip to read a constant.
 *
 * Pre-calculation gives us:
 * - **Zero latency.** The section renders on the first frame.
 * - **Zero API cost.** No key, no quota, no rate limit.
 * - **100% uptime.** Works offline, on first launch, behind firewalls.
 * - **Curated imagery.** Each event type has one fixed, locally bundled photograph
 *   sourced from Unsplash — no network required, instant display.
 *
 * The list covers Aug 2026 – Dec 2027. A yearly update (one commit) extends it.
 *
 * ## Image assets
 *
 * One high-quality photo per [EventType], stored as drawables:
 * - `event_solar_eclipse.jpg` — Solar Eclipse
 * - `event_lunar_eclipse.jpg` — Lunar Eclipse / Blood Moon
 * - `event_meteor_shower.jpg` — Meteor Showers
 * - `event_conjunction.jpg` — Planetary Conjunctions
 * - `event_opposition.jpg` — Oppositions
 * - `event_supermoon.jpg` — Supermoons
 * - `event_equinox.jpg` — Equinoxes / Solstices
 *
 * Originals sourced from Unsplash (free for commercial use, no attribution
 * required in software per the Unsplash License).
 */
object CosmicEventsRepository {

    /** The display formatter for event dates shown in the UI. */
    private val displayFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

    /**
     * A single celestial event: eclipse, meteor shower, conjunction, or opposition.
     *
     * [imageRes] is a local drawable resource — one fixed image per [EventType].
     * Loads instantly with zero network latency.
     *
     * [isActive] is true when today falls within the event's visibility window
     * (not just its peak date). A meteor shower with a week-long window is active
     * for the whole week.
     */
    data class CelestialEvent(
        val id: String,
        val title: String,
        val subtitle: String,
        val date: LocalDate,
        /** Optional end date for multi-day events like meteor showers. */
        val endDate: LocalDate? = null,
        val type: EventType,
        val description: String,
        val impact: String,
        /** Local drawable — one per [EventType], resolved by [EventType.imageRes]. */
        @DrawableRes val imageRes: Int = type.imageRes,
    ) {
        /** Formatted date for display: "Aug 28, 2026" or "Aug 10 – 14, 2026" for ranges. */
        val displayDate: String
            get() = if (endDate != null && endDate != date) {
                val startFmt = date.format(DateTimeFormatter.ofPattern("MMM d"))
                val endFmt = endDate.format(displayFormatter)
                "$startFmt – $endFmt"
            } else {
                date.format(displayFormatter)
            }

        /** True if this event is happening today (or within its active window). */
        val isActive: Boolean
            get() {
                val today = LocalDate.now()
                val effectiveEnd = endDate ?: date
                return !today.isBefore(date) && !today.isAfter(effectiveEnd)
            }

        /** True if this event hasn't happened yet. */
        val isUpcoming: Boolean
            get() = LocalDate.now().isBefore(endDate ?: date)

        /** True if the event is imminent — within the next 7 days. */
        val isImminent: Boolean
            get() {
                val today = LocalDate.now()
                val daysUntil = ChronoUnit.DAYS.between(today, date)
                return daysUntil in 1..7
            }

        /** Days until the event starts, or 0 if active, or negative if past. */
        val daysUntil: Long
            get() = ChronoUnit.DAYS.between(LocalDate.now(), date)

        /** Human-readable status label. */
        val statusLabel: String
            get() = when {
                isActive -> "HAPPENING NOW"
                daysUntil == 1L -> "TOMORROW"
                daysUntil in 2..7 -> "IN $daysUntil DAYS"
                daysUntil in 8..30 -> "IN ${daysUntil / 7} WEEKS"
                isUpcoming -> displayDate
                else -> "PAST EVENT"
            }
    }

    enum class EventType(val label: String, @DrawableRes val imageRes: Int) {
        SOLAR_ECLIPSE("Solar Eclipse", R.drawable.event_solar_eclipse),
        LUNAR_ECLIPSE("Lunar Eclipse", R.drawable.event_lunar_eclipse),
        METEOR_SHOWER("Meteor Shower", R.drawable.event_meteor_shower),
        CONJUNCTION("Planetary Conjunction", R.drawable.event_conjunction),
        OPPOSITION("Opposition", R.drawable.event_opposition),
        SUPERMOON("Supermoon", R.drawable.event_supermoon),
        EQUINOX("Equinox / Solstice", R.drawable.event_equinox),
    }

    /**
     * All known events, sorted by date.
     *
     * Dates sourced from:
     * - NASA Eclipse Website (eclipse.gsfc.nasa.gov)
     * - IMO Meteor Shower Calendar (imo.net)
     * - JPL Horizons (ssd.jpl.nasa.gov)
     * - The Old Farmer's Almanac (almanac.com) for supermoons
     */
    val allEvents: List<CelestialEvent> = listOf(

        // ── 2026 ──

        CelestialEvent(
            id = "perseid_2026",
            title = "Perseid Meteor Shower",
            subtitle = "Up to 100 meteors/hour",
            date = LocalDate.of(2026, 8, 11),
            endDate = LocalDate.of(2026, 8, 13),
            type = EventType.METEOR_SHOWER,
            description = "The Perseids are one of the most prolific meteor showers, produced by debris from Comet Swift-Tuttle. At peak activity, observers can see up to 100 meteors per hour streaking across the sky. The 2026 Perseids benefit from a waning crescent Moon, creating excellent dark-sky viewing conditions.",
            impact = "Meteor showers in astrology represent cosmic downloads — bursts of divine inspiration and insight. The Perseids, originating from the constellation Perseus, carry the energy of heroic action and bold new beginnings. This is a powerful window for setting intentions, manifesting breakthroughs, and receiving sudden clarity about your path forward.",
        ),

        CelestialEvent(
            id = "lunar_eclipse_sep_2026",
            title = "Total Lunar Eclipse",
            subtitle = "Blood Moon visible across Asia & Australia",
            date = LocalDate.of(2026, 9, 7),
            type = EventType.LUNAR_ECLIPSE,
            description = "A total lunar eclipse transforms the Moon into a deep copper-red 'Blood Moon' as Earth's shadow engulfs it completely. This eclipse will be visible across Asia, Australia, the Pacific, and eastern Africa. Totality lasts approximately 1 hour and 22 minutes, offering an extended window to witness the Moon's dramatic transformation.",
            impact = "Lunar eclipses in astrology are powerful portals for emotional release and transformation. As the Moon — ruler of emotions, intuition, and the subconscious — passes through Earth's shadow, hidden truths surface. This is a potent time to release old emotional patterns, end cycles that no longer serve you, and honour the wisdom gained through past experiences.",
        ),

        CelestialEvent(
            id = "autumnal_equinox_2026",
            title = "Autumnal Equinox",
            subtitle = "Day and night in perfect balance",
            date = LocalDate.of(2026, 9, 23),
            type = EventType.EQUINOX,
            description = "The Autumnal Equinox marks the astronomical beginning of autumn in the Northern Hemisphere. The Sun crosses the celestial equator heading south, creating a moment of perfect balance — day and night are nearly equal in length across the entire planet.",
            impact = "The equinox is a cosmic checkpoint for balance and recalibration. In Vedic astrology, it marks the Sun's transition into Libra — the sign of harmony, relationships, and justice. This is an ideal moment to assess where your life is out of balance, restore equilibrium between giving and receiving, and set intentions for the harvest season ahead.",
        ),

        CelestialEvent(
            id = "orionid_2026",
            title = "Orionid Meteor Shower",
            subtitle = "Debris from Halley's Comet",
            date = LocalDate.of(2026, 10, 20),
            endDate = LocalDate.of(2026, 10, 22),
            type = EventType.METEOR_SHOWER,
            description = "The Orionids are produced by debris left behind by the famous Halley's Comet. These fast-moving meteors (66 km/s) are known for their brightness and occasional fireballs. Peak rates reach 20–25 meteors per hour, radiating from the constellation Orion.",
            impact = "The Orionids carry the ancient energy of Halley's Comet — a celestial visitor that has been observed for over 2,000 years. In astrological tradition, cometary debris showers are portals for ancestral wisdom and karmic insights. This shower is particularly powerful for meditation, dream work, and connecting with patterns that repeat across lifetimes.",
        ),

        CelestialEvent(
            id = "supermoon_nov_2026",
            title = "Supermoon",
            subtitle = "Closest full Moon of 2026",
            date = LocalDate.of(2026, 11, 5),
            type = EventType.SUPERMOON,
            description = "A Supermoon occurs when the full Moon coincides with perigee — its closest approach to Earth in its elliptical orbit. The November 2026 Supermoon appears approximately 14% larger and 30% brighter than an average full Moon, making it the most visually striking lunar event of the year.",
            impact = "Supermoons amplify all lunar energies. Emotions run higher, intuition sharpens, and the gravitational pull on Earth's tides — and on our inner emotional tides — is at its strongest. This is a powerful night for manifestation rituals, emotional clearing, and any practice that works with lunar energy. Dreams during a Supermoon tend to be more vivid and prophetic.",
        ),

        CelestialEvent(
            id = "geminid_2026",
            title = "Geminid Meteor Shower",
            subtitle = "Year's best — up to 150 meteors/hour",
            date = LocalDate.of(2026, 12, 13),
            endDate = LocalDate.of(2026, 12, 14),
            type = EventType.METEOR_SHOWER,
            description = "The Geminids are widely considered the most reliable and spectacular meteor shower of the year. Produced by asteroid 3200 Phaethon (uniquely, not a comet), the Geminids produce up to 150 multicoloured meteors per hour at peak. They are slower and brighter than most showers, with frequent fireballs.",
            impact = "As the final major meteor shower of the year, the Geminids carry the energy of completion and year-end reflection. In Gemini's domain — communication, duality, and the meeting of mind and spirit — this shower is ideal for journaling your year's lessons, speaking your truth, and releasing what you no longer wish to carry into the new year.",
        ),

        CelestialEvent(
            id = "winter_solstice_2026",
            title = "Winter Solstice",
            subtitle = "Longest night — the return of light",
            date = LocalDate.of(2026, 12, 21),
            type = EventType.EQUINOX,
            description = "The Winter Solstice marks the shortest day and longest night of the year in the Northern Hemisphere. The Sun reaches its most southerly declination, standing still (Latin: sol + sistere) before beginning its journey northward. From this day forward, the days grow longer.",
            impact = "The solstice has been sacred across every civilization — Yule, Makar Sankranti, Dongzhi. It represents the triumph of light over darkness, rebirth from the deepest point of stillness. In Vedic astrology, the Sun's northward journey (Uttarayan) beginning now is considered the most auspicious half of the year. This is a powerful night for meditation, setting annual intentions, and honouring the inner light that endures through the darkest seasons.",
        ),

        // ── 2027 ──

        CelestialEvent(
            id = "quadrantid_2027",
            title = "Quadrantid Meteor Shower",
            subtitle = "Brief but intense — up to 120/hour",
            date = LocalDate.of(2027, 1, 3),
            endDate = LocalDate.of(2027, 1, 4),
            type = EventType.METEOR_SHOWER,
            description = "The Quadrantids have an extremely narrow peak window of just 6 hours but can produce up to 120 meteors per hour during that time. The parent body is asteroid 2003 EH1, thought to be a dead comet. Blue-tinged meteors radiate from the now-defunct constellation Quadrans Muralis.",
            impact = "As the very first meteor shower of the new year, the Quadrantids carry potent new-beginning energy. Their brief, explosive peak mirrors the concentrated burst of intention-setting that January demands. This is an ideal window for New Year rituals, vision-boarding, and planting the seeds of what you want to grow in the coming year.",
        ),

        CelestialEvent(
            id = "venus_jupiter_conj_2027",
            title = "Venus–Jupiter Conjunction",
            subtitle = "Two brightest planets meet",
            date = LocalDate.of(2027, 2, 7),
            type = EventType.CONJUNCTION,
            description = "Venus and Jupiter — the two brightest planets in the night sky — will appear to nearly touch, separated by less than half a degree. This dazzling conjunction will be easily visible to the naked eye in the evening sky, appearing as a single brilliant 'double star' just after sunset.",
            impact = "Venus (love, beauty, abundance) meeting Jupiter (expansion, wisdom, blessings) is one of the most auspicious conjunctions in astrology. This is a 'Great Benefic' alignment — both planets are considered benevolent, and their union amplifies generosity, romantic opportunity, creative inspiration, and financial luck. If you have one night to make a wish on a star this year, this is it.",
        ),

        CelestialEvent(
            id = "total_lunar_eclipse_feb_2027",
            title = "Total Lunar Eclipse",
            subtitle = "Blood Moon — visible across Americas & Europe",
            date = LocalDate.of(2027, 2, 20),
            type = EventType.LUNAR_ECLIPSE,
            description = "The first total lunar eclipse of 2027 will paint the Moon deep red for over an hour. Visible across the Americas, Europe, and Africa, this Blood Moon offers an extraordinary spectacle as the full Moon passes through the darkest part of Earth's shadow.",
            impact = "Lunar eclipses bring closure. What has been building emotionally reaches a crescendo and demands acknowledgement. Occurring in Virgo, this eclipse asks you to examine your daily habits, health routines, and service to others. What no longer works must be lovingly released to make space for what does.",
        ),

        CelestialEvent(
            id = "vernal_equinox_2027",
            title = "Vernal Equinox",
            subtitle = "Astrological New Year begins",
            date = LocalDate.of(2027, 3, 20),
            type = EventType.EQUINOX,
            description = "The Vernal Equinox marks the Sun's crossing of the celestial equator heading north, bringing equal day and night worldwide. This is the astronomical start of spring in the Northern Hemisphere and the moment the Sun enters Aries — the first sign of the zodiac.",
            impact = "This is the true astrological New Year — the moment the entire zodiacal cycle resets. The Sun entering Aries ignites cardinal fire energy: initiative, courage, and the drive to begin. It is the most powerful day of the year for setting long-term intentions, launching new projects, and declaring who you are becoming. Everything planted today has the full momentum of the zodiac behind it.",
        ),

        CelestialEvent(
            id = "lyrid_2027",
            title = "Lyrid Meteor Shower",
            subtitle = "One of the oldest known showers",
            date = LocalDate.of(2027, 4, 22),
            endDate = LocalDate.of(2027, 4, 23),
            type = EventType.METEOR_SHOWER,
            description = "The Lyrids have been observed for 2,700 years — Chinese records from 687 BC describe them — making them one of the oldest known meteor showers. Produced by Comet Thatcher, they produce about 20 bright meteors per hour, sometimes with surprise outbursts of up to 100.",
            impact = "The Lyrids are named for the constellation Lyra, representing Orpheus's lyre — the instrument whose music could move stones and charm the gods. This shower carries the energy of creative expression, music, art, and the power of beauty to transform reality. An ideal window for artistic breakthroughs, performing, and letting your voice be heard.",
        ),

        CelestialEvent(
            id = "total_solar_eclipse_2027",
            title = "Total Solar Eclipse",
            subtitle = "The Great Eclipse — visible across North Africa, Spain & Arabia",
            date = LocalDate.of(2027, 8, 2),
            type = EventType.SOLAR_ECLIPSE,
            description = "The Total Solar Eclipse of August 2, 2027 will be one of the most spectacular solar eclipses of the century. The path of totality sweeps across the Strait of Gibraltar, North Africa, the Arabian Peninsula, and into the Indian Ocean. Totality lasts an extraordinary 6 minutes and 23 seconds at maximum — one of the longest possible — giving observers ample time to witness the Sun's corona blazing around the Moon's silhouette.",
            impact = "Solar eclipses are the most powerful celestial events in astrology. When the Moon covers the Sun, the conscious mind is temporarily eclipsed, allowing the subconscious to surface. In Leo, this eclipse demands authentic self-expression — stepping into your true power without apology. Major life chapters end and begin around solar eclipses. Pay attention to what shifts in the weeks surrounding this date: the universe is rerouting your path toward your highest alignment.",
        ),

        CelestialEvent(
            id = "perseid_2027",
            title = "Perseid Meteor Shower",
            subtitle = "Up to 100 meteors/hour",
            date = LocalDate.of(2027, 8, 12),
            endDate = LocalDate.of(2027, 8, 13),
            type = EventType.METEOR_SHOWER,
            description = "The 2027 Perseids return with their signature bright, fast meteors streaking from the constellation Perseus. Comet Swift-Tuttle's debris trail is dense along this stretch of Earth's orbit, delivering the reliable show that has made the Perseids the most popular meteor shower worldwide.",
            impact = "Perseus is the hero who slayed Medusa — the Perseids carry the energy of overcoming fear, facing what petrifies you, and emerging victorious. Under this shower, courage is amplified. This is a powerful time to confront what you've been avoiding and to take bold, decisive action on goals that have been stalled by uncertainty.",
        ),

        CelestialEvent(
            id = "saturn_opposition_2027",
            title = "Saturn at Opposition",
            subtitle = "Ringed planet at its closest and brightest",
            date = LocalDate.of(2027, 9, 8),
            type = EventType.OPPOSITION,
            description = "Saturn reaches opposition — directly opposite the Sun in Earth's sky — making it the closest, brightest, and most visible it will be all year. The planet rises at sunset and remains visible all night. Through even a small telescope, Saturn's iconic rings are breathtaking at opposition.",
            impact = "Saturn at opposition brings its themes into sharp focus: discipline, responsibility, long-term structures, and the consequences of past choices. Saturn does not punish — it reveals. What is built on solid foundations stands strong under Saturn's gaze; what is built on shortcuts shows its cracks. This is an ideal time for honest self-assessment: are you doing the real work, or performing the appearance of it?",
        ),

        CelestialEvent(
            id = "geminid_2027",
            title = "Geminid Meteor Shower",
            subtitle = "Year's best — up to 150 meteors/hour",
            date = LocalDate.of(2027, 12, 13),
            endDate = LocalDate.of(2027, 12, 14),
            type = EventType.METEOR_SHOWER,
            description = "The 2027 Geminids are expected to be exceptional, with a New Moon on December 12 providing perfectly dark skies. This combination of peak activity and zero moonlight interference makes it one of the best Geminid displays of the decade.",
            impact = "Closing the year under Gemini's messenger energy, the Geminids invite you to distil the year's experiences into wisdom. What did this year teach you? What messages arrived that you haven't yet acted on? Let the falling stars carry away what is finished, and carry forward only the lessons that will light your way.",
        ),
    ).sortedBy { it.date }


    // ── Public API ──

    /** Returns events that are currently active (happening today / this week). */
    fun activeEvents(): List<CelestialEvent> = allEvents.filter { it.isActive }

    /** Returns events in the future, nearest first. */
    fun upcomingEvents(): List<CelestialEvent> = allEvents.filter { it.isUpcoming && !it.isActive }

    /** Returns events that are imminent (within 7 days). */
    fun imminentEvents(): List<CelestialEvent> = allEvents.filter { it.isImminent }

    /**
     * The combined list shown in the UI.
     * Active and imminent events are ALWAYS pinned to the front in chronological order.
     * The remaining upcoming events are deterministically shuffled based on the current day,
     * so the user sees a fresh layout of future events every 24 hours.
     */
    fun displayEvents(limit: Int = 8): List<CelestialEvent> {
        val active = activeEvents()
        val imminent = imminentEvents()
        
        // Combine and distinct the high-priority events
        val priorityEvents = (active + imminent).distinctBy { it.id }.sortedBy { it.date }
        
        // Get the rest of the upcoming events
        val remainingUpcoming = upcomingEvents()
            .filter { event -> priorityEvents.none { it.id == event.id } }
            .toMutableList()
            
        // Deterministic daily shuffle: seed random with today's epoch day
        val todayEpoch = LocalDate.now().toEpochDay()
        val random = java.util.Random(todayEpoch)
        remainingUpcoming.shuffle(random)
        
        // Combine priority + shuffled upcoming, up to the limit
        return (priorityEvents + remainingUpcoming).take(limit)
    }

    /**
     * Whether there are any unread events (active or imminent) that warrant
     * a notification badge.
     */
    fun hasNoteworthyEvents(): Boolean = activeEvents().isNotEmpty() || imminentEvents().isNotEmpty()

    /** Find a specific event by its id. */
    fun findById(id: String): CelestialEvent? = allEvents.find { it.id == id }
}
