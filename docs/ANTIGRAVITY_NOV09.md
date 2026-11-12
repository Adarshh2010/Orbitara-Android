# Antigravity: production audit fixes, build and release checks (9 Nov 2026)

Full findings: `docs/audit/production-audit-2026-11-09.md`. The general device matrix is still `docs/ANTIGRAVITY_FINAL.md`.

## Rules

- Never print, log or commit `.env`, `local.properties`, keystores or service accounts.
- Never force-push. Emulators only, never the owner's phone.
- Ask the owner **"deploy?"** before every deploy and before uploading anything to Play.
- Report only what you ran and saw.

## 0. What to commit

**This audit's files only:**
- `app/src/main/java/com/orbitara/astrology/data/AnswerReports.kt` (new)
- `app/src/main/java/com/orbitara/astrology/ui/ask/AnswerReportSheet.kt` (new)
- `app/src/main/java/com/orbitara/astrology/ui/ask/AskVisuals.kt`
- `app/src/main/java/com/orbitara/astrology/ui/ask/AskQuestionPrompts.kt`
- `app/src/main/java/com/orbitara/astrology/ui/home/AnnouncementCard.kt`
- `app/src/main/java/com/orbitara/astrology/ui/components/sky/EngravedSky.kt`
- `app/src/main/java/com/orbitara/astrology/ui/explore/ExploreLibrary.kt`
- `app/src/main/java/com/orbitara/astrology/data/PlacementInterpretations.kt`
- `app/src/main/java/com/orbitara/astrology/theme/EmotionalCopy.kt`
- `app/src/main/java/com/orbitara/astrology/notifications/NotificationContentRepository.kt`
- `app/src/main/java/com/orbitara/astrology/ui/home/today/OfferSheet.kt`
- `backend/firestore.rules`
- `backend/rules-test/rules.test.js`
- `backend/functions/package-lock.json`
- `PRIVACY_POLICY.md`
- `website/privacy.html`
- `backend/website/privacy.html`
- `RELEASE_CHECKLIST.md`
- `docs/audit/production-audit-2026-11-09.md`
- `docs/ANTIGRAVITY_NOV09.md`

**Not yours to commit:** the other uncommitted files (Ask screen, view model, streaks, numerology, `shared/`, backend `app.js` and `questionService.js`) belong to another session. Leave them uncommitted unless the owner says otherwise.

## 1. Build and tests (JDK 21)

```
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:bundleRelease
cd backend/functions && npm ci && npm test        # expect 460/460
```

Fix only real compile errors (imports, types). List every fix with its file and line.

## 2. Firestore rules tests

```
cd backend/rules-test && npm ci && npm test
```

Expect 16 passing. The new test is "a reader can report an answer but never read, change or delete a report".

## 3. Check on emulators (light and dark, font scale 1.0 and 2.0)

**Ask: report an answer.**
1. Get an answer and tap **Report** (next to Save, Share, Copy and Listen). A sheet opens with 4 reasons and an optional note. "Send report" is disabled until a reason is picked.
2. Send it. It shows "Thank you". In Firebase console, a document appears under `users/{uid}/answer_reports` with reason, note, answer, question, appVersion and createdAt.
3. In airplane mode it shows "That didn't send…" and nothing crashes.

**Ask search:** the × that clears the search is easy to hit (48 dp).

**Today:** the constellation behind the greeting is lighter. Text is clearly readable in light and dark.

**Library:**
- It opens with "All reads / Saved / Unread" and a "Refine by subject or kind" link. Tapping the link opens the subject and kind chips.
- Picking a subject keeps them open. "Every kind" plus an empty subject lets them fold again.
- `LibraryExperienceTest` passes.

**Big Three reveal and compatibility report:** check Jupiter-to-Pluto texts for a few signs. They should read plainly, e.g. "You grow by going first." No "divine", "realm" or "mystic".

**Announcement card:** the dismiss target is 48 dp.

**Pro copy:** the Today offer card and the "You're getting deeper" notification both say 10 questions a day. Search the built strings for "15 questions" or "15 personal"; there must be none.

Then run the crash matrix from `docs/ANTIGRAVITY_FINAL.md` section 2, at least API 24, 33 and 36, plus the tablet. `adb logcat -b crash -d` must be empty.

## 4. Deploy (only after the owner says "deploy")

```
cd backend && firebase deploy --only firestore:rules
cd functions && npm ci && firebase deploy --only functions
firebase deploy --only hosting      # republishes privacy.html, if hosting serves website/
```

## 5. Play Console: Data Safety

Compare the Data Safety form with the table in `docs/audit/production-audit-2026-11-09.md` ("Play Data Safety answers"). Report every difference. Do not submit the form; the owner does.

## 6. Owner switches (do NOT flip these yourself; report the numbers)

- **App Check:** in Firebase console → App Check → APIs, report the share of verified requests for Cloud Functions over the last 7 days. The owner turns on `APPCHECK_REQUIRED=true` only when the current build is close to 100% verified.
- **Admin MFA:** report whether Identity Platform multi-factor is enabled and whether each admin is enrolled. `ADMIN_REQUIRE_MFA=true` must wait until it is.

## 7. Commit and push

```
git add <the files listed in step 0>
git commit -m "Production audit: report AI answers (Play policy), patched backend deps, plain outer-planet texts, 48dp targets, quieter header art, calmer Library filters, one Pro question count, current Data Safety answers"
git push origin main
```

## 8. Report back

- Unit, lint, backend and rules test results, and every fix you made.
- Screenshots: the Report sheet (before and after sending), the console document, Today's header in light and dark, the Library with and without Refine open.
- Crash matrix results.
- App Check verified percentage and MFA status.
- Data Safety differences, if any.
- The pushed commit hash and the `.aab` path. Do not upload it.
