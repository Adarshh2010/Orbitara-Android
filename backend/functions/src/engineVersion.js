/**
 * The astrology calculation conventions this product actually uses, in one place, so the
 * Control Center (GET /admin/engine) and report jobs (`engineVersion`) describe the same thing.
 *
 * Every line below was checked against the code, not written from intent:
 *  - Android app: data/CalculationProvenance.kt, LocalNatalChart.kt, PlanetaryTransitEngine.kt,
 *    AstrologyApiClient.kt, KundliData.kt, GeoLocationProvider.kt.
 *  - Backend: services/astrologyService.js supplies ayanamsa=1 (Lahiri) when an older app
 *    omits it and maps compatibility field names into Prokerala's documented query schema.
 *
 * Bump CALCULATION_VERSION whenever any convention or formula below changes, so a chart or a
 * report can be traced to the method that produced it.
 */

const CALCULATION_VERSION = '2026.10-lahiri-wholesign-1';

const ENGINE = Object.freeze({
  zodiac: 'sidereal',
  ayanamsa: 'Lahiri (Chitrapaksha)',
  // Prokerala ayanamsa id used by the app on every planet-position call.
  providerAyanamsaId: 1,
  // PlanetaryTransitEngine.ayanamsaDeg: 23.85306° at J2000 + 0.0139552°/year (≈50.24"/yr).
  ayanamsaFormula: { j2000Deg: 23.85306, degPerYear: 0.0139552 },
  houseSystem: 'whole_sign',
  ephemeris: 'Prokerala planet-position API (primary); on-device fallback solves Keplerian elements '
    + 'from JPL "Approximate Positions of the Planets" (valid 1800-2050), Meeus for Sun and Moon',
  nodes: 'mean lunar node (Meeus 47.7), Ketu = Rahu + 180°',
  timezoneDb: 'On device: offline city table, then Google geocoding (UTC offset approximated from '
    + 'longitude), then Geoapify timezone name resolved with java.time (device IANA tzdb). '
    + 'The backend receives an explicit offset with each datetime and does no zone lookup.',
  provider: 'Prokerala (api.prokerala.com/v2/astrology, proxied via /astrology/*)',
  westernReports: 'Paid Western reports (2027 forecast, compatibility) use the tropical longitudes '
    + 'from the same series, before the ayanamsa shift.',
  independentCheck: 'Control Center test charts are recomputed with astronomy-engine (MIT, VSOP87/'
    + 'ELP-based, arcminute accuracy) and compared with expected values and the provider at 1° tolerance.',
});

module.exports = { CALCULATION_VERSION, ENGINE };
