package com.orbitara.astrology.data

/**
 * The current sky, or an honest admission that it could not be computed.
 *
 * ## The bug this type exists to make unrepresentable
 *
 * Home and Explore used to hold `var livePlanets: List<PlanetPosition>` seeded with
 * `PreGeneratedContent.weatherPlanets(userProfile)`, which returned five bodies — Sun, Moon,
 * Mars, Mercury, Venus — every one of them stamped with **the user's own sun sign** and a
 * longitude of `0.0`. A Pisces user with no network read:
 *
 * ```
 *   Sun     in Pisces
 *   Moon    in Pisces
 *   Mars    in Pisces
 *   Mercury in Pisces
 *   Venus   in Pisces
 * ```
 *
 * under a heading that said COSMIC WEATHER, in a card identical to the one that shows real
 * positions. Five bodies in one sign is not a rare configuration, it is an impossible one —
 * Mercury and Venus cannot be more than 28° and 47° from the Sun respectively, and Mars
 * shares a sign with the Sun for a few weeks every couple of years, so the combination
 * advertises itself as fabricated to anybody who knows the sky, and is completely invisible
 * to everybody else. The second group is the one that pays.
 *
 * It also made [CalculationProvenance.LIMITS] false. That list promises, in the app's own
 * trust page: *"If the ephemeris cannot be reached, the app says so. It will not fill the gap
 * with a chart derived from your sun sign, which is the one failure that would be invisible to
 * you."* The app did exactly that, on its landing screen, by default — `weatherPlanets` was
 * the *initial* value of the state, so it rendered before any fetch was attempted and again
 * every time one failed.
 *
 * A nullable list would not have fixed it, because the call sites would have written
 * `?: weatherPlanets(profile)` again. The states are therefore enumerated: there is no way to
 * render this type without deciding what to do about [Unavailable], and no member that can
 * carry a fabricated position.
 *
 * ## Why the fix made the feature better rather than smaller
 *
 * The fabrication was never necessary. [PlanetaryTransitEngine.currentPositions] solves
 * Kepler's equation from the JPL orbital elements on the device, with no network call, for
 * every body this module shows. It was already in the app, already used for transit alerts,
 * and already correct. The placeholder was standing in for a computation that takes under a
 * millisecond and cannot fail offline.
 *
 * So [Live] is now the overwhelmingly common case — including on a plane — and [Unavailable]
 * is reserved for the genuine impossibility of not knowing where or when the observer is.
 */
sealed interface LiveSkyState {

    /** Nothing computed yet. Render a skeleton, never a placeholder position. */
    data object Loading : LiveSkyState

    /**
     * Real positions for a real instant.
     *
     * @param planets sidereal positions, Lahiri ayanamsa, in the order they should be shown.
     * @param source which computation produced them, for the provenance line under the module.
     * @param computedAtMs when, so a stale panel can say so rather than imply it is current.
     */
    data class Live(
        val planets: List<PlanetPosition>,
        val source: Source,
        val computedAtMs: Long,
    ) : LiveSkyState

    /**
     * The sky is not known. Callers show a retry affordance or hide the module — never
     * general content dressed as a position.
     *
     * @param reason shown to the user verbatim, so it has to be written for them.
     */
    data class Unavailable(val reason: String) : LiveSkyState

    /** Where a set of positions came from. Both options are real astronomy. */
    enum class Source {
        /**
         * Computed from JPL Keplerian elements and approximate solar/lunar formulae.
         * Works offline; this is not the service ephemeris and does not supply nakshatras.
         */
        ON_DEVICE,

        /**
         * Returned by the Prokerala ephemeris. Carries nakshatra and house data the on-device
         * solver does not produce. Available as a fallback source.
         */
        EPHEMERIS_SERVICE,
    }

    /** The positions if there are any, else empty. Never a placeholder. */
    val planetsOrEmpty: List<PlanetPosition>
        get() = (this as? Live)?.planets.orEmpty()

    /** True when there is something real to draw. */
    val hasLiveData: Boolean get() = this is Live
}

/** Current positions resolve locally first; the ephemeris is a fallback if calculation fails. */
object LiveSkyRepository {

    /** Bodies shown in the live sky modules, in the order a reader expects them. */
    private val DISPLAY_ORDER = listOf(
        "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn"
    )

    /**
     * Compute the sky as seen from the observer's *current* location and the current instant.
     *
     * Deliberately the current location, not the birth place. The previous implementation
     * passed `userProfile.birthPlace` to the ephemeris and, when geocoding returned nothing,
     * substituted the literal coordinates of New Delhi — `lat = geo?.latitude ?: 28.6139` — so
     * a user in São Paulo with an unrecognised birth place was shown a sky computed for India
     * and told it was theirs. "Current sky" means where the observer is now; the birth place is
     * an input to the natal chart and to nothing else.
     *
     * Planetary longitudes barely move with the observer, so this mostly matters for the
     * timezone the instant is expressed in and for anything horizon-dependent. It matters
     * enough to get right, and the honest version costs nothing.
     */
    private var cachedSkyState: LiveSkyState? = null
    private var cachedSkyTimeMs: Long = 0
    private const val CACHE_DURATION_MS = 60 * 1000L // current sky, not a six-hour snapshot

