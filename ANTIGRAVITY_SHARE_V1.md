# Antigravity — Shareables V1 (finish the job)

You are working on Orbitara (Android, Kotlin + Jetpack Compose). Share cards were just
rebuilt on one design system. Your job: finish the parts that need a device and new UI.
Read `BRAND.md` §2 and §8 first. Do not touch notification code — that is the next round.

## What already exists (do not rewrite)

- `utils/ShareCardKit.kt` — the system: 1080×1920 stock (obsidian, two lights, one tilted
  orbit, star dust, film grain, vignette), fonts (Cormorant Garamond = voice, DM Sans =
  facts, Cinzel = wordmark only), masthead, footer, hairlines, meters, `fit()` auto-sizing
  text, markdown stripping, zodiac glyphs forced to text presentation (U+FE0E).
- `utils/ShareCards.kt` — the 8 cards: `reading`, `daily`, `match`, `synastry`, `natal`,
  `tarot`, `streak`, `reflection`. Pure rendering, off the main thread.
- `utils/ShareUtils.kt` and `ui/components/ShareableDailyStoryCard.kt` — public entry
  points the screens call. `ImageShareHelper.shareBitmap` for suspend callers.
- Safe zones: everything readable sits between y=250 and y=1580 (Instagram/WhatsApp
  Status overlays). Body content lives in `BODY_TOP`(400)…`BODY_BOTTOM`(1450).

Rules that made it look designed, keep them:
1. One idea per card, set large. Evidence (placements, scores) set small beneath it.
2. Left-aligned editorial layout for words; centered only for a hero number.
3. Max two typefaces on any card body. No emoji. No 3D avatars. No "100% accurate" claims.
4. One accent colour per card (`Mood`). Never add gradients-on-text except `litInk`.
5. Never invent a number. If data is missing, omit the element.

## Tasks

### 1. Visual QA on a real device (most important)
Build a debug-only screen `ui/debug/ShareCardGallery.kt` (behind `BuildConfig.DEBUG`,
reachable from the Admin panel) that renders all 8 cards with fixture data into a
scrollable list at 30% scale, plus a "stress" set:
- names: "", "Li", "Anastasia-Konstantina", "आदर्श उपाध्याय" (Devanagari must not tofu)
- reading body: 20 chars, 400 chars, 2,000 chars with markdown `**bold**`, `- bullets`, `#`
- compatibility with no `reading` (facets empty), score 0, 100
- streak 1, 7, 365, 1200; tarot Major 0 (The Fool), Minor court cards
Fix any overlap, clipping, or ellipsis that cuts mid-word in a way that reads badly.
Check zodiac glyphs render as monochrome text, not emoji, on Samsung + Pixel.
If Devanagari shows tofu with Cormorant, add a fallback (`Typeface.CustomFallbackBuilder`
on API 29+, system serif below).

### 2. Share preview sheet (one component, every share goes through it)
`ui/components/SharePreviewSheet.kt` — ModalBottomSheet that:
- shows the rendered card (rounded 20dp, shadow) at ~60% screen height
- format toggle: **Story 9:16** (current) / **Post 4:5** (1080×1350) — add a 4:5 variant
  to `ShareCardKit` by parameterising `H`, `BODY_TOP`, `BODY_BOTTOM`, safe zones (4:5 has
  no overlays; use 96px margins all round). Each card function takes a `format` param.
- action row, in this order, with brand line icons (`OrbitaraIcons`, 1.5 stroke):
  **Instagram Story**, **WhatsApp**, **Save**, **More**.
  - Instagram Story: `Intent("com.instagram.share.ADD_TO_STORY")` with
    `setDataAndType(uri, "image/png")`, `putExtra("source_application", <Facebook App ID from
    remote config>)`, `FLAG_GRANT_READ_URI_PERMISSION`; grant permission to
    `com.instagram.android`. Fall back to the chooser if not installed.
  - WhatsApp: `setPackage("com.whatsapp")` with image + caption (caption = existing message
    with invite link). Fall back to `com.whatsapp.w4b`, then chooser.
  - Save: reuse `DownloadSaver` → Pictures/Orbitara. Toast "Saved to Photos".
  - More: existing chooser.
- Hide buttons for apps that are not installed (`packageManager.getLaunchIntentForPackage`).
  Needs `<queries>` entries in the manifest for both packages.
Route every existing share call (`ShareUtils.*`, `ImageShareHelper.shareBitmap`) through this
sheet instead of opening the chooser directly. Keep analytics: log `share_target` param.

### 3. Remaining surfaces still off-system
- `ui/components/PalmistryScanner.kt` share uses `CaptureCanvas` (screen capture). Replace
  with a `ShareCards.palm(...)` card on the kit: the user's palm line summary as the
  headline, the three line readings as the receipt. Never put the user's palm photo on it.
- `ui/ask/AskScreen.kt` "Share chart facts" (`onShareBasis`) sends plain text. Make it a
  `ShareCards.reading` card with the basis as the receipt.
- `ui/ask/RichCards.kt:123` passes sign names as people names to `shareMatchCard`. Pass the
  user's name and the partner name if known; otherwise render the signs with glyphs.
- Daily tarot widget + tarot screen: confirm the card face reads well next to the in-app
  `TarotCardArtwork`; if the artwork can be drawn to a Canvas, use it inside the frame.

### 4. Share buttons in-app
Audit every share affordance: same `OrbitaraIcons.Share` icon, 20–22dp, `inkSecondary`
tint in top bars, label "Share" on pills. No Material `Icons.*.Share` anywhere
(`grep -rn "Icons\.\(Rounded\|Default\|Filled\)\.Share"` must return nothing).
Add a share button where people expect one and there is none: the year forecast result,
numerology result, moon phase card.

### 5. Done means
- `./gradlew :app:compileDebugKotlin` passes, no new warnings in the share files.
- Screenshots of all 8 cards × 2 formats committed to `design_assets/share_cards/`.
- Stress set has no overlap at any size.
- Shared to a real Instagram story and WhatsApp chat once each; screenshot of both.
