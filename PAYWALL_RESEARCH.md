# Orbitara Pro paywall research

Research date: 2026-09-01

## Sources and method

- RevenueCat's current [Paywalls library](https://www.paywalls.com/) was reviewed again on
  September 1, 2026 in its trending view. The sample below covers 55 distinct apps visible in that ranking,
  across nine categories. Detail pages were spot-checked for capture date, version history,
  category rank, and estimated revenue context.
- RevenueCat's [Essential guide to mobile paywalls](https://www.revenuecat.com/blog/growth/guide-to-mobile-paywalls-subscription-apps)
  supplied the experimentation and disclosure principles. Its strongest applicable findings:
  onboarding is often the highest-intent placement; plan/price presentation tends to move
  conversion more than decorative layout; annual emphasis, labels, and decoy durations must
  be tested; every change needs a measured experiment; renewal terms must be explicit.
- Google Play remains the checkout authority. Prices shown by Orbitara are therefore read from
  RevenueCat's live Google Play packages, never copied from competitor screenshots or hard-coded.

## 55-paywall sample

The library's dominant tag was **Highlighted Pricing**. That is more meaningful than any one
visual style: top apps make the commercial choice easy to scan instead of giving every plan
equal visual weight. Free-trial messaging appeared selectively, not as a universal tactic.

| # | App | Category | Primary observed pattern |
|---:|---|---|---|
| 1 | Google Gemini | Productivity | Highlighted pricing |
| 2 | ChatGPT | Productivity | Highlighted pricing |
| 3 | CapCut | Photo & Video | Highlighted pricing |
| 4 | Telegram | Lifestyle | Highlighted pricing |
| 5 | Roblox | Games | Highlighted pricing |
| 6 | YouTube | Photo & Video | Highlighted pricing |
| 7 | Zoom Workplace | Utilities | Highlighted pricing |
| 8 | Google Drive | Productivity | Highlighted pricing |
| 9 | X | News | Highlighted pricing |
| 10 | Duolingo | Education | Free-trial messaging |
| 11 | Meitu | Photo & Video | Highlighted pricing |
| 12 | Snapchat | Photo & Video | Highlighted pricing |
| 13 | Microsoft Word | Productivity | Highlighted pricing |
| 14 | DramaBox | Entertainment | Highlighted pricing |
| 15 | Remini | Photo & Video | Highlighted pricing |
| 16 | Grok | Productivity | Highlighted pricing |
| 17 | Google Photos | Photo & Video | Highlighted pricing |
| 18 | ReelShort | Entertainment | Feature list |
| 19 | LinkedIn | Utilities | Highlighted pricing |
| 20 | CamScanner | Productivity | Highlighted pricing |
| 21 | Perplexity | Productivity | Highlighted pricing |
| 22 | Microsoft Excel | Productivity | Highlighted pricing |
| 23 | Disney+ | Entertainment | Highlighted pricing |
| 24 | Life360 | Lifestyle | Highlighted pricing |
| 25 | VPN Super Unlimited Proxy | Utilities | Highlighted pricing |
| 26 | Dazz Cam | Photo & Video | Highlighted pricing |
| 27 | Strava | Health & Fitness | Highlighted pricing |
| 28 | YouTube Music | Music | Highlighted pricing |
| 29 | Picsart | Photo & Video | Highlighted pricing |
| 30 | HBO Max | Entertainment | Highlighted pricing |
| 31 | Cleanup | Utilities | Highlighted pricing |
| 32 | NetShort | Entertainment | Highlighted pricing |
| 33 | OmeTV | Lifestyle | Highlighted pricing |
| 34 | Adobe Acrobat Reader | Productivity | Highlighted pricing |
| 35 | Wink | Photo & Video | Highlighted pricing |
| 36 | SCRL | Photo & Video | Highlighted pricing |
| 37 | Flo | Health & Fitness | Highlighted pricing |
| 38 | GoodShort | Entertainment | Highlighted pricing |
| 39 | InShot | Photo & Video | Highlighted pricing |
| 40 | BeautyCam | Photo & Video | Highlighted pricing |
| 41 | VPN Lumos | Utilities | Highlighted pricing |
| 42 | FlareFlow | Entertainment | Discount badge |
| 43 | Microsoft PowerPoint | Productivity | Highlighted pricing |
| 44 | Lightroom | Photo & Video | Highlighted pricing |
| 45 | ChatOn AI | Productivity | Highlighted pricing |
| 46 | Getcontact | Utilities | Highlighted pricing |
| 47 | DramaWave | Entertainment | Discount badge |
| 48 | Truecaller | Utilities | Highlighted pricing |
| 49 | Gauth | Education | Highlighted pricing |
| 50 | Chess.com | Games | Highlighted pricing |
| 51 | Microsoft OneDrive | Productivity | Highlighted pricing |
| 52 | Amazon Music | Music | Highlighted pricing |
| 53 | Photoroom | Photo & Video | Highlighted pricing |
| 54 | NordVPN | Utilities | Highlighted pricing |
| 55 | Bible Chat | Lifestyle | Benefit-led subscription framing |

