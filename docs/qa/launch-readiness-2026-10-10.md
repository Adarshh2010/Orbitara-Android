# Orbitara local launch-readiness pass

10 October 2026. Saved locally on `main`. No emulator, USB device, APK/AAB packaging, deployment, Play upload, or Git push in this pass. This is a source and automated-validation review, not a claim that every native screen has been visually approved.

## Product changes

### Pro membership

The existing ivory/near-black/gold system and serif typography carry a quieter editorial layout. Three benefits explain the upgrade; plan rows, renewal terms, restore and the free exit remain visible. The entry feature determines the headline. Large text and short windows move the purchase area into scrolling content rather than letting it cover the screen. No timers, fabricated popularity, guaranteed predictions or invented trials.

US reference prices come from the backend's existing USD catalog. The actual local Google Play price remains visible in each non-USD plan row and in the renewal disclosure; checkout still uses the existing store product. If the reference catalog cannot load, the actual store price remains authoritative. This deliberately does **not** conceal the actual charge or present an exchange-rate estimate as a store price. Store price/currency and purchase/restore must be checked with a tester account.

The earlier [24-app paywall study](../design/pro-paywall-research-2026-10-10.md) records public sources, design decisions, and the limits of that research. Its prior APK validation predates the current no-package instruction.

### Palmistry

Replaced the old report presentation with the submitted photo, selectable life/heart/head/mounts readings, and animated line guides. The photo is not cropped or mirrored. Guides use model-returned normalized coordinates in the original image bounds, with an original-photo toggle and a reduced-motion path.

The backend now requires a photo, validates the reading, bounds coordinate counts/ranges, rejects incomplete paid output and refunds generation failures. It omits uncertain traces and discards model-produced health/love/wealth percentages. There is no generic hand template or invented accuracy score. The client no longer rejects photos based on skin colour. A reading already paid for with a question credit is readable/shareable without a second Pro gate.

These are **approximate AI photo annotations and traditional interpretations**, not scientific measurements. Coordinate validation does not prove that a model traced the correct crease. Real-photo testing across hand positions, lighting and skin tones remains required.

### Ask

GPT-5.4 is the premium reading model, with explicit no-reasoning mode for responsive short answers. GPT-4o remains a priced fallback, and the existing standard/provider fallback remains available. The paid compatibility report retains its separately pinned model. Provider-reported tokens are recorded against the model that actually served the call. The cost table includes GPT-5.4 at $2.75 input / $16.50 output per million tokens, including a conservative 10% reserve over the observed provider list price.

Prompts answer the actual question first, prefer concrete situations over flattering generalities, distinguish interpretations from evidence, and forbid invented chart placements, timing windows or claims about another person's private thoughts. Identity questions receive an honest answer. Safety/venting replies do not force engagement suggestions.

The answer and follow-ups are produced together. Suggestions refer to the answer, avoid already-asked questions, and are deterministically validated without a second model request. Pro request IDs now claim usage atomically and replay stored responses without another quota charge or generation. The previous session fix keeps suggestions with the in-memory chat across tab changes and clears chat on a fresh restart.

Live evaluation: six synthetic questions were run through GPT-4o, GPT-4.1 and GPT-5.4. The latter was selected by human-style qualitative review for more concrete answers and relevant continuations. All three response sets are saved in this folder. This small sample is **not** a reliability benchmark or proof that every reading will be correct. The first GPT-4o pass preceded one additional wording refinement; GPT-4.1 and GPT-5.4 used the same revised prompt. No real user profile or chart was used. GPT-5.4 returned four suggestions for each of the four substantive questions and none for identity/venting. Provider cost for its six synthetic calls was $0.04134; this small-context figure is not an estimate for every real conversation.

`backend/functions/scripts/evaluate-ask.cjs` reproduces an opt-in live evaluation using an environment-provided key. It makes six billed provider calls and writes only synthetic fixtures/responses. It is not run by the test suite.

Cost caveat: current quality-first routing serves the premium model to free and Pro questions; it does not enforce the hypothetical monthly downgrade described by older budget helpers. Wallet/daily limits bound requests, and spend is recorded, but those helpers' margin calculations do not establish actual subscription margin. The fabricated `$100 remaining` response was replaced with `null`.

### Daily experience and shared UX

Removed hashed/default lucky numbers, fixed time windows and invented fallback percentages. When the live reading is unavailable, the offline experience is explicitly an editorial reflection and does not claim a transit or energy score. Real supplied values remain unchanged.

Shared action pills meet a 48 dp minimum and grow for larger text. Navigation, Ask pacing, onboarding and palm line reveal respect reduced motion. The preference reacts to settings changes. Long staggered lists no longer accumulate multi-second entry delays. Explore refresh represents the actual request rather than an artificial pause. Spanish/Hindi accessibility labels retain the dynamic zodiac and energy values.

