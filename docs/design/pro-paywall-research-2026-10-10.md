# Orbitara Pro: subscription design review

Reviewed 10 October 2026. Scope: Pro subscription presentation, not pricing, entitlements, reports, or backend changes.

## Research scope

24 consumer apps reviewed through publicly accessible official subscription, pricing, product and help pages. This is a study of public value presentation and purchasing information, **not** a claim to have purchased subscriptions, inspected every native paywall variant, or measured their conversion rates. Strava and Day One were also inspected visually in the browser. Personalised native offers can differ from these public pages.

| App / source | Observation | Decision for Orbitara |
|---|---|---|
| [Headspace](https://www.headspace.com/subscriptions) | Everyday emotional outcome, followed by content categories | Lead with a human reason to upgrade |
| [Calm](https://support.calm.com/hc/en-us/articles/360008240934-How-to-Check-Calm-Premium-Subscription-Pricing) | Premium library and an explicit trial route | Only show trials supplied by the purchased store option |
| [Balance](https://themindcompany.com/apps/balance) | Explains how personalisation changes the experience | Describe what readers can actually do |
| [Waking Up](https://www.wakingup.com/) | Distinct positioning and clear membership reassurance | Keep the opening focused; do not borrow its guarantee |
| [The Pattern](https://www.thepattern.com/) | Organises value around self, relationships and timing | Use everyday language before technical features |
| [Co–Star](https://www.costarastrology.com/) | Unmistakable editorial voice and product-specific examples | Preserve Orbitara's own type and restrained palette |
| [CHANI](https://www.chani.com/app) | Actual personal-reading content carries the product story | Match the heading to the feature that opened the paywall |
| [Day One](https://dayoneapp.com/plans/) | Clear tier differences; explicitly addresses cancellation/data concerns | Explain included benefits and separately sold reports |
| [Reflectly](https://reflectlyapp.com/) | One understandable reflection use case | Avoid a large catalogue in the first view |
| [stoic.](https://help.getstoic.com/getting-started/nMb4jABmc8oatYuUUyT5Q5/subscription--plans/6f9eBdDY7ngGS3y5u7kPU6) | Separates basic journaling from deeper assistance | Describe the incremental Pro benefit |
| [Strava](https://www.strava.com/subscribe) | Goal-oriented opening; trial timeline; stated annual bill | Keep renewal terms next to the action, with actual total dominant |
| [Fitbod](https://fitbod.me/) | Personalisation explained in practical training terms | Replace vague “private observatory” language |
| [Duolingo](https://blog.duolingo.com/super-duolingo-launch/) | Paid value includes specific reductions in friction | State the real question cap and removal of the cooldown |
| [Todoist](https://www.todoist.com/pricing) | Clear plan boundaries and optional detailed comparison | Three core benefits, then an expandable inclusion list |
| [Notion](https://www.notion.com/pricing) | Explicit billing choice and tier purpose | Use familiar Yearly / Monthly / Weekly labels |
| [Forest](https://www.forestapp.cc/) | Focus value tied to studying, work and real life | Explain benefits through use rather than decoration |
| [Spotify](https://www.spotify.com/us/premium/) | Concrete listening benefits; offer eligibility and renewal amounts | No unconditional “free trial” promise |
| [YNAB](https://www.ynab.com/pricing) | Connects price to a clear outcome and states annual billing | Make value understandable; do not copy unsupported outcome claims |
| [Monarch](https://www.monarch.com/pricing) | Explains why the subscription exists | Make recurring value concrete |
| [Revolut](https://www.revolut.com/our-pricing-plans/) | Benefits and plan boundaries are organised for comparison | Give the plan choice a stable, consistent layout |
| [Bumble](https://bumble.com/en/the-buzz/bumble-premium) | Premium features address specific dating intentions | Relationship entry gets relationship-specific language |
| [Canva](https://www.canva.com/pro/) | Benefits framed around creating and completing tasks | Use verbs and outcomes instead of luxury adjectives |
| [Lightroom](https://www.adobe.com/products/photoshop-lightroom/plans.html) | Defines which products are included and billing commitment | Distinguish in-app chart interpretations from report purchases |
| [Perplexity](https://www.perplexity.ai/help-center/en/articles/10352901-what-is-perplexity-pro) | Premium capabilities are named directly | Name Deep Reading rather than promise a mysterious hidden truth |

## Design rationale

These are design hypotheses, not proven conversion lifts. Reduce reading effort with three benefits; create relevance through the entry context; make choices comparable with stable price rows; reduce purchase uncertainty through visible renewal terms and a real free exit. Avoid urgency, fabricated popularity, streak-loss threats, and guaranteed predictions.

[NN/g's progressive-disclosure guidance](https://www.nngroup.com/articles/progressive-disclosure/) supports putting secondary detail behind a clearly labelled control. Purchase cost, billing frequency and exclusions remain visible rather than hidden in that disclosure.

[Google Play's subscription policy](https://support.google.com/googleplay/android-developer/answer/9900533?hl=en) requires truthful benefits, clear cost/frequency/renewal, clear trial conversion and cancellation information, and a visible path to free use when available. The annual total is prominent; its monthly equivalent is secondary. Annual savings compare with 12 monthly payments and explicitly say so. No price or discount is invented while the store is loading.

## Implementation decisions

- Replace the tall rotating chart and locked-preview stack with editorial typography and three concise benefits.
- Use the existing serif/sans families, theme colours, warm paper/near-black ground and restrained gold selection outlines. No generated artwork, particles, gradients, new identity or continuous animation.
- Keep all three billing intervals visible in one list. Preserve the existing product IDs and purchase API.
- Give plan rows radio-button semantics. Allow wrapping instead of truncating essential prices. Stack prices at larger text sizes.
- Keep a measured purchase footer; in short/landscape layouts and large text, move it into the scroll so it cannot occupy the entire viewport.
- Disable purchase until a product exists and while processing/activation is pending. Show store failures and a price reload action.
- Restore calls the existing billing restore flow and displays its result, including “no purchases found.” Subscribers get a return action rather than another purchase CTA.
- In-app chart interpretations are included by `ChartAccess`; downloadable natal, compatibility and year-ahead reports are separate. No entitlement rules were changed.
- Keep remote headline/subtitle overrides; core benefit statements come from verified local gates rather than arbitrary remote feature promises.

## Manual acceptance checks

Local validation: debug APK assembled successfully; 39 tests passed (5 Pro paywall contract tests, 11 pricing formatter tests, 23 subscription/entitlement tests). Native visual inspection and live store purchase/restore are left for the user's phone, not claimed as tested here.

At the user's request, no further emulator testing is performed. Check on the phone in both themes, at regular and large font sizes: open Pro from Profile, exhausted Ask, Tarot and chart; switch every available plan; check local price and renewal copy; expand details; close via Continue free and Android Back; test unavailable products, cancelled checkout, restore, and pending activation. Confirm a successful store purchase grants the existing backend-verified entitlement. Real purchases were not made during this task.
