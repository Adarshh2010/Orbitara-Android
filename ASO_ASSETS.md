# Orbitara — Store Listing & ASO

Rewritten 2026-09-04. Supersedes the previous version, which was a feature list with
emoji headers, a brand-first title, and the phrase "AI COSMIC ORACLE" in the one place
every prospective user reads before installing.

Everything here resolves back to `BRAND.md`. The position is **provenance** — Orbitara is
the astrology app that shows its work — and the listing's job is to make a stranger
understand that in eight seconds.

**Character limits are enforced by `scripts/check_aso_limits.js`.** Run it before pasting
anything into Play Console. Play silently truncates; it does not warn.

---

## 1. Why the previous listing was losing installs

| Problem | Cost |
|---|---|
| Title `Orbitara: Birth Chart & Tarot` led with the brand | The title is the **highest-weighted** field in Play's index. A new app's brand name has zero search volume, so ~9 of 30 characters were spent ranking for a term nobody types. |
| "AI COSMIC ORACLE" as a feature header | Violates BRAND.md §4 in the highest-visibility surface we own, and positions us inside the commodity "AI astrology" cluster rather than above it. |
| "pinpoint accuracy", "Silicon Valley-tier" | Unfalsifiable puffery. Play's misrepresentation policy treats accuracy claims for divination as a risk area, and "Silicon Valley-tier" means nothing to a reader. |
| Nine emoji section headers | Reads as a template. Every low-quality competitor listing looks exactly like this, which is itself a signal. |
| No position, no proof, no guarantee | Nothing to prefer us *for*. The listing described scope; scope is the one claim that invites the reader to assume shallowness. |
| No Vedic vocabulary in the body | Discards both the India market (20–30% of intended revenue) and the genuinely differentiating half of the engine. |
| No pricing transparency | Play requires subscription terms to be clear, and the trust position demands it anyway. |

## 2. Why the word "AI" appears nowhere — and how the disclosure survives without it

An earlier version of this document permitted the word exactly once, low in the full
description, on the reasoning that "AI astrology" is a high-volume search term and that a
single occurrence captures the keyword while satisfying the duty to disclose.

**That is overruled.** The product is the *Orbitara astrologer*. The word appears in no
surface a user can read — not in the app, not in the listing, not in a screenshot caption.
Neither does "oracle". `scripts/check_aso_limits.js` fails the build on either.

**What this costs, stated plainly:** we forfeit the `ai astrology` and `ai astrologer` queries.
That is real traffic and it is not nothing.

**Why it is still the right call.** Those queries are the most contested in the category and
they are contested by apps with acquisition budgets — a zero-authority listing does not rank
for them in its first year regardless of what its description says. More to the point, an
install that arrives from `ai astrologer` arrives expecting the commodity: a chat window with a
zodiac skin, judged on how mystical it sounds. That is the one axis where Orbitara has no
advantage and does not want one. The keyword would buy us traffic pre-sorted for the wrong
expectation, and a mismatched install churns and leaves a two-star review on the way out.
The traffic worth having searches `birth chart`, `kundali`, `nakshatra` and `vedic astrology` —
all of which we rank for honestly, and none of which any commodity competitor contests
seriously.

**What is NOT dropped: the disclosure itself.** Three separate obligations require that a
reader know they are not talking to a human being — EU AI Act Article 50, California SB 1001,
and Play's own generated-content disclosure rules. India's Consumer Protection Act 2019 makes
the same point from the other direction, and India is 20–30% of intended revenue.

Every one of those obligations is to **inform the person**. None of them mandates a particular
noun. So the disclosure stays, in the full description and in the app, in plainer words:

> The interpretation is written by software working only from your computed chart. There is no
> human astrologer on the other side, and Orbitara will never pretend there is.

This is strictly *more* informative than the acronym. "AI" is a term a lay reader can hold
several incompatible beliefs about; "written by software, not a person" cannot be
misunderstood. Dropping the word made the disclosure better, which is the outcome to expect
whenever a compliance sentence is rewritten to be read rather than to be seen.

Note also what is *not* claimed anywhere: that no human is involved in the product, or that the
astrologer is a person with credentials. `AstrologerPersona.kt` forbids the reading voice from
claiming to be human, and forbids it from breaking a reading to describe its own
implementation. Both rules, one purpose.

