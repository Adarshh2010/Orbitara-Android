# Orbitara — Brand, Positioning & Trust Architecture

Status: authored 2026-09-04. This is the positioning bible. Copy, ASO, paywall language,
prompt persona and feature prioritisation all resolve back to this document.

---

## 1. The problem this document fixes

Orbitara's product is strong and its *position* was not. The app was described — in its
own ASO copy — as a super app: astrology plus numerology plus tarot plus palmistry plus
Vastu plus gemstones plus journaling plus streaks. That is a list of what we built, not a
reason for a stranger to switch. Look at the field:

| App | Owns |
|---|---|
| Co-Star | Gen-Z social graph, provocative voice |
| CHANI | Values, inclusion, human-written audio ritual |
| The Pattern | Timing, and relationship "Bonds" |
| Sanctuary | Live human readers, on demand |
| Nebula | The best paid-acquisition funnel in the category |
| AstroSage | The deepest *free* Vedic engine, twenty years of SEO |
| AstroTalk | Astrologer liquidity — 20,000 humans at ₹10–30/min |
| TimePassages | Its own calculation engine, professional credibility |
| **Orbitara (before)** | **breadth** |

Every competitor owns a noun. Breadth is an adjective, and adjectives do not survive an
eight-second glance at a Play listing. Worse, breadth is the one position that *invites*
the reader to assume shallowness: five divination systems reads as "none of them deeply."

## 2. The position

> **Orbitara is the astrology app that shows its work.**

The noun we own is **provenance**. Every reading is traceable to a specific, real,
inspectable astronomical fact — and we show the reader that fact, in the reading, every
time. Not a claim of accuracy. A receipt for it.

Supporting line, for surfaces that need one sentence of explanation:

> Every reading names the exact placement it came from. Nothing is invented, and you can
> check it.

### Why this is the right position

**It attacks the category's actual weakness.** The single most common complaint across
Co-Star, Nebula, The Pattern and the entire ₹/min Indian market is the same one: *it felt
generic*. Cold reading, Barnum statements, text that would apply to anybody. The second
most common is billing deception. Those are the two open wounds in this market, and
"shows its work" is the direct answer to the first while §6 answers the second.

**It is already true, which is the rare part.** We are not inventing a claim to grow into.
The codebase is obsessive about this and always has been:

- Charts are computed from a real ephemeris — sidereal positions on the Lahiri ayanamsa,
  with the calculation source identified. Network and approximate local paths have different
  precision; displayed decimal places are not a claim of arc-second accuracy.
- `AstrologerPersona.kt` bans fabricated credentials outright, and documents *why* with
  reference to the EU AI Act Art. 50, California SB 1001, Play misrepresentation policy
  and India's Consumer Protection Act. The voice is forbidden from claiming to be human
  and equally forbidden from breaking the reading with "as an AI".
- `ReadingTrust.kt` already models `ReadingBasis` / `ReadingEvidence` — a per-reading
  chain of evidence, with an explicit `personalised` flag and an optional `limitation`
  field. The app can already say *"this part I could not personalise."*
- Five fabricated testimonials were deleted from `TestimonialData.kt` rather than shipped.
- The paywall carries a disclosed fair-use ceiling instead of an undisclosed one.

Most brands write a positioning document and then ask engineering to make it true. Here
the engineering is done and the *marketing* never caught up. This document is the catch-up.

**It is structurally hard to copy.** Not because the technique is secret — because our
competitors' business models depend on the opposite behaviour. Nebula's growth engine is
an aggressive trial funnel; transparency is a conversion tax it cannot afford. Co-Star's
entire voice is confident generalisation delivered as a push notification; a receipt under
each one would expose how little is personal. The ₹/min marketplaces bill by the minute, so
a reading that arrives complete and self-evidencing is revenue they lose. A moat made of
someone else's incentives is the most durable kind.

**It serves both target markets with one message.** See §5.

### The proof feature: the Reading Receipt

The position needs one feature that makes it physical. We have it, half-shipped:
`ReadingBasisCard` in `AskScreen.kt`. It renders the placements a reading was derived
from — and it is currently gated to `index % 3 == 0`, so the reader sees our single
strongest differentiator on one message in three. That is the highest-leverage line of
code in the app.

The Reading Receipt should be: present on every substantive reading, quiet by default,
expandable, shareable, and honest about its own limits — when the reading could not be
personalised, the receipt says so. **A receipt that only ever confirms is an advertisement;
a receipt that sometimes says "I could not personalise this" is evidence.** The
`limitation` field already exists for exactly this and is what makes the whole thing
credible rather than decorative.

## 3. The brand story

Used on the Play listing, the onboarding story screen, and the "How your readings are
made" sheet. Written to be read aloud in under forty seconds.

