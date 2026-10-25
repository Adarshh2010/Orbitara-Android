# Fixed chart actions and prominent free readings

24 October 2026

## Result

- Profile has a fixed reading area above the floating tab bar: Read more about you, then Unlock your full chart. The full chart screen uses the same actions above the system navigation area.
- The free action opens the existing complete ChartStory reader directly. Its duration comes from the actual reading, and no chart purchase is required.
- The full-chart action opens the chart-specific paywall when unowned. Owners see Open your full chart and open the existing print/report studio. Pro alone does not grant the separate report entitlement.
- Fixed actions live outside the scrolling content. Each page measures their actual height, including navigation insets, and reserves that space so the last rows remain readable at larger font sizes.
- The Profile footer and floating tab bar share the bar's actual height/padding values. It is not an arbitrary offset. Actions disappear beneath full-screen feature overlays and the keyboard.
- Compatibility now features Read more about your match immediately after the pair's names/signs, before the written verdict, facet bars and paid report. The existing complete free MatchStory reader remains the destination.
- Profile membership wording was clarified to avoid implying the separate paid report is included in Pro.
- The user requested no more image-preview popups in this chat. No further preview images will be opened automatically.

## Verification

Focused tests passed before final packaging: fixed Profile positions before/after scrolling, visible final settings rows, real tab-bar clearance, 1.3x text, fixed full-chart actions, entitled/unowned labels, direct free-reader access and purchase routing. Existing share gates, story navigation and saved-chart checks also passed.

Final combined focused test/build/lint run succeeded: 25 tests passed with zero failures, errors or skips. Android lint reports zero errors (494 existing warnings and 57 hints remain). APK v2 signature verification passed. The packaged DEX contains the new fixed action component and labels.

Internal debug APK: `app/build/outputs/apk/debug/app-debug.apk`, 148,391,825 bytes. SHA-256: `771f7d6682b43d0d6ce4a5482292ccdd72f332cbb0019ecc4d0b911153b342aa`.

The ADB device was disconnected when packaging completed, so this build has not been installed on the phone. Installation is the only device step remaining; the user can install the delivered APK without uninstalling the current debug build.

No backend changes, database migration, purchase, entitlement grant, app-data clearing or emulator work were needed.