## 3. Title — 30 characters max

**Recommended:**

```
Orbitara: Birth Chart, Vedic
```

28 characters. Reasoning: `Birth Chart` is the highest-intent head term we can realistically
rank for, and `Vedic` is the differentiator that no Western competitor contests and that the
India market searches directly. The brand stays first because share cards and word-of-mouth
will drive branded search once the referral loop (§10) is live, and a listing that cannot be
found by name is worse than one that ranks slightly lower on a head term.

**Alternate, keyword-first — use this if paid acquisition stays off and organic search is the
only channel:**

```
Birth Chart Reading: Orbitara
```

29 characters. Moves the head term into the first position, which measurably helps a
zero-authority listing. Costs brand prominence in the search result.

**Do not use:** `Orbitara AI Astrology` (spends the whole field on a commodity term and the
brand), or anything containing "best", "#1", "free" — all are Play policy risks in the title.

## 4. Short description — 80 characters max

This is the second-highest-weighted field and the only prose most people read. It carries
the position, not a feature list.

**Recommended:**

```
Real birth charts. Every reading names the placement it came from.
```

65 characters. It states the mechanism and implies the whole trust argument without making
a single unfalsifiable claim.

**Alternates:**

```
Birth chart readings that show their work — the exact placement, every time.
```

```
Vedic and Western birth charts, with the placement behind every insight.
```

The second alternate trades a little of the position for two more head keywords; it is the
right choice for the India locale (§8).

## 5. Full description — 4000 characters max

Structure is position → proof → features → guarantees → pricing. Features come third
deliberately: a reader who is not yet persuaded does not care what the feature list says.

```
Most astrology apps tell you what to think about your chart. Orbitara shows you where the
reading came from.

Your birth chart is computed from real ephemeris data for the exact minute and place you
were born — sidereal positions on the Lahiri ayanamsa, the same arithmetic an astrologer
would work through by hand. Then every reading names the placement it was drawn from, so
you can check it.

If a reading can't be personalised from your chart, it says so. That is the whole idea.

WHAT YOU GET

Your full natal chart. Ascendant, Moon sign, all twelve houses, planetary aspects, and the
nakshatra your Moon actually occupies — not a sun-sign lookup.

Readings you can trace. Ask about work, love, timing or a decision you are sitting on. Each
answer carries a short receipt: the placements behind it, and its limits.

Daily transits against your own chart. Not your sun sign's horoscope. Today's real planetary
positions, read against your birth positions.

Vedic depth, properly done. Vimshottari dasha periods, nakshatra analysis, kundali, and
Vastu guidance — alongside Western psychological interpretation, in one chart.

Compatibility. Two charts compared for genuine synastry: where you reinforce each other,
where you grind, and why.

Tarot and palmistry. Traditional spreads and a real reading of your hand's lines. Depth
inside a chart-centred app, never a substitute for the chart.

WHAT WE PROMISE

No invented placements. Every astrological claim traces to computed chart data.

No fabricated astrologers. No invented practitioners, no stock-photo experts, no
testimonials we wrote ourselves.

No fake urgency. No countdown timers that reset, no invented scarcity, no crossed-out price
we never charged.

Cancellation is one screen. We will never make leaving harder than joining.

Your chart is yours. Delete your account and it goes, from one screen, without emailing
anyone.

PRICING, PLAINLY

Orbitara is free to use, with a daily allowance of questions. Orbitara Pro unlocks unlimited
readings — with a disclosed fair-use ceiling of 30 questions a day, stated here and at the
point of purchase rather than buried. Weekly, monthly and annual plans; cancel any time in
Google Play. If you would rather not subscribe, question packs are available as one-off
purchases with no recurring charge.

HOW READINGS ARE WRITTEN

Chart calculations are astronomical. The interpretation is written by software working only
from your computed chart — there is no human astrologer on the other side, and Orbitara will
never pretend there is. Astrology is for insight and reflection. It is not a substitute for
medical, legal, psychological or financial advice, and Orbitara will not predict death or
diagnose illness.

Astrology asks you to take something on faith. The arithmetic underneath it shouldn't have
to be.

Questions: support@orbitara.app
```

