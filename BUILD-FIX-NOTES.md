# LeanTrack build repair

## Root causes fixed
1. **Plugin version conflict (`app/build.gradle.kts`):** The latest `build-log.txt` failed because `app/build.gradle.kts` had `id("com.android.application") version "8.9.1" apply false` (root plugin syntax) while `8.7.3` was already on the classpath. Root `build.gradle.kts` now declares all plugin versions (`AGP 8.9.1`, `Kotlin 2.4.21`), and `app/build.gradle.kts` applies them without versions or `apply false`.
2. **AAR metadata & SDK compatibility:** `compileSdk` is set to `36` with `AGP 8.9.1` and `Gradle 8.12` (satisfies `androidx.browser:browser:1.10.0` and `co.touchlab:kermit-*:2.2.0`), and `androidx.lifecycle:lifecycle-runtime-compose` / `-android` are pinned to `2.8.7` to prevent `2.11.0` from requiring AGP `9.1.0+` and `compileSdk 37`.
3. **Kotlin metadata compatibility:** Kotlin, Compose compiler, and serialization plugins are pinned to `2.4.21` to match Supabase (`3.9.0`) / Ktor (`3.0.3`) / `kotlin-stdlib` metadata.
4. **GitHub Actions push failure:** `.github/workflows/build.yml` drops the `Unpack ZIP` and `Save log to repo on failure` `git push` steps (which fail without `workflows` token scope) and uploads `build-log` and `LeanTrack-apk` as workflow artifacts instead.
5. **Repo cleanup:** Removed duplicate root-level `AndroidManifest.xml`, `debug.p12`, stale `HistoryScreens.kt`, stale `MapTiles.kt`, and stale `build-log.txt`, plus a duplicate `PaddingValues` import in `GlassButtons.kt`.

## Note
- Do **not** rename this ZIP to `LeanTrack.zip` if your old `Unpack ZIP` workflow is still on `main` (GitHub blocks pushing `.github/workflows/build.yml` via `GITHUB_TOKEN`). Update `.github/workflows/build.yml`, `build.gradle.kts`, and `app/build.gradle.kts` directly on GitHub instead.
- A full Gradle build cannot be run in this environment; GitHub Actions (`Build APK`) performs the final compile check.

## Round 2 (compileDebugKotlin fixes from run log 138071514353)
1. **`app/src/main/java/com/leantrack/crew/CrewManager.kt`:** Removed invalid top-level `import io.github.jan.supabase.realtime.presenceChangeFlow` (`channel.presenceChangeFlow()` is a member on `RealtimeChannel`), added `import kotlinx.serialization.json.jsonObject`, and encoded `CrewPresenceState` via `json.encodeToJsonElement(CrewPresenceState.serializer(), ...).jsonObject` so `channel.track(...)` receives the required `JsonObject`.
2. **`app/src/main/java/com/leantrack/ui/theme/GlassButtons.kt`:** Already has the duplicate `PaddingValues` import removed (the duplicate still existed on `main` if only the 3 Gradle/workflow files were updated).

## Packaging note (`LeanTrack.zip`)
- `.github/workflows/build.yml` is intentionally excluded from `LeanTrack.zip` so GitHub Actions' `Unpack ZIP` step can commit and push unpacked files to `main` without hitting the `GITHUB_TOKEN` `workflows` permission block.
- All 4 `:app:compileDebugKotlin` errors from Actions run `138071514353` (`CrewManager.kt` lines 16 and 228, and `GlassButtons.kt` duplicate `PaddingValues` import) are fixed inside this ZIP, along with `build.gradle.kts` (`AGP 8.9.1`, `Kotlin 2.4.21`) and `app/build.gradle.kts` (`compileSdk = 36`, `lifecycle-runtime-compose:2.8.7`).

## Round 3 (Merged Crew Up timeout/GPS-decoupling + Logs viewer + flat upload ZIP — v0.0.2-fix1)
- **Base & assets:** Built flat from `LeanTrack-main.zip` (latest `LiveMap.kt`, `MapTiles.kt`, `HistoryScreens.kt`, `GlassButtons.kt`, `app/debug.p12`, and all 4 PNG drawables in `app/src/main/res/drawable-nodpi/`). `.github/` is intentionally excluded so GitHub Actions' `Unpack ZIP` step can commit & push unpacked files to `main` cleanly.
- **Crew Up fixes (`CrewManager.kt`, `CrewModels.kt`, `CrewScreen.kt`, `app/build.gradle.kts`):**
  - Sanitized `CARTO_KEY`, `SUPABASE_URL` (trailing `/` stripped), and `SUPABASE_KEY` during `BuildConfig` generation and runtime.
  - Added `withTimeout` guards on auth (10s), channel subscribe (15s), presence track (10s), broadcast (5s), and cleanup (3s), with `CancellationException` rethrown first and a working **Cancel joining** action.
  - Decoupled GPS lock from host/join (`hasLocalGps`, `updateLocalLocation` wired from `MainActivity.kt` location callbacks).
  - Kept `channel.presenceChangeFlow()` without invalid top-level import, and kept `JsonObject` payload for `channel.track(payload)`.
  - Added `CrewManager.configSummary()` (non-secret host / key type / key length diagnostics).
- **Diagnostics (`AppLog.kt`, `LogsScreen.kt`, `SettingsScreen.kt`, `MainActivity.kt`):**
  - Unified in-memory ring buffer (400 entries) with persisted uncaught crash log (`last_crash.log`), `d()`/`i()`/`w()`/`e()`, and `entries`/`lines` StateFlows.
  - Added `Settings -> App logs` screen with All/Crew filter, header diagnostics, Copy, and Clear, plus the collapsible `DIAGNOSTICS` panel inside `CrewScreen`.
- **Versioning:** Bumped `versionCode` to `6` and `versionName` to `0.0.2-fix1` so Android installs cleanly over `v0.0.2`.