## Android release issues from the supplied Play screenshots

- Removed global R8 optimization/obfuscation disables and broad keep-all rules. Retained targeted Firestore DTO, navigation serialization and WorkManager compatibility rules.
- Upgraded Glance 1.1.0 to stable 1.2.0. Google's release notes identify the protobuf security fix in 1.1.1.
- Upgraded CameraX to stable 1.5.3. All 12 merged native libraries now have 16,384-byte ELF LOAD alignment.
- Enabled edge-to-edge and removed forced portrait/restricted-resizability settings. The main content stays centred at a readable maximum width, with horizontal safe insets; screens retain their vertical inset handling.
- Fixed the PDF/share text-layout constant flagged by lint. Enabled release lint correctness gates; style findings remain warnings.

R8 class renaming and ELF alignment can be verified locally. **Play warning clearance, final archive ZIP alignment, Android 15/16 runtime insets and 16 KB-device startup require a future packaged build and device/Play validation.** None is claimed from these source checks.

## Security and backend scope

The production dependency audit initially reported 14 known issues. Compatible lockfile updates reduced the current npm production audit to zero. That is a dependency-database result, not a guarantee against all security defects.

Reviewed authenticated routes, App Check handling, account/ledger writes, request limits, photo payload limits, Firestore owner restrictions, cleartext blocking and release credential configuration. Existing tests exercise authentication, entitlements, replay, refunds and server-owned balance controls. App Check enforcement remains a production configuration check (`APPCHECK_REQUIRED=true` after real Play Integrity registration); local tests do not prove deployed configuration. No credentials were printed, changed or deployed.

## Validation results

- Backend: **302 tests passed**, zero failures/skips.
- Android unit suite: **301 tests passed**, zero failures/skips on the final rerun.
- Dependency audit: **0 reported production vulnerabilities** after the lockfile update.
- Native ELF alignment: **12/12 libraries passed** across four ABIs.
- R8: optimizer completed on the preceding run; 1,230 of 1,250 surviving app class mappings were renamed. Its automatic Crashlytics mapping upload then failed on DNS. Final verification excludes that upload and packaging.
- Final Android unit/lint/R8 rerun: **BUILD SUCCESSFUL** (17m 24s), with Crashlytics upload excluded. **Zero lint errors/fatals**; 444 nonfatal warnings and 44 hints remain. The final mapping contains 1,230 renamed app classes out of 1,250 surviving app class entries. These mapping counts are not Google Play DEX optimization percentages.
- `git diff --check`: clean.

The first optimization attempt failed writing a local Gradle cache entry; it was rerun without the build cache. The second completed optimization but failed the automatic mapping upload described above. Those failures are retained here rather than hidden.

## Remaining manual release gate

1. Both themes, large font/display size, landscape/tablet and Android 15/16 insets: onboarding, Home/Today, Ask, Explore, natal chart, compatibility, tarot, sky, journal, wellness, reports and Profile.
2. Ask: repeated follow-up taps, slow/failing network, tab switching, rotation, fresh restart and sign-out. Confirm no duplicate generation/charge and no previous chat resurrection.
3. Palmistry: camera/gallery, non-palm photo, dark/light skin, poorly lit or partly hidden lines, original-photo toggle, rotation, reduced motion and share output. Check guide placement against the actual photograph.
4. Billing: actual localized prices and trials, cancellation, restore, pending activation, entitlement refresh and free exit. No real transaction was performed here.
5. Release-only runtime: R8 serialization/reflection, notifications/widgets, deep links, report/PDF export, and an upgrade from the current installed version.
6. Later packaging: ZIP page alignment, signed release startup on a 16 KB device, Crashlytics mapping upload, Play SDK warning review and backend deployment. These require the future release workflow; no APK/AAB was created here.

## Authoritative references

- [Android app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)
- [Android 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- [Android edge-to-edge guidance](https://developer.android.com/develop/ui/compose/system/insets)
- [Glance release notes](https://developer.android.com/jetpack/androidx/releases/glance)
- [CameraX release notes](https://developer.android.com/jetpack/androidx/releases/camera)
- [Google Play subscriptions policy](https://support.google.com/googleplay/android-developer/answer/9900533?hl=en)
- [OpenAI GPT-5.4](https://developers.openai.com/api/docs/models/gpt-5.4)
- [OpenAI GPT-4.1 prompting guide](https://developers.openai.com/cookbook/examples/gpt4-1_prompting_guide)
- [OpenRouter reasoning parameters](https://openrouter.ai/docs/guides/best-practices/reasoning-tokens)
- [OpenRouter structured outputs](https://openrouter.ai/docs/guides/features/structured-outputs)

No model vendor documentation establishes astrology's predictive validity. Astronomical calculations, generated interpretations and photo annotations remain distinct in this review.
