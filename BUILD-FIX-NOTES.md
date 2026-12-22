# LeanTrack build repair

## Change
- Updated the Kotlin Gradle, Compose compiler, and Kotlin serialization plugins from 2.0.21 to 2.4.21.

## Why
The December 22, 2026 GitHub Actions log showed Kotlin compiler 2.0.21 trying to read dependencies compiled with newer Kotlin metadata:
- Supabase modules: metadata 2.4.0
- Ktor modules: metadata 2.3.0
- Kotlin standard library: metadata 2.4.0

This mismatch caused `:app:compileDebugKotlin` to fail and triggered a Kotlin compiler internal error while analyzing `LeanEngine.kt`. Kotlin 2.4.21 can read these newer metadata versions and is compatible with the project's AGP 8.7.3 and Gradle 8.10.2 configuration.

## Validation status
The source/configuration repair is applied. A fresh Gradle build was not run in this environment, so the GitHub Actions build remains the final compile verification.
