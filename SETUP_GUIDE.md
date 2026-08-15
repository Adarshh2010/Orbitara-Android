# CosmicPath Setup Guide

Quick start guide to get all new improvements working.

## 🚀 Quick Setup (5 minutes)

### 1. Update local.properties

Add these new keys to your `local.properties` file:

```properties
# Existing keys (keep these)
ANTHROPIC_API_KEY=your_anthropic_key
GEMINI_API_KEY=your_gemini_key
ASTROLOGY_CLIENT_ID=your_prokerala_client_id
ASTROLOGY_CLIENT_SECRET=your_prokerala_client_secret
REVENUECAT_API_KEY=your_revenuecat_key

# NEW: Backend configuration (for production)
BACKEND_URL=NO_BACKEND_URL
BACKEND_API_KEY=NO_API_KEY
```

### 2. Sync Gradle

```bash
# In Android Studio
File > Sync Project with Gradle Files

# Or via command line
./gradlew clean build
```

### 3. Update Firebase Configuration

1. Open Firebase Console: https://console.firebase.google.com
2. Select your project
3. **Enable Crashlytics:**
   - Go to Crashlytics
   - Click "Enable Crashlytics"
4. **Verify Analytics:**
   - Go to Analytics > Dashboard
   - Should be automatically enabled
5. Download latest `google-services.json` if needed

### 4. Test the App

```bash
# Run unit tests
./gradlew test

# Run app on device/emulator
./gradlew installDebug

# Or use Android Studio "Run" button
```

## 🌐 Backend Setup (Optional - For Production)

The app works without a backend (uses direct API calls in debug mode). For production:

### Option 1: Quick Deploy to Railway

```bash
cd backend
npm install

# Install Railway CLI
npm install -g @railway/cli

# Login and deploy
railway login
railway init
railway up
```

### Option 2: Deploy to Heroku

```bash
cd backend
npm install

# Install Heroku CLI from https://devcenter.heroku.com/articles/heroku-cli

heroku login
heroku create cosmicpath-backend
git init
git add .
git commit -m "Initial backend"
git push heroku main

# Set environment variables
heroku config:set ANTHROPIC_API_KEY=your_key
heroku config:set GEMINI_API_KEY=your_key
heroku config:set ASTROLOGY_CLIENT_ID=your_id
heroku config:set ASTROLOGY_CLIENT_SECRET=your_secret
heroku config:set API_SECRET_KEY=your_random_secret
heroku config:set ALLOWED_ORIGINS=https://your-app-domain.com
```

### Option 3: Google Cloud Run

```bash
cd backend

# Build Docker image (create Dockerfile first)
gcloud builds submit --tag gcr.io/PROJECT-ID/cosmicpath-backend

# Deploy
gcloud run deploy cosmicpath-backend \
  --image gcr.io/PROJECT-ID/cosmicpath-backend \
  --platform managed \
  --region us-central1 \
  --allow-unauthenticated
```

### Update Android App

After deploying backend, update `local.properties`:

```properties
BACKEND_URL=https://your-backend-url.com
BACKEND_API_KEY=your_secret_api_key_from_backend
```

## 🧪 Testing

### Run All Tests

```bash
./gradlew test
```

### Run Specific Test Classes

```bash
./gradlew test --tests AccessibilityUtilsTest
./gradlew test --tests ErrorHandlerTest
./gradlew test --tests RateLimiterTest
./gradlew test --tests SubscriptionManagerTest
```

### View Test Results

```
app/build/reports/tests/testDebugUnitTest/index.html
```

## 🌍 Testing Localization

### On Device/Emulator

1. Go to Settings > System > Languages
2. Add Hindi (हिंदी) or Spanish (Español)
3. Set as primary language
4. Open CosmicPath app
5. All text should display in selected language

### In Android Studio

1. Open app
2. Click language selector (if implemented) or change device language
3. Verify strings load from correct resources

## 📊 Verify Analytics

### Debug Mode

```bash
# Enable analytics debug mode
adb shell setprop debug.firebase.analytics.app com.example.cosmicpath

# View logs in Android Studio Logcat
# Filter by "FA" or "Analytics"
```

### Firebase Console

1. Open Firebase Console
2. Go to Analytics > DebugView
3. Run your app
4. See real-time events

### Test Events

```kotlin
// Add to any screen to test
AnalyticsManager.logScreenView("TestScreen", "TestScreen")
AnalyticsManager.logFeatureUsed("test_feature")
```

## 🐛 Troubleshooting

### Build Errors

```bash
# Clean build
./gradlew clean

# Invalidate caches (Android Studio)
File > Invalidate Caches / Restart

# Delete build folders
rm -rf app/build
rm -rf build
./gradlew build
```

### Crashlytics Not Working

1. Verify `com.google.firebase.crashlytics` plugin applied
2. Check `google-services.json` is up to date
3. Force a test crash:

```kotlin
throw RuntimeException("Test Crash")
```

4. Wait 5-10 minutes, check Firebase Console

### Rate Limiting Not Working

```kotlin
// Test rate limiter
lifecycleScope.launch {
    repeat(10) { i ->
        val result = ApiRateLimiters.claude.execute {
            println("Request $i")
            "success"
        }
        println("Result: $result")
    }
}
```

### Backend Connection Failing

1. Check backend URL in local.properties
2. Test backend directly:

```bash
curl https://your-backend-url.com/health
```

3. Check logs in backend hosting platform
4. Verify API key is correct

### Strings Not Translating

1. Verify `values-hi` and `values-es` folders exist
2. Check `strings.xml` format (must be valid XML)
3. Rebuild app: `Build > Clean Project` then `Build > Rebuild Project`
4. Uninstall and reinstall app

## ✅ Verification Checklist

- [ ] App builds successfully
- [ ] All unit tests pass
- [ ] No lint warnings
- [ ] Firebase Analytics enabled
- [ ] Crashlytics enabled
- [ ] Backend deployed (optional)
- [ ] Hindi translation works
- [ ] Spanish translation works
- [ ] Error dialogs display correctly
- [ ] Rate limiting prevents spam
- [ ] Analytics events logging

## 📚 Documentation

- Main improvements doc: `IMPROVEMENTS.md`
- Backend README: `backend/README.md`
- App README: Check root directory

## 🆘 Support

If you encounter issues:

1. Check `IMPROVEMENTS.md` troubleshooting section
2. Review Android Studio Build Output
3. Check Firebase Console for errors
4. Review backend logs (if applicable)
5. Verify all environment variables are set

## 🎉 You're Ready!

All improvements are now integrated. The app has:
- ✅ Secure backend proxy
- ✅ Comprehensive tests
- ✅ Robust error handling
- ✅ Accessibility features
- ✅ Analytics & crash reporting
- ✅ Multi-language support
- ✅ API rate limiting

Happy coding! 🚀
