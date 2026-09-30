# Orbitara: psychological design brief

What the research says, what changed in the app because of it, and what is left.
Written 30 September 2026.

## 1. Paywalls

**Finding.** Paywall conversion depends on structure (when it appears, what it offers, how
many choices) more than on decoration. Short, benefit-led paywalls with one clear default
plan beat long feature lists. Two or three plans with an anchored default work better than
many. A trial toggle or a clear "cancel anytime" lowers perceived risk.

Sources: [Airbridge, structural decisions](https://www.airbridge.io/en/blog/paywall-conversion-structural-decisions),
[Airbridge, simple paywall flow](https://www.airbridge.io/en/blog/set-up-a-simple-paywall-flow),
[RevenueCat, paywall redesign case studies](https://www.revenuecat.com/blog/growth/paywall-redesigns-case-studies),
[RevenueCat, guide to mobile paywalls](https://www.revenuecat.com/blog/growth/guide-to-mobile-paywalls-subscription-apps),
[Superwall, paywall patterns of million-dollar apps](https://superwall.com/blog/5-paywall-patterns-used-by-million-dollar-apps),
[Eleken, paywall examples](https://www.eleken.co/blog-posts/paywall-examples),
[Mather Economics, offer strategies](https://www.mathereconomics.com/newsroom/paywall-offer-strategies/),
[RevenueCat, State of Subscription Apps 2025](https://www.revenuecat.com/state-of-subscription-apps-2025).

**Done.**
- Restore link removed from every paywall. It now lives once, in Profile → Settings, which
  still satisfies Google Play's expectation that restore exists somewhere in the app
  ([Play Console help](https://support.google.com/googleplay/android-developer/answer/15582165?hl=en)).
- Fake "4.9 / 5" rating strip removed from the Pro paywall. Replaced by a 2×2 grid of the
  four things Pro actually gives you (unlimited questions, deep readings, all 12 houses,
  palm/tarot/numbers).
- Weekly plan shows its monthly equivalent so the price comparison is honest and easy.
- Natal chart unlock shows the real reading, page by page, with three pages free. This is
  the "try before you buy" effect with real content, not a mock-up.

## 2. Honesty and trust (why we removed things, not just added)

**Finding.** Regulators treat invented urgency, fake social proof and hard-to-cancel flows as
dark patterns. Users notice them and churn.

Sources: [FTC guidance via Fenwick](https://www.fenwick.com/insights/publications/ftc-warns-companies-offering-subscription-services-to-avoid-using-dark-patterns),
[Coulson PC, click-to-cancel](https://www.coulsonpc.com/coulson-pc-blog/dark-patterns-ftc-click-to-cancel-rule),
[Funnelfox, subscription compliance 2026](https://blog.funnelfox.com/subscription-app-compliance-2026/),
[Stack Junkie, apps that punish you](https://www.stack-junkie.com/blog/apps-that-punish-you-monetization-dark-patterns).

**Done.** No invented ratings, no hardcoded locations, genders, years or names anywhere a
real user would see them. When data is missing the app says so or uses the Sun sign.

## 3. Habit and streaks

**Finding.** Streaks work through loss aversion and visible progress. The reward must be
reachable and clear; a locked box nobody can open reads as a trick.

Sources: [Product Growth, how Duolingo hooks users](https://www.productgrowth.blog/p/how-duolingo-hooks-users),
[Digia, Duolingo reminders](https://www.digia.tech/post/duolingo-habit-forming-reminders-retention-architecture/),
[StriveCloud, Duolingo gamification](https://www.strivecloud.io/blog/gamification-examples-boost-user-retention-duolingo),
[The PM Repo, Duolingo MAU](https://www.thepmrepo.com/articles/how-duolingo-gamified-monthly-active-users-lessons-in-habit-formation),
[Endowed progress effect](https://theprodlab.substack.com/p/endowed-progress-effect),
[Userpilot, progress bar psychology](https://userpilot.com/blog/progress-bar-psychology/).

**Done.** Every streak box opens on tap and says what it holds, how many days are left and,
when ready, lets you claim it. Claim results are always shown (granted, not yet, failed).

## 4. When to ask for a share

**Finding.** Ask at a high point (peak-end rule), rarely, and stop when someone says no.
People share things that say something about who they are (Spotify Wrapped).

Sources: [Umbrex, peak-end rule](https://umbrex.com/resources/frameworks/marketing-frameworks/peak-end-rule-experience-design/),
[Unstar, review prompt timing](https://unstar.app/blog/when-to-ask-for-app-reviews-timing-strategies-2026),
[The Frog Society, why we share Wrapped](https://www.thefrogsociety.com/p/spotify-wrapped-and-why-homo-sapiens),
[The Brand Hopper, Wrapped case study](https://thebrandhopper.com/brand/a-case-study-on-spotify-wrapped-the-storytelling-phenomenon/),
[Webtonic, Wrapped lessons](https://www.webtonic.io/blog/spotify-wrapped-marketing-strategy-7-lessons-from-a-viral-campaign).

**Done.** `SharePromptPolicy`: after the second answer in Ask, at most once a week, six times
ever, never after three dismissals or after the person has shared once.

## 5. The astrologer's voice

**Finding.** Horoscopes feel accurate through the Barnum effect, which also makes generic
text feel hollow on second read. Specific, short, chart-anchored answers feel personal.
Chat products work when they answer first and do not pad.

Sources: [The Decision Lab, Barnum effect](https://thedecisionlab.com/biases/barnum-effect),
[The Decision Lab, the science behind it](https://thedecisionlab.com/insights/business/the-science-behind-the-barnum-effect),
[Popular horoscopes and the Barnum effect](https://www.researchgate.net/publication/238047697_Popular_Horoscopes_and_the_Barnum_Effect),
[Yu-kai Chou, personal validation](https://yukaichou.com/behavioral-analysis/barnum-forer-effect-personal-validation-vague/),
[UX Magazine, conversation design](https://uxmag.com/articles/why-every-ux-designer-should-study-conversation-design),
[UX Studio, chatbot UI](https://www.uxstudioteam.com/ux-blog/chatbot-ui),
[Parallel, UX for AI chatbots](https://www.parallelhq.com/blog/ux-ai-chatbots).

**Done.** Answers lead with the answer, give one chart reason and stop (40–90 words, deep
120–180). Advice only when asked. No "your move", no "how can I help", no refusals on
questions about other people. The app never claims to be a human when sincerely asked.

## 6. Not looking like every AI-built app

**Finding.** The common tells: small uppercase eyebrow over every headline, em dashes
everywhere, purple gradients, emoji as icons, a subline under every title, words like
"journey", "elevate", "seamless", "delve".

Sources: [Developers Digest, AI design slop](https://www.developersdigest.tech/blog/ai-design-slop-and-how-to-spot-it),
[Tenex, 8 signs of AI slop UI](https://tenex.studio/en/blog/ai-slop-ui-8-signes/),
[What is AI slop](https://uxskill.laithjunaidy.com/what-is-ai-slop.html),
[Co-Star critique](https://www.auraeastrology.com/blog/co-star-app-review-2026-an-astrologers-honest-opinion),
[Unstar, astrology apps ranked](https://unstar.app/blog/co-star-sanctuary-pattern-nebula-stellium-astrology-apps-ranked-2026).

**Done.**
- 270+ em dashes removed from on-screen copy, reports, notifications and pre-written content
  (replaced with full stops, commas or colons). Both AI prompts now ban em and en dashes.
- Welcome tagline rewritten ("Your birth chart, read every day. Ask anything, any time.").
- "Journey", "seamless" lines replaced. Ask header collapses once a chat starts.
- Eyebrows that act as real section labels (dates, "Tonight's moon") were kept on purpose.

## 7. Onboarding and first value

Sources: [UXmatters, cognitive biases in onboarding](https://www.uxmatters.com/mt/archives/2024/04/the-psychology-behind-successful-user-onboarding-leveraging-cognitive-biases.php),
[RevenueCat, onboarding may be too short](https://www.revenuecat.com/blog/growth/why-your-onboarding-experience-might-be-too-short),
[RevenueCat, AI app retention](https://www.revenuecat.com/blog/growth/ai-app-retention-study).

No change this round beyond removing the default Delhi location. The map now starts on a
world view and places no marker until the person picks their birthplace.

## 8. Left for on-device work (see `ANTIGRAVITY_DESIGN.md`)

Illustrations and icon downloads, visual QA of every share card in light and dark, frame
timing on real devices, natal PDF visual check, release build with versionCode 64.
