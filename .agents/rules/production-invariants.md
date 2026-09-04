# Production Invariants: Android Stability, ProGuard/R8 & Backend Economics

These rules are persistent architectural invariants derived from root-cause analysis and remediation of Orbitara.

---

## 1. Android Jetpack Compose & Startup Invariants

### Safe Context Resolution
- **NEVER** cast `view.context as Activity` or `context as Activity`. Jetpack Compose views and sub-trees are routinely wrapped by `ContextThemeWrapper` or other AndroidX wrappers.
- **ALWAYS** traverse context wrappers safely:
  ```kotlin
  val activity = generateSequence(view.context) { ctx ->
      if (ctx is android.content.ContextWrapper) ctx.baseContext else null
  }.filterIsInstance<Activity>().firstOrNull()
  ```

### Experimental Compose Providers
- **DO NOT** wrap root application content in experimental Compose providers (e.g. `CompositionLocalProvider(LocalOverscrollFactory provides null)`) that may throw `NoSuchFieldError`, `NoClassDefFoundError`, or `NullPointerException` across different Android API levels.

### Drawable Inflation Safety
- **DO NOT** load XML `<layer-list>` drawables containing `<vector>` elements via `painterResource()`. On Android API < 29, the framework XML parser will throw `Resources.NotFoundException` or `InflateException`. Use pure Jetpack Compose Canvas / drawings or direct vector drawables.

### Slot Memoization & State Retention
- **NEVER** place an early `return` in a Composable before `remember*` or state initializations that execute conditionally.
- Use `rememberSaveable` for user input, form state, and sheet visibility across configuration changes (rotation, process death).

### Cold-Start Linkage Hardening
- Any hardware attestation, Play Integrity, or native checks (e.g. RootBeer, AppCheck) called in `Application.onCreate` MUST catch `Throwable` (not just `Exception`) to prevent `LinkageError` or `NoClassDefFoundError` on degraded or outdated Play Services devices from triggering an unrecoverable crash loop.

---

## 2. ProGuard, R8 & Navigation 3 Invariants

### Navigation 3 Route & Serializer Retention
- `androidx.navigation3` uses `NavKeySerializer`, which serializes `key::class.java.name` and reflects via `Class.forName(className)` and `SerializersKt.serializer(KClass)`.
- When ProGuard/R8 is enabled, **NEVER** obfuscate or strip navigation classes, their serializers, or application models:
  ```proguard
  -keep class com.orbitara.astrology.** { *; }
  -keepclassmembers class com.orbitara.astrology.** { *; }
  -keep interface androidx.navigation3.runtime.NavKey { *; }
  -keep class * implements androidx.navigation3.runtime.NavKey { *; }
  -keep class * implements kotlinx.serialization.KSerializer { *; }
  ```

### Kotlin 2.0+ Enum Entries
- Enums compiled in modern Kotlin use `.entries` (`public static kotlin.enums.EnumEntries getEntries()`). ProGuard rules must explicitly keep `entries`:
  ```proguard
  -keepclassmembers enum * {
      public static **[] values();
      public static ** valueOf(java.lang.String);
      public static **[] entries;
      public static ** getEntries();
  }
  -keep enum * { *; }
  ```

### Low-Memory R8 Build Stability
- On resource-constrained development machines (≤ 8 GB RAM):
  - In AGP 8.9+, use `getDefaultProguardFile("proguard-android-optimize.txt")`.
  - Add `-dontoptimize` in `proguard-rules.pro` to bypass high-memory multi-pass bytecode optimizations that exhaust memory and cause daemon termination.

---

## 3. Backend Financial, Economic & Authentication Invariants

### Server-Authoritative Economic Grants
- **NEVER** trust client-supplied credit amounts, token balances, or reward values (e.g. in `/streak/claim` or reward callbacks).
- The server MUST maintain an internal lookup table and derive all grants server-side.
- Non-qualifying or invalid days/requests must return `HTTP 400 Bad Request`.
- Deterministic idempotency keys (e.g. `streak_restore_${uid}_days_${streakDays}_${date}`) must be enforced to prevent replay attacks.

### Zero-Trust User Authentication & Impersonation Prevention
- **NEVER** allow client-controlled headers (such as `x-client-id`) to set or override `req.user.uid`.
- Shared API keys (`x-backend-api-key`) must ONLY authenticate trusted backend-to-backend services and map to `req.user = { isService: true }`, never a normal user wallet.
- User actions must be validated via cryptographic session tokens (Firebase Auth ID token) verified through `verifyIdToken()`.
- Sensitive operations (`/ask`, `/palmistry`, `/streak/claim`) must enforce Firebase App Check attestation.

### Timezone Neutrality
- **NEVER** hardcode regional offsets (e.g. IST / UTC+5:30) for daily resets in global apps. Read the client's `x-timezone-offset` header or use UTC as the canonical baseline.