> **Orbitara began with a bad reading.**
>
> Not an unkind one — a *vague* one. The kind that could have been about anyone, produced
> by an app that had never once looked at where the planets actually were on the morning
> its reader was born. It said something true about being at a crossroads. Everyone is at
> a crossroads.
>
> The problem with that reading wasn't mysticism. Astrology has been a rigorous
> observational craft for three thousand years; astronomers computed ephemerides to the
> arc-second by hand for centuries before anyone had a machine to help. The problem was
> that somewhere between that tradition and the app store, the arithmetic got quietly
> dropped, and what was left was atmosphere.
>
> So we built Orbitara backwards from the arithmetic. Your chart is computed from real
> ephemeris data for your exact minute and place of birth — sidereal positions, Lahiri
> ayanamsa, the same numbers an astrologer would calculate by hand and the same ones NASA
> would recognise. Then every reading we write names the placement it came from, so you
> can see the join.
>
> We will tell you when a reading is drawn from your own chart, and we will tell you when
> it isn't. We will never invent a placement to make a sentence land better. We don't
> employ astrologers with fabricated decades of experience, we don't run countdown timers
> that reset, and we have never written ourselves a review.
>
> Astrology asks you to take something on faith. The arithmetic underneath it shouldn't
> have to be.

### Why this story earns trust rather than asserting it

It opens by conceding something — that a reading was bad — which is the move that buys
permission for everything after it. It grounds the mystical claim in a verifiable
historical fact (hand-computed ephemerides genuinely predate computing). It makes
falsifiable promises rather than warm ones: *we will tell you when it isn't personalised*
is a claim you can catch us breaking. And it ends on the actual insight — faith in the
interpretation is the reader's business, but the numbers underneath are ours, and those we
can prove.

## 4. Voice

The voice is already well-defined in `AstrologerPersona.kt` and `EmotionalCopy.kt`. This
is the brand-level summary of it.

**We sound like the most competent person in the room being kind to you.** Precise,
unhurried, warm without being soft. Specific where a competitor would be atmospheric.

- **Name the actual thing.** "Your Moon is in Ashwini, three degrees from the ascendant"
  beats "the cosmos is stirring." Specificity *is* the brand.
- **Never flatter.** The chart is not a horoscope-shaped compliment. If a placement is
  difficult, say so, then say what to do about it.
- **No hedging stacks.** One honest limitation stated once beats a paragraph of
  disclaimers. Confidence and honesty are not in tension; hedging is what makes readers
  stop believing.
- **No mysticism as filler.** "Cosmic energies align" is what we sound like when we have
  nothing to say. If there is nothing to say, say less.
- **Never say "AI." Never say "oracle."** Both are banned outright, in every surface a
  reader can reach: app copy, store listing, screenshot captions, push notifications, and
  the prose the astrologer writes. This is not a euphemism policy — it is a register
  choice. The product speaks *as* an astrologer about a chart. It does not narrate its own
  implementation, and it does not costume itself as a fortune-telling machine.

  "Oracle" went the same way as "AI" for a different reason: it is the category's default
  mystical noun, it appeared in eleven separate labels here, and every one of them was
  vaguer than the feature it named. "Ask the Oracle" tells a reader nothing; "Ask Your
  Astrologer" tells them who is answering. Losing the word forced better labels in all
  eleven places, which is the usual result of banning a word that was doing no work.

  Disclosure is unaffected and non-negotiable — see the paired check described below.

  *Enforced by `scripts/check_user_facing_copy.js` for the app's own strings and
  `scripts/check_aso_limits.js` for the store listing.* Both fail non-zero, so either can
  gate a release. The app-side check strips comments before searching, deliberately: the
  comments explaining *why* this rule exists must survive it, or the rule loses its
  rationale and gets reverted by the next person who assumes it was arbitrary.
- **Never claim to be human.** Equally banned. Both failures cost the reader's belief.

  The two rules above pull in opposite directions, and the resolution is the only
  interesting part of this section. Dropping the word "AI" must not drop the *duty* to
  disclose that no human is on the other side — that duty is owed under EU AI Act Article
  50, California SB 1001, Play's generated-content policy and India's Consumer Protection
  Act 2019, and none of those instruments mandates a particular noun. All four require that
  the person be **informed**. So the disclosure stays, in plainer words:

  > The interpretation is written by software working only from your computed chart. There
  > is no human astrologer on the other side, and Orbitara will never pretend there is.

  This is strictly more informative than the acronym: "AI" is a term a lay reader can hold
  several incompatible beliefs about, while "written by software, not a person" cannot be
  misread. `check_aso_limits.js` asserts the ban and the disclosure **together**, so the
  word cannot be removed while quietly shedding the obligation that justified it.

## 5. Markets: one position, two audiences