    fun getCachedSkyState(): LiveSkyState? = cachedSkyState
    fun invalidateCache() {
        cachedSkyState = null
        cachedSkyTimeMs = 0
    }

    suspend fun currentSky(userProfile: UserProfile?): LiveSkyState {
        val now = System.currentTimeMillis()
        val cached = cachedSkyState
        if (cached != null && (now - cachedSkyTimeMs) < CACHE_DURATION_MS) {
            return cached
        }

        // Longitude does not require a location or a network. Resolve it first so a slow
        // ephemeris or geocoder cannot hold the real-time sky behind a loading skeleton.
        val localPlanets = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { PlanetaryTransitEngine.currentPositions() }.getOrNull()
                ?.filter { it.rashiName.isNotBlank() }?.map(::toPlanetPosition)
                ?.sortedBy { displayRank(it.name) }.orEmpty()
        }
        if (localPlanets.isNotEmpty()) {
            val state = LiveSkyState.Live(localPlanets, LiveSkyState.Source.ON_DEVICE, System.currentTimeMillis())
            cachedSkyState = state
            cachedSkyTimeMs = state.computedAtMs
            return state
        }
        val coordinates = runCatching {
            ObserverLocation.current(fallbackPlace = userProfile?.birthPlace.orEmpty())
        }.getOrNull()

        // The service path first, for nakshatra and house data.
        if (coordinates != null) {
            val fromService = runCatching {
                AstrologyApiClient.getPlanetPositions(
                    AstrologyApiClient.nowForEphemeris(),
                    coordinates.timezoneOffset,
                    coordinates.latitude,
                    coordinates.longitude,
                )
            }.getOrNull()

            val planets = fromService?.planets.orEmpty().filter { it.rasiName.isNotBlank() }
            if (planets.isNotEmpty()) {
                val state = LiveSkyState.Live(
                    planets = planets.sortedBy { displayRank(it.name) },
                    source = LiveSkyState.Source.EPHEMERIS_SERVICE,
                    computedAtMs = System.currentTimeMillis(),
                )
                cachedSkyState = state
                cachedSkyTimeMs = System.currentTimeMillis()
                return state
            }
        }

        // The on-device solver. No network, no coordinates required for longitudes.
        val onDevice = runCatching { PlanetaryTransitEngine.currentPositions() }.getOrNull()
        val mapped = onDevice
            ?.filter { it.rashiName.isNotBlank() }
            ?.map(::toPlanetPosition)
            ?.sortedBy { displayRank(it.name) }
            .orEmpty()

        if (mapped.isNotEmpty()) {
            val state = LiveSkyState.Live(
                planets = mapped,
                source = LiveSkyState.Source.ON_DEVICE,
                computedAtMs = System.currentTimeMillis(),
            )
            cachedSkyState = state
            cachedSkyTimeMs = System.currentTimeMillis()
            return state
        }

        return LiveSkyState.Unavailable(
            "Live sky data unavailable. Orbitara will not show placeholder positions."
        )
    }

    /**
     * Adapt an engine result into the shape the UI already renders.
     *
     * Every field is either a real computed value or left empty. In particular `nakshatraName`,
     * `nakshatraLord` and `house` are **blank/zero rather than guessed**, because the on-device
     * solver does not compute them — a caller that needs them must check. `degree` carries the
     * ephemeris notation via [withinSignDegreeLabel], which returns null for a zero longitude
     * and so cannot print "0° 00'" for a body whose position is unknown.
     *
     * `id` is the engine's display rank rather than a negative sentinel. The old placeholder
     * used `id < 0` as an in-band signal for "this is not real", which several call sites
     * checked and several others did not; provenance now lives in [LiveSkyState.Source] where
     * it cannot be dropped by a caller that forgot.
     */
    private fun toPlanetPosition(planet: PlanetaryTransitEngine.LivePlanet): PlanetPosition {
        val position = PlanetPosition(
            id = displayRank(planet.name) + 1,
            name = planet.name,
            longitude = planet.longitude,
            isRetrograde = planet.isRetrograde,
            rasiName = planet.rashiName,
        )
        position.degree = position.withinSignDegreeLabel.orEmpty()
        return position
    }

    private fun displayRank(name: String): Int =
        DISPLAY_ORDER.indexOfFirst { it.equals(name, ignoreCase = true) }
            .let { if (it < 0) DISPLAY_ORDER.size else it }
}