## Revalidation applied to the replacement screen

- The updated RevenueCat guide reports that plan and price presentation generally has more
  impact than decorative value framing. Orbitara therefore keeps all three requested periods
  visible, selects yearly by default, and derives its saving only from the live yearly and
  monthly packages.
- Contextual paywalls work best when they preserve the action that brought the person there.
  Orbitara keeps a short context headline for Ask, relationships, tarot, streak and feature
  gates, while the product and entitlement remain identical.
- Native paywalls load and behave more consistently than web overlays. The replacement remains
  Compose-native and uses RevenueCat only as the store/entitlement authority.
- Official Android subscription guidance requires clear current-plan choices and a path to
  restore/manage purchases. Restore remains visible in the header; localized price, renewal
  cadence, automatic renewal and Google Play cancellation are stated beside the CTA.
- The high-performing sample strongly favors one visually dominant price choice. Orbitara gives
  yearly the only recommendation/saving treatment; monthly and weekly stay honest, selectable
  alternatives rather than being hidden.
- A 30–35% paid conversion cannot be promised from a visual redesign. The implementation keeps
  the existing impression, trigger, plan-selection, checkout, dismissal and entitlement events
  so conversion can be measured by placement, country and plan.

## Visual benchmark pass

The latest captured paywalls for ChatGPT, Duolingo and Picsart were reviewed at full-device
resolution. Claude's restrained product presentation was also used as an editorial reference;
no competitor artwork, copy or branding was copied into Orbitara.

- **ChatGPT:** extremely low visual noise, one short promise, a direct free-versus-paid comparison,
  and a single high-contrast purchase action.
- **Duolingo:** one memorable hero, a clear before-and-after benefit comparison, and an action that
  remains visually dominant even on a dense screen.
- **Picsart:** visual proof of the paid outcome appears before the plan decision; pricing remains
  immediately scannable instead of being hidden behind decorative content.
- **Claude:** calm typography, generous spacing and restrained motion make the product feel more
  credible than urgency devices or exaggerated social proof.

Orbitara's synthesis is deliberately product-specific: one authentic James Webb telescope image,
a short chart-led value hierarchy, a yearly recommendation with honest alternatives, and a fixed
Google Play purchase area. The image is bundled locally so the paywall never waits for an image
request. Its source and full credit are recorded in `THIRD_PARTY_NOTICES.md`.

## Synthesis applied to Orbitara

1. **One obvious recommendation.** Annual is selected first and receives the only “save”
   badge, calculated against twelve live monthly charges. Monthly and weekly remain fully
   visible as honest alternatives.
2. **Value before inventory.** The headline reflects the action that opened the paywall—an
   interrupted question, relationship insight, tarot spread, streak, or feature—rather than
   saying “buy premium.” This preserves the user's intent at the moment of highest motivation.
3. **A product preview, not decoration.** The hero uses the user's cached natal chart when one
   exists, with a truthful empty celestial system when it does not. No network call or invented
   chart is triggered by viewing a sales screen.
4. **Decision controls stay reachable.** The three plan rows, CTA, renewal disclosure, and
   legal access live in a fixed lower decision area. Product detail scrolls independently on
   short screens.
5. **Native restraint.** Dark iOS-style grouped surfaces, hairline borders, a single gold
   accent, 44dp+ controls, radio semantics, haptics, and a restrained entrance/ambient orbit.
   Motion respects reduced-motion and low-power settings.
6. **Transparent recurring terms.** The exact localized price and period appear in the plan,
   CTA, and renewal sentence. No fabricated crossed-out price, unsupported trial, countdown,
   testimonial, rating, user count, or false scarcity is used.
7. **Recovery paths are first-class.** Restore purchases is visible; missing offerings show a
   retryable error; unavailable tiers cannot accidentally fall back to buying a different plan.
8. **Measure instead of promising.** The implementation records impression, trigger, plan
   selection, CTA tap, package availability, dismissal, store outcome, and entitlement-confirmed
   unlock. A 30–35% purchase rate cannot be guaranteed by a design; it must be established with
   statistically valid experiments by trigger, country, and plan.

## Recommended experiment sequence

1. Baseline this paywall by trigger and country for at least one full subscription cycle.
2. Test annual-first against monthly-first; judge both conversion and projected 13-month value.
3. Test the context headline while keeping price and layout fixed.
4. Test the weekly plan's visibility; it may work as a lower-commitment entry or as an expensive
   decoy, and only observed retention/LTV can distinguish those outcomes.
5. Test an actual store-configured trial only after the non-trial baseline is stable. Never show
   trial copy unless the selected package is demonstrably trial-eligible.