**Before publishing, confirm:** that `support@orbitara.app` mailbox exists and is monitored
— a dead support address in a listing is a Play policy issue and a trust failure given §6 of
BRAND.md. The previous listing's `@orbitara` Instagram handle has been removed rather than
published unverified; add it back only once the account exists.

## 6. Screenshot captions

Play shows the first two or three screenshots in search results, so captions carry real
ranking and conversion weight. Order matters: the receipt goes second, immediately after the
chart, because it is the differentiator and no competitor screenshot can show one.

1. **Your chart, to the exact minute** — the natal wheel.
2. **Every reading shows its work** — a reading with the receipt expanded. *This is the most
   important screenshot in the set.*
3. **Today, against your chart** — transits, not a sun-sign horoscope.
4. **Nakshatra and dasha, properly calculated** — the Vedic depth screen.
5. **Two charts, honestly compared** — compatibility, including the friction.
6. **One flat price. No meter.** — the paywall, with the fair-use line visible.

Caption rules: sentence case, no emoji, under 40 characters so nothing truncates on a small
phone, and never a claim the screenshot itself does not show.

Caption 1 previously read "Your chart, to the arc-second". It was cut because it is not true:
an arc-second is 1/3600 of a degree, and per `CalculationProvenance.kt` the Sun resolves to
about 0.01° and the Moon to about 1°. Birth *minute* is the real precision claim, it is the one
that actually distinguishes us from a sun-sign app, and it is checkable. A listing whose whole
argument is "we show our work" cannot open on a rounded-up number.

## 7. Feature graphic

1024 × 500, and it must read at thumbnail size. Text: **Astrology that shows its work.**
Nothing else — no screenshots-inside-the-graphic, no feature bullets, no starburst. The three
brand hues on the warm dark ground (see `theme/Color.kt`); the graphic should be recognisably
ours from the search results page before the name is legible.

## 8. India locale (`en-IN`)

Same position, different emphasis — see BRAND.md §5. Do not translate the Tier-1 copy; the
argument changes.

**Short description:**

```
Kundali, nakshatra and dasha — properly calculated, at one flat price.
```

**Lead paragraph replacement:**

```
Kundali that is actually calculated — nakshatra, Vimshottari dasha, and the exact planetary
degrees for your birth minute, on the Lahiri ayanamsa. Every reading names the placement it
came from. One flat price, no per-minute meter, and no waiting for someone to type.
```

The competitive frame in India is the ₹/min consultation wallet, so "no meter" is the
strongest single line available to us. Keep `kundali`, `nakshatra`, `dasha` and `Lahiri` in
the body — they are high-intent terms with almost no competition from Western apps.

## 9. Keyword coverage checklist

Play indexes the title, short description and full description. Confirm each of these
appears at least once across the three, and none appears more than three times:

`birth chart` · `natal chart` · `horoscope` · `astrology` · `transits` · `compatibility` ·
`synastry` · `tarot` · `palmistry` · `vedic` · `kundali` · `nakshatra` · `dasha` ·
`ascendant` · `moon sign` · `vastu` · `ayanamsa`

Deliberately absent: `free` (policy risk in title/short description, and misleading for a
subscription app), `best`/`#1`/`top` (unsubstantiated superlatives), `accurate`/`pinpoint`
(unfalsifiable accuracy claims about divination), `psychic`/`fortune teller` (wrong category
and a different, stricter policy surface).

## 10. What the listing cannot fix

Distribution is the app's weakest dimension, and copy is only the first third of it. The
listing makes an arriving visitor convert; it does not create arrivals. The two mechanisms
that create arrivals both need product work, not ASO work:

1. **The share artefact is the viral unit, and it must carry the receipt.** A shared reading
   that shows the placement behind it is an advertisement for the position — it is the only
   share in this category that a skeptical friend can verify. A pretty card with a quote on
   it is indistinguishable from every other astrology share and converts accordingly.
2. **Referral needs an install-attributable reward.** Without a web presence there are no
   App Links and no shareable chart URLs, so the loop has to run entirely through Play —
   Play Install Referrer plus a credit grant on both sides.

Both are tracked as product work. Until at least the first exists, organic growth is capped
by search volume for `birth chart`, and this document is optimising the conversion rate on a
fixed, small number of impressions.
