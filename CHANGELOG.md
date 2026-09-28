# Changelog

All notable changes to the CosmicPath project.

## [Unreleased] - Security and payments hardening

Fixes from the September 2026 audit. Every exploit below has an end-to-end API test in
`backend/functions/src/app.test.js` that reproduces the attack and asserts it now fails.

### Fixed
- **Daily free questions could be minted without limit** by sending an out-of-range
  `x-timezone-offset`. Offsets are now bounded to real UTC offsets and the free-question
  day can only move forward. The Pro fair-use cap is counted per UTC day.
- **A replayed request id produced unlimited paid answers.** A replay now returns the answer
  stored the first time and never calls the model again.
- **Streak milestones were paid for any day the client named**, including the day-30
  compatibility report. The server now counts distinct days of use and pays against that.
- **The $14.99 2027 forecast never unlocked after purchase.** RevenueCat reconciliation now
  grants it, and one purchase covers the buyer's chart (plus one correction).
- **Every palm photo reading failed** with a ReferenceError and hung until timeout without
  refunding the question.
- The compatibility dossier generated AI text for anyone; it now requires an unlocked report.
- The astrology proxy had no App Check, rate limit, daily cap or cache.
- Any signed-in user could trigger the horoscope warm-up (dozens of model calls).
- Referrals were paid at sign-up and could be written directly to Firestore by the app;
  the referrer is now paid server-side when the referee first uses the product.
- Firestore rules moved from a blocklist (which missed `forecast2027Unlocked`) to an
  allowlist; rules are tested in the Firestore emulator (`backend/rules-test`).
- The Admin & QA panel was visible to every user in release builds.
- `super.onCreate` could be called twice in `MainActivity`; 6 lint errors fixed.

### Changed
- Onboarding asks for sign-up before the paywall, so purchases attach to a real account.
- Model spend is recorded from provider-reported token counts instead of a character estimate.
- Free compatibility previews are limited to 10 new ones per day.
- The weekly plan shows its monthly equivalent.
- Release builds use R8 code and resource shrinking.
- API: CORS closed, 64 KB JSON limit (4 MB for palm photos), constant-time secret checks,
  JSON error bodies, Cloud Function memory 1 GiB → 512 MiB.

## [1.1.0] - 2026-08-02

### 🎉 Major Release - 7 Core Improvements

This release significantly enhances the app's production readiness, user experience, accessibility, and maintainability.

---

### ✨ Added

#### 1. Backend Proxy Server
- Express.js backend server for secure API proxying
- Rate limiting: 100 requests per 15 minutes per IP
- CORS protection with whitelist
- Helmet.js security headers
- Request compression
- Health check endpoint
- Separate routes for Claude, Gemini, and Prokerala APIs
- Environment-based configuration
- Deployment-ready for Railway, Heroku, Cloud Run

**Files:** `backend/*`, `BackendApiClient.kt`

#### 2. Comprehensive Test Coverage
- Unit tests for accessibility utilities
- Error handler tests with Mockito
- Rate limiter tests with coroutines
- Subscription manager tests
- 40+ test cases covering critical paths
- Mockito integration for Android components
- Coroutine testing support

**Files:** `app/src/test/**/*Test.kt`

**Dependencies:**
- Mockito Core 5.7.0
- Mockito Kotlin 5.1.0
- AndroidX Core Testing 2.2.0

#### 3. Robust Error Handling
- Centralized `ErrorHandler` with reactive state
- 8 error types with context-aware messages
- `RetryPolicy` with exponential backoff
- `Result` wrapper for safe operations
- UI components: `ErrorDialog`, `InlineErrorMessage`, `ErrorSnackbar`, `EmptyStateError`
- Global error observer
- User-friendly error messages
- Retryable vs non-retryable error classification

**Files:** `ErrorHandler.kt`, `ErrorComponents.kt`

#### 4. Accessibility Features
- Screen reader support utilities
- Semantic labels for all UI elements
- WCAG-compliant formatting
- Date/time/percentage announcements
- Zodiac and astrological term formatting
- Accessibility modifier extensions
- Content descriptions library

**Files:** `AccessibilityUtils.kt`

**Supported:**
- TalkBack integration
- Voice input compatibility
- Screen reader announcements
- Semantic roles and headings

#### 5. Firebase Analytics & Crashlytics
- Comprehensive event tracking (30+ events)
- Screen view tracking
- User property tracking
- Crash reporting with context
- Error breadcrumbs
- Custom attributes
- API performance monitoring
- Funnel tracking for subscriptions
- User behavior analytics

**Files:** `AnalyticsManager.kt`

**Events Tracked:**
- User lifecycle (signup, login)
- AI questions and answers
- Horoscope interactions
- Compatibility checks
- Journal entries
- Streak milestones
- Subscription events
- Feature usage
- Errors and crashes

#### 6. Localization Support
- English (default)
- Hindi (हिंदी) - Complete translation
- Spanish (Español) - Complete translation
- 100+ translated strings
- Navigation labels
- Error messages
- Success messages
- Screen content
- Zodiac signs and elements
- RTL support ready

**Files:** `values/strings.xml`, `values-hi/strings.xml`, `values-es/strings.xml`

**Coverage:**
- All user-facing text
- Dynamic content with formatting
- Accessibility labels
- Error and success messages

