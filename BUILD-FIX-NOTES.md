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
