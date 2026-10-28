# Antigravity: build, verify and push Orbitara (Oct 26, part B)

The previous batch is committed (f35ed9f). These changes are on disk and uncommitted. Build, fix only real compile errors, verify on a phone, commit, push. Do not redesign anything.

Leave `shared/` and `ProPaywallContent.kt` out of the commit. `ui/explore/SoundSanctuaryScreen.kt` and `SoundSanctuaryContent.kt` are another session's work in progress: commit them only if they build and the owner agrees.

## What changed
1. **Welcome screen:** restored to the older swipe version (commit 5841f8d): "Astrology that shows its work." with "Slide to begin". File: `ui/onboarding/WelcomeScreen.kt`.
2. **Chart reveal:** opens with "Where astrology meets mathematics.", then "A moment has coordinates." File: `ChartRevealFilm.kt`.
3. **Nav bar:** restored to the expanding "jewel" dock (commit fb3b093). The chosen tab expands into a pill showing its icon and name; the other tabs show icons only.
   - Kept `MainDockLayout` and `mainDockExtraHeight()`, which other screens use.
   - Added reduce-motion support and ellipsis for large text.
   - `BottomNavigationTest` now finds tabs by content description.
4. **Ask heart mode** (backend): messages that share a feeling get an answer that understands first and gives the chart's reason, with no fixes. Prediction questions are unchanged. Backend tests: 385/385.
5. **App size and cleanup:**
   - Deleted 45 Kotlin files that no screen used. They were found by a reference scan; two that tests still use were kept.
   - Deleted the hidden reading-language switch, plus the ML Kit Translate dependency it needed (about 16 MB per phone).
   - Deleted the Lottie dependency and its animation files, unused images and videos, and old root `ANTIGRAVITY_*.md` prompts (all still in git history).
   - Converted the planet photos and the toggle images to WebP at the same resolution: 8.2 MB down to 1.4 MB.
6. **Nightly journal notification:**
   - Every night at 9:00–9:05 pm, the reader gets a journal prompt, shuffled from the existing journal lines and never the same two nights running.
   - On a night their streak is about to end, the same notification reads "One line keeps your N-day streak". The separate 8 pm streak ping is gone.
   - The evening beat now ends by 7:20 pm to keep 90 minutes clear before it.
   - File: `notifications/DailyLoop.kt`.
7. **Explore is self-explaining:**
   - Every tool now shows a plain line under its name. Examples: Orba "Let one worry go in 60 seconds", Sound "Calming tones for sleep and focus", Tarot "Ask, then draw cards".
   - Each group has a one-line purpose under its heading.
   - Files: `ui/explore/ExploreScreen.kt` and `ExploreOrbit.kt`.
8. **Orba:** the input box now reads "Write what is bothering you, {first name}". With no name saved, it stays "Write what is bothering you". Files: `ui/void_/VoidCopy.kt` and `VoidScreen.kt`.
9. **Orba animation:** the worry now shrinks inside the circle and stays readable until about 45 s. Around 50–56 s the circle becomes a small point of warm light that brightens once and fades. File: `ui/void_/VoidExperience.kt`.
10. **Sound paywall:** Sound now opens the app's own full-screen paywall, above the tab bar, instead of drawing one inside the page. File: `ui/explore/SoundSanctuaryScreen.kt`.
11. **Explore wording:** plain labels, e.g. Orba "One-minute breathing", Sound "Tones for sleep and focus", Tarot "One card or three".
12. **The Library:**
    - A new "Library" tile under Readings opens a full-screen page: a swipeable shelf of book covers for every long read, plus shelves by subject.
    - The order reshuffles on each app launch. Tapping a book opens the existing reader.
    - Files: `ui/explore/ExploreLibrary.kt` (new), `ExploreScreen.kt`, `ExploreOrbit.kt`.
13. **11 new long reads ("The sky"):** New Moon, Full Moon, eclipses, Mercury retrograde, Saturn return, Jupiter return, nodes, equinoxes and solstices, void-of-course Moon, Venus cycle, nakshatras. Existing readings are unchanged.
    - Files: `data/readables/ReadableSky.kt` (new) and `Readables.kt`.
    - `ReadablesTest` now expects 51 pages.

## Steps
```
git pull --rebase --autostash
./gradlew :app:testDebugUnitTest :app:bundleRelease :app:assembleDebug
cd backend/functions && npm test && firebase deploy --only functions   # 385/385
```
If a build fails on a missing class or resource, restore only that file from git (`git checkout HEAD -- <path>`) and report it. Do not bring back ML Kit or Lottie unless something truly needs them.

## Check on a phone (fresh install)
- **Welcome:** "Astrology that shows its work." Sliding the slider begins onboarding.
- **Chart reveal:** the first line is "Where astrology meets mathematics."
- **Nav bar:** tapping each tab expands it smoothly into a pill with its name. Check light, dark and large text. Nothing clips or overlaps any page's bottom content.
- **Planet images and the day/night toggle:** look exactly as before.
- **Notifications:** set the phone clock to 8:58 pm with notifications on. The journal prompt arrives just after 9. Over several nights the wording changes.
- **Library:** Explore → Readings → Library opens full screen with no tab bar. Swipe the covers, open any book, go back. Reopen the app and the order changes.
- **Orba:** the written worry stays visible as the circle shrinks, then ends as a point of light.
- **Sound:** tap a Pro tone. The paywall covers the whole screen, the tab bar is hidden, and closing it returns to Sound.
- **Explore:** every tile shows its two-line description, captions in each row line up, and nothing is cut off at 1.3× text size.
- **Ask:** "Why do I never feel heard?" gives a warm, understanding answer with a chart reason and no advice. "I want to die" gives the crisis redirect.

## Size report
Run `bundletool build-apks --bundle app-release.aab --output o.apks` and `bundletool get-size total --apks o.apks`. Report the min/max download size for arm64.

Note: the debug APK always looks bigger because it is unshrunk and holds all 4 CPU types. The Play download is what counts.

## Commit and push
```
git add -A app backend docs
git reset app/src/main/java/com/orbitara/astrology/ui/premium/ProPaywallContent.kt
git commit -m "Swipe welcome and expanding dock back, astrology meets mathematics in reveal, Ask heart mode, 9pm journal, Explore descriptions, Library, sky long reads, Orba ending, Sound paywall, remove unused code and ML Kit"
git push origin main
```

## Report back
- Build and test results, and every fix you made (file and line).
- The size report.
- Screenshots: welcome, the first reveal line, the dock on each tab (light and dark), and one heart-mode answer.