Primary is Tier-1 (US, UK, Canada, Australia) at roughly 70–80% of intended revenue, with
India at 20–30%. Android-only until iOS is funded from Android revenue. The position works
for both, for different reasons — which is why we do not need two brands.

**Tier-1** is a saturated, design-literate, skeptical market where the incumbents are
either expensive or distrusted. Educated Western astrology audiences have moved past
sun-sign content and are actively aware of sidereal/Vedic technique. To them "shows its
work" reads as *credibility* — the reason to pick us over a beautiful app that generalises.

**India** is a market where astrology is not a novelty but an inherited, technically
literate practice, and where the incumbent experience is a ₹/min wallet that drains while
an astrologer types. To them "shows its work" reads as *respect for the tradition* — real
nakshatra and dasha calculation, not Western sun signs with Indian branding — and the flat
price reads as relief from the meter. Our Vedic depth is not a bolt-on for this audience;
it is the qualification.

The same sentence lands in both places. In Tier-1 it means "this one is rigorous." In
India it means "this one is properly done, and it won't nickel-and-dime me."

## 6. The trust guarantees

Public, falsifiable commitments. These are load-bearing: they are the commercial half of
the provenance position, and the reason a reader who has been burned by Nebula's billing
gives us a chance. Breaking one costs more than any single quarter of revenue it buys.

1. **No invented placements.** Every astrological claim traces to computed chart data. When
   a reading cannot be personalised, it says so.
2. **No fabricated humans.** No invented practitioners, no fabricated credentials, no
   stock-photo astrologers, no reviews we wrote ourselves.
3. **No fake urgency.** No countdown timers that reset, no invented scarcity, no "was $X"
   price we never charged.
4. **Disclosed limits.** "Unlimited" carries its fair-use ceiling at the point of purchase,
   in the same field of view as the price.
5. **Cancellation is one screen.** We will never make leaving harder than joining.
6. **Your chart is yours.** Account deletion removes it, from one screen, without email.

## 7. Messaging hierarchy

**Six words:** Astrology that shows its work.

**One line:** Real ephemeris charts, and every reading names the placement it came from.

**Short (store short-description territory):** Birth chart readings built on real
astronomical data — with the exact placement behind every insight, so you can check it.

**Paragraph:** Orbitara computes your birth chart from real ephemeris data for your exact
minute and place of birth, then writes readings that name the placements they came from.
Western psychology and Vedic precision in one chart — nakshatra, dasha, transits, and
plain-language guidance. No invented placements, no fabricated astrologers, no countdown
timers. One flat price, and a receipt under every reading.

## 8. What this changes

| Surface | Before | After |
|---|---|---|
| ASO title | Brand-first (`Orbitara: …`) — zero search volume in the highest-weight field | Keyword-first, with the position in the short description |
| ASO body | Emoji-led feature list, "AI COSMIC ORACLE" (violates §4) | Position, proof, then features |
| Reading Receipt | Every third message | Every substantive reading, quiet and expandable |
| Onboarding | Feature tour | Story → chart reveal → first receipt |
| Paywall | Feature checklist vs. competitors | Provenance + trust guarantees + honest savings maths |
| Prompt persona | Strong voice, provenance optional | Provenance mandatory, `limitation` used honestly |
| Share artefact | Pretty card | Pretty card *with the placement on it* — the receipt is the viral unit |

## 9. What we deliberately do not do

- **We do not compete on breadth.** Numerology, tarot, palmistry, Vastu and gemstones stay,
  but they are depth *within* a chart-centred product, never the headline. The headline is
  always the chart and the receipt.
- **We do not sell minutes.** No per-minute meter, ever. It is the incumbent Indian model
  and it is the thing we are relief from.
- **We do not chase Co-Star's voice.** Provocation is taken, it is theirs, and it is
  incompatible with being the trustworthy one.
- **We do not claim human astrologers.** If we ever add them, they are named, real, and
  credentialed — or they do not exist.


## 24 October 2026: launch evidence and source claims

The constellation identity, five main tabs and restrained palette remain the product system.
Long-form reading areas use quiet, opaque canvas; engraving belongs on covers and headers.
Pro in-app access and separately purchased downloadable reports must be distinguished before
checkout. Calling the in-app chart view a full report is ambiguous and should be avoided.

NASA/JPL attribution names a published data source for the calculation path using it. It
does not establish endorsement, universal precision or predictive validity. The app contains
a network ephemeris route and an approximate offline calculation route. Never state that
every route uses Swiss Ephemeris/DE431 or achieves sub-arcsecond precision.

The product has not launched. Reading feedback, completion events, renewals, regional prices
and cohort contribution must be measured with customers before claims about superior
retention, satisfaction, conversion or commercial success.
