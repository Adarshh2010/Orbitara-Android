# Orbitara — Store Listing (English, US/UK first)

Rewritten 2026-11-11 for launch in English-speaking markets (US, UK, Canada, Australia).
India is no longer the lead market, so Kundali, Vastu and Lahiri vocabulary moved out of the
indexed fields; Vedic stays in the body as depth.

One description serves both stores. Every claim below matches the app as built:
prices and limits come from `backend/functions/src/pricing.js`, the Pro list from
`ui/premium/ProPaywallContent.kt`, privacy lines from `PRIVACY_POLICY.md`.

**Limits and word rules are checked by `scripts/check_aso_limits.js`.** Run it after any edit.
Both stores truncate silently.

---

## 1. Positioning in one line

Most astrology apps give you your Sun sign's paragraph. Orbitara reads your whole chart and
answers your own questions about it. The listing sells three things, in this order: ask
anything (with the first 5 questions free), love and compatibility, and Your 2027.

Timing matters: searches for "2027 horoscope" peak from December to January. Launching
before mid-December puts Your 2027 in front of the biggest wave of the year.

## 2. Words we never use

No "AI" or "oracle" anywhere a reader can see, and none of the brand-banned words (the
checker holds the list). The legal duty to say a reading is not written by a person stays, in
plain words, at the end of the description. No emoji, no arrows, no "best" or "#1", no
accuracy claims.

## 3. Title

Google Play, 30 characters max.

```
Orbitara: Astrology That Works
```

The owner's name for the app on both stores (live on Play; set in App Store Connect 18 Nov).
Earlier draft: "Orbitara: Birth Chart Reading", where "birth chart reading" is a high-intent phrase that the big apps do not own in their titles.
"Horoscope" alone is too contested for a new listing.

## 4. Short description

Google Play, 80 characters max. The only prose most people read.

```
Ask your birth chart about love, work and timing. Read for you, not your sign.
```

**Alternate, for the December 2027 push:**

```
Your birth chart, read for you: love, compatibility and your 2027 forecast.
```

## 5. Full description

Both stores, 4000 characters max.

```
Your Sun sign is one line of a much longer story. Orbitara reads the whole thing.

Enter the day, time and place you were born. Orbitara works out where every planet stood at that minute, then reads your chart the way a good astrologer would: plainly, personally, and with the placement behind every line, so you can see where it came from.

ASK ANYTHING
Will this relationship last? Is this the year to move? Why do I keep choosing the same kind of person? Ask in your own words and get an answer written from your chart and today's sky, not a paragraph meant for one twelfth of the planet. Your first 5 questions are free.

TODAY, FOR YOU
A daily reading built from today's transits against your own chart: your Moon, your rising sign, your houses.

YOUR NATAL CHART
Sun, Moon and rising, all twelve houses and every aspect, drawn as a real chart wheel. Tap any planet to read what it means for you.

LOVE AND COMPATIBILITY
Add a partner, a crush or an ex and compare your charts with real synastry: where you pull together, where you clash, and what each of you needs. The full compatibility report goes deeper, chapter by chapter.

YOUR 2027
Your year ahead, month by month, mapped from your chart and the real 2027 planet positions. Every retrograde and eclipse, and the dates that matter for you.

MORE TO EXPLORE
Three-card tarot. Palm reading from a photo of your hand. Numerology. Vedic astrology with your nakshatra and dasha periods. A private journal and mood log. Streak rewards for coming back.

BUILT ON REAL ASTRONOMY
Planet positions are calculated from NASA JPL orbital data for your exact birth minute and place.

ORBITARA PRO
Up to 10 questions every day, Deep Readings, today's full reading, your full birth chart, three-card tarot, full palm reading and numerology. Weekly, monthly or yearly plans. Cancel any time from your phone's subscription settings. The compatibility report and Your 2027 are one-time purchases.

YOUR DATA
No ads, ever. Orbitara does not sell personal information. Delete your account and your data from one screen.

HOW READINGS ARE WRITTEN
The chart is astronomy. The readings are written by software from your chart, so there is no human astrologer on the other side, and Orbitara never pretends there is.

Questions: support@myorbitara.app
```

## 6. Screenshot captions

Sentence case, under 40 characters, and never a claim the screen does not show. Order
follows the hooks: brand page, free questions, real data, love, the chart, the paid reports.

1. **Your astrology super app**
2. **Ask anything. First 5 questions free**
3. **Built on NASA JPL planet data**
4. **Ask about love, your ex, your timing**
5. **Your birth chart, every planet read**
6. **Two charts, honestly compared**
7. **Your 2027, month by month**

## 7. App Store name

30 characters max. Same as the Play title, so search and word of mouth find one name.

```
Orbitara: Astrology That Works
```

## 8. App Store subtitle

30 characters max. Apple indexes it with the name and the keyword field, so no word repeats.
The tagline now lives in the name, so the subtitle carries search words (set 18 Nov).

```
Horoscope & Love Compatibility
```

## 9. App Store keywords

100 characters max, commas with no spaces, no word already in the name or subtitle, no
competitor names (Apple rejects them).

```
zodiac,natal,birth,chart,reading,tarot,synastry,rising,sign,moon,palm,numerology,vedic,2027,transit
```

Name and subtitle already hold astrology, horoscope, love and compatibility, so the
keywords add birth chart reading and the chart words.

## 10. App Store promotional text

170 characters max. It changes without a new build, so it carries the season.

```
Your 2027 is here: twelve months mapped from your own birth chart, with every retrograde and eclipse and the dates that matter for you.
```

## 11. Before you publish

- Confirm `support@myorbitara.app` receives mail. A dead support address is a policy problem.
- Apple's guideline 4.3(b) names astrology and fortune telling as saturated categories and
  rejects apps that look like the rest. The review notes should point at what is different:
  questions answered from the reader's own chart, the real chart wheel, Your 2027, and the
  Apple features the app ships (Sign in with Apple, widgets).
- NASA's name may describe where the data comes from but must never suggest NASA endorses
  the app. Keep it to the description and one screenshot, never the title or icon.
- Prices never go in the listing: each store shows the local price.

## 12. App Review notes (App Store Connect, version page)

Saved here because Apple stores them only together with the reviewer contact details.

```
Orbitara is built on its own chart engine (planet positions from NASA JPL orbital elements), not a template. To review: the Ask tab answers the reader's own questions from their birth chart; the Chart page draws a real natal chart wheel; Compatibility compares two charts; Your 2027 is a month-by-month forecast mapped from the reader's chart. iOS features: Sign in with Apple and home screen widgets. Subscriptions: Orbitara Pro weekly, monthly and yearly (the yearly plan has a 3-day free trial). One-time purchases: question packs and reports. Readings are written by software from the computed chart; the app says so and never presents a human astrologer. Account deletion is in Profile.
```
