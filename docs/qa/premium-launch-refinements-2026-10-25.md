**Premium experience and launch measurement — 25 October 2026**

This implements the product recommendations from the 24 October prelaunch assessment. It preserves the constellation artwork, five main tabs and existing purchase entitlements. It does not establish customer satisfaction, commercial success or predictive validity.

**Reading and visual consistency**

- Shared body typography is 18sp with 29sp line height. Long palm paragraphs and chart/match story paragraphs gain sentence-boundary spacing without dropping or rewriting their content. Paragraph preservation is checked in English, Hindi and Japanese.
- Explore tool pages keep their constellation engraving in the header, with an opaque full-width reading canvas beneath. Palmistry no longer places the engraving behind the body. Its extra historical notes are optional, and photo legends wrap on smaller widths.
- Ask retains its celestial welcome, with substantially quieter artwork during a conversation. No new icon pack or illustration asset was introduced.
- Muted annotation colours and parchment gold were adjusted for readability. The base primary, secondary, muted and gold text colours pass a 4.5:1 contrast check on the canvas, card and elevated-card surfaces in both palettes. This is a token check, not a complete accessibility certification of every screen or translucent element.
- Compatibility introduces the couple and their free reading before the numerical comparison. The comparison reads as chart alignment out of 100, with a short explanation that it is an astrological pattern score. It is not presented as a measured likelihood of relationship success.

**First use and navigation**

- Welcome opens with the practical benefit: personal readings for the day, relationships and real questions. The start action is a normal Create my chart button. Larger text and shorter displays can scroll instead of losing the action beneath the viewport.
- All five destinations retain visible names. The active destination keeps the filled Orbitara treatment. Navigation grows at larger text sizes; Home, Ask, Journal, Explore, compatibility and the fixed Profile actions reserve the extra space.
- The shared tap guard accepts the first tap immediately while preserving protection against repeated taps.
- The fixed free chart reading and full-chart purchase/open actions remain outside the scroll area above navigation. Owned/unowned states and separate natal-sharing access remain intact.

**Free and paid value**

- Pro distinguishes all chart placements in the app from the separately purchased downloadable report. The distinction appears near the opening benefit, rather than only at the end of the page.
- The Pro footer exposes Restore purchases through its existing billing callback. At larger font sizes the plan choices stack; local prices can wrap rather than being clipped. Missing prices remain unavailable and retryable; no reference amount is substituted into checkout.
- Palm follow-up questions and shares use the same visible-chapter policy. A free Ask follow-up can no longer include the hidden paid life-line chapter. Pro owners retain all four chapters. This closes an indirect paid-content leak without changing the purchase policy.
- No purchase was made, entitlement granted, account cleared or billing price changed in this pass. Real regional checkout still requires the intended Play test track and account.

**Content feedback and commercial measurement**

- Chart and match stories emit categorical opening and reached-end events. Ask records a displayed answer. Optional usefulness feedback appears after a completed answer or at a story's end; it never interrupts reading with a popup.
- Feedback remembers a submitted response across screen restoration. Event payloads contain only reading kind and the helpful/not-helpful value. The server rejects invalid categories and strips all other properties on these new events, including questions, answers and birth data.
- The protected admin Reading experience panel shows observed openings, reached-end counts and usefulness among voters. It clearly states that these are events in the selected dates across all countries, not unique retained customers or a representative satisfaction survey. An empty dataset remains an empty state. Opening and ending counts may belong to different visits or cross date boundaries; no false completion probability is calculated.
- Revenue metrics exclude sandbox payments. MRR uses the observed price of the actual payer; another payer's regional price and the reference USD catalog are no longer substituted. Missing payer prices remain unknown/excluded, with a clear explanation.
- New-user conversion joins payer records to signup dates within the selected window. Existing customers are excluded; missing signup data or a bounded join that cannot be completed produces an unavailable metric. This is a selected-window measure, not day-35 download conversion.
- The dashboard shows actual renewal events. It no longer treats cancellation intent plus expiration as a churn rate; historical paid-cohort retention is required for that calculation. Revenue after refunds is allowed to be negative and is explicitly distinguished from profit before fees, generation costs and acquisition spend.
- Existing acquisition attribution, session/cohort return, purchase, entitlement-confirmation and model-cost instrumentation remain in place. The founder still needs real cohorts, provider/store invoice reconciliation, channel spend and renewal opportunities after launch. No marketing purchase or external outreach was performed.

**Public claims**