#### 7. Client-Side API Rate Limiting
- Token bucket rate limiting algorithm
- Exponential backoff (1s → 30s max)
- Request queue with priority (LOW, NORMAL, HIGH, CRITICAL)
- Per-endpoint rate limiters
- Automatic request throttling
- Concurrent request limiting (5 max)
- Wait time calculation
- Remaining request tracking

**Files:** `RateLimiter.kt`

**Rate Limits:**
- Claude: 50 req/min
- Gemini: 60 req/min
- Prokerala: 100 req/hour
- Backend: 200 req/min

---

### 🔧 Changed

- Updated `build.gradle.kts` with new dependencies
- Added Firebase Crashlytics plugin
- Added backend configuration fields (`BACKEND_URL`, `BACKEND_API_KEY`)
- Updated `MainActivity.kt` to initialize analytics
- Enhanced release build configuration for production

---

### 🏗️ Infrastructure

- Node.js backend server (Express.js)
- Firebase Analytics integration
- Firebase Crashlytics integration
- Testing infrastructure with Mockito
- Localization resource structure
- Rate limiting system
- Error handling framework

---

### 📦 Dependencies Added

#### Backend (Node.js)
```json
{
  "express": "^4.18.2",
  "cors": "^2.8.5",
  "dotenv": "^16.3.1",
  "axios": "^1.6.2",
  "express-rate-limit": "^7.1.5",
  "helmet": "^7.1.0",
  "compression": "^1.7.4"
}
```

#### Android (Kotlin)
```kotlin
// Firebase
implementation("com.google.firebase:firebase-crashlytics")

// Testing
testImplementation("org.mockito:mockito-core:5.7.0")
testImplementation("org.mockito:mockito-inline:5.2.0")
testImplementation("org.mockito.kotlin:mockito-kotlin:5.1.0")
testImplementation("androidx.arch.core:core-testing:2.2.0")
```

---

### 📚 Documentation

- `IMPROVEMENTS.md` - Comprehensive improvement guide
- `SETUP_GUIDE.md` - Quick setup instructions
- `CHANGELOG.md` - This file
- `backend/README.md` - Backend deployment guide
- Inline code documentation
- Test documentation

---

### 🔒 Security

- API keys removed from release builds
- Backend authentication with secret keys
- CORS protection
- Rate limiting to prevent abuse
- Helmet.js security headers
- Input validation
- Error message sanitization

---

### ♿ Accessibility

- WCAG compliance groundwork
- Screen reader support
- Semantic labeling
- Content descriptions
- Keyboard navigation ready
- High contrast ready

---

### 🌍 Internationalization

- Locale-based string resources
- Dynamic language switching ready
- RTL layout support ready
- Date/time localization
- Number formatting localization

---

### 📊 Analytics & Monitoring

- User behavior tracking
- Conversion funnel tracking
- Error rate monitoring
- Crash reporting
- API performance tracking
- Feature adoption metrics
- Engagement metrics

---

### 🧪 Testing

- Unit test coverage
- Coroutine testing
- Mock-based testing
- Integration test foundation
- Accessibility testing foundation
- Error handling tests
- Rate limiting tests

---

### 🚀 Performance

- Request throttling
- Rate limiting
- Exponential backoff
- Request queuing
- Concurrent request control
- Response caching ready
- API call optimization

---

### 💡 Developer Experience

- Clear error messages
- Comprehensive logging
- Debug utilities
- Test helpers
- Documentation
- Setup guide
- Troubleshooting guide

---

### ⚠️ Breaking Changes

**None** - All changes are backward compatible. The app will work without backend setup (falls back to direct API calls in debug mode).

---

### 🔜 Migration Guide

#### For Existing Installations

1. **Update dependencies:**
   ```bash
   ./gradlew clean build
   ```

2. **Update local.properties:**
   ```properties
   BACKEND_URL=NO_BACKEND_URL
   BACKEND_API_KEY=NO_API_KEY
   ```

3. **Enable Crashlytics:**
   - Open Firebase Console
   - Enable Crashlytics for your project
   - Download updated `google-services.json` if needed

4. **Run tests:**
   ```bash
   ./gradlew test
   ```

5. **Test the app:**
   - Install on device
   - Verify all features work
   - Check analytics in Firebase Console

#### For New Installations

See `SETUP_GUIDE.md`

---

### 📝 Notes

- Backend deployment is optional but recommended for production
- Analytics requires Firebase project setup
- Localization works out of the box
- Tests can be run immediately after Gradle sync
- All improvements have graceful fallbacks

---

### 🙏 Acknowledgments

- Firebase for analytics and crash reporting
- RevenueCat for subscription management
- Prokerala for astrology API
- Anthropic for Claude API
- Google for Gemini API

---

### 📞 Support

For issues or questions:
1. Check `IMPROVEMENTS.md` troubleshooting section
2. Review `SETUP_GUIDE.md`
3. Check Android Studio Build Output
4. Review Firebase Console logs

---

## [1.0.0] - 2026-08-01

### Initial Release

- Jetpack Compose UI
- Firebase Authentication
- RevenueCat Subscriptions
- AI Oracle (Claude + Gemini)
- Daily Horoscopes
- Birth Chart Analysis
- Compatibility Checker
- Journal Feature
- Streak System
- Cloud Sync
- Token-based Paywall

---

**Full Changelog:** https://github.com/yourusername/cosmicpath/compare/v1.0.0...v1.1.0
