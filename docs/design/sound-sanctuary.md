# Sound Sanctuary

The page follows a player-first hierarchy: a quiet photographic cover, selected tone,
playback controls, remaining time, then a grouped list of all seven tones. It follows the
app's light or dark palette rather than forcing dark mode. Typography uses the existing
serif and sans families; colour is reserved for selection and secondary actions.

The timer, listening volume, practical needs, and full listening guide open as bottom
sheets. This keeps the first screen short while retaining the original eight need-based
entry points, six timer choices, tone histories, practical suggestions, and evidence notes.
The grouped library identifies Pro tones before they are selected.

Audio still requires Play, pauses on background, and releases on exit. A tone switch resets
its session clock. Timer changes reset elapsed time; No timer continues until paused.
The screen stays awake only during playback. The volume sheet controls the existing audio
engine. The first two tones remain free. Pro selections open the existing paywall; a saved
Pro selection cannot play after entitlement has expired.

One restrained line follows the existing four-second inhale, hold, exhale, rest rhythm.
It is a breathing cue rather than a simulated live audio analyser. Remove Animations keeps
it still; there is no looping video, animated engraving, or repeating vibration. Tone
changes use a short crossfade. There are no automatic session starts or periodic prompts.

The cover is NASA Earth Observatory's real MODIS ocean surface photograph, with credit
and source in the listening guide and `design_assets/CREDITS.md`. Audio remains the
existing bundled steady tones. The cover does not imply a new water/nature recording.

Headless UI checks cover deliberate playback, pause, timer selection, working volume,
free tone selection without autoplay, the Pro gate, light/dark views, and doubled text.
The compatibility matrix includes Android 7 at 320 × 568 dp, Android 9 landscape at
720 × 360 dp, Android 15 at 320 × 568 dp with doubled text, and Android 16 tablet at
840 × 1180 dp with RTL layout and 1.5× text. Playback has a 64 dp touch target, sheets
scroll independently of their Done button, and the content column is capped at 560 dp.
The cover is shorter on short screens. Large text stacks the title, frequency, and
session status rather than compressing them into a fixed row.

Android 7 uses legacy test graphics for interaction checks; the matching narrow layout
is visually rendered with Android 15 native graphics. All checks use reduced motion.
These automated configurations do not replace physical-device audio and accessibility
testing. No emulator is needed to run them.

Run `./gradlew :app:testDebugUnitTest --tests '*SoundSanctuaryTest'
-Proborazzi.test.record=true` to record the layouts. The unit test runtime uses Java 21
for Robolectric's Android 16 support; the app's Java/Kotlin target remains 17.