The website retains NASA/JPL attribution for the published orbital elements, but removes the blanket Swiss Ephemeris/DE431 and sub-arcsecond promise. It distinguishes the network ephemeris and approximate local calculation paths, and explains the two zodiac frames. Paid-report distinctions were also clarified. The corrected page and admin assets are deployed to the existing Vercel project; the additive telemetry and corrected financial calculations are deployed to the existing Firebase API.

**Verification and limits**

- The full Android unit suite passed 439 tests after the visual, navigation, feedback and initial payment-copy changes. Later palm-context changes receive a focused repeat covering the context policy and affected UI, along with final compilation, APK assembly and lint.
- The complete backend suite passes 354 tests, including authorization, feedback sanitisation/aggregation, missing-price MRR, regional-price separation, sandbox exclusion, signup/payment cohort joining and renewal reporting.
- Native headless UI checks cover both palettes, navigation at 100%, 150% and 200% text size, welcome and Pro at 200%, fixed Profile actions at 200%, story opening, paid chapter controls and natal-sharing access. No emulator was started and no image-preview popup was opened.
- Source-copy checks and whitespace checks pass. Public API health/config/question-pack checks succeed; unauthenticated access to the new admin endpoint returns 401. Live model-response quality and native checkout are not inferred from those checks.
- Physical-device installation and walkthrough require the phone to appear in ADB. The user authorized installing and opening the APK without clearing data. No connected USB or paired wireless device was visible initially; the successful installation and later connection loss are recorded below.

**Final package and device evidence**

The latest focused repeat passes 31 tests, with zero failures/errors/skips, after adding the optional reading-basis notes and the palm-context policy. Final APK assembly and lint succeed. Lint reports zero errors, 494 warnings and 35 hints. The updated complete backend suite passes 359 tests.

APK: `app/build/outputs/apk/debug/app-debug.apk`, version 2.3.8 (94), 148,396,364 bytes. SHA-256: `60894889d546a8a371fc8e930409da88c9812442c48371ed1fbb9d5f1376cd92`. APK Signature Scheme v2 verification succeeds.

The physical realme RMX3870 reconnected with debugging authorized. Android CLI completed installation and MainActivity activation successfully, without uninstalling or clearing data. The ADB connection subsequently disappeared before the layout/foreground walkthrough could complete. A full physical-device screen review is therefore still outstanding; installation and launch are confirmed by the deployment tool, not inferred from a screenshot.

**Additional editorial pass inspired by the supplied reader comments**

The comments are individual opinions, not a representative preference study. Official CHANI and TimePassages product pages were checked for context: https://www.chani.com/app and https://astrograph.com/cloud/signup.php . No copy or artwork was taken from them, and superiority over either app is not claimed.

Ask now offers an optional The astrology behind this note when the response supplies evidence. It displays the response's own placements and limitations, including birth-time uncertainty; the UI invents none. Today's source note also explains that the daily reading is shared by people with the same Sun sign and distinguishes it from the personal chart context available in Ask. The Home eyebrow is no longer constrained to a height that clips larger text.

Ask's editorial brief now calls for warmth, useful candour, a real-life connection and a brief explanation of supplied astrology. It rejects fear-based hooks, shame, forced therapy language and repeated personality reassurance. The daily brief varies examples with the supplied Moon/house theme and avoids invented events or exact times. Both the API and the existing warmDailyHoroscopes writer were successfully deployed. Existing saved/published readings are not silently rewritten; the new brief applies to new generations.

Five live provider samples were evaluated with synthetic inputs and the current production prompt builder/candidate order: correction of a mistaken assumption, arithmetic, an unsupported exact job-date request in Hinglish, a friendship question in Arabic, and English presentation advice with a supplied Mercury placement. All five returned HTTP 200 and completed normally. Review found no invented chart placement or date in these samples; 17 × 24 returned 408, and the chart example cited only Mercury in Virgo/house 3. This is a small prompt-quality sample, not a user study or an end-to-end authenticated purchase/Ask test. Results: `docs/qa/ask-editorial-tone-2026-10-25.json`.

The first Node-based live-evaluation attempt could not complete locally. The recorded successful sample used verified-TLS Python requests with prompts and model candidates built by the current Node service. No credentials, real birth details or user accounts are included in the result artifact.

The later onboarding calculation story, larger expandable Big Three, longer readings and dismissible Profile shortcut are recorded separately in [calculation-story-2026-10-25.md](calculation-story-2026-10-25.md). Its APK supersedes the package hash above.
