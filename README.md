# LeanTrack

Motorcycle lean angle, speed, and G-G telemetry for Android. Mount your phone on the bars, calibrate, and ride: LeanTrack shows real-time lean angle, GPS speed, estimated G-force load, and a live map, then records rides for route and telemetry review.

> **Status: Alpha (`v0.0.2`).** Lean angle and GPS-derived G estimates are experimental and have not yet been fully validated at speed. Do not operate LeanTrack while riding.

## Features

- **Live lean gauge** with left/right arc, `UPRIGHT` dead zone, and persistent `MAX L` / `MAX R` markers
- **Mount calibration** for handlebar mounts: hold the bike upright facing you for 5 seconds; bias is saved on the device
- **Live G-G load strip** with mini reticle, lateral G (from lean angle), signed longitudinal G (from GPS speed changes), and combined total G
- **Live map** following your position with heading arrow, lean-colored trail, pinch-zoom, two-finger rotation, fading compass, and recenter control
- **Advanced Textures** (`Settings -> Appearance`): real GPU backdrop blur (`RenderEffect` / `Modifier.blur`) with dark smoked tint and hairline rims on Android 12+, clean translucent fallback on older Android versions, or solid surfaces when turned off
- **Crew Up (optional multiplayer)** via Supabase Realtime Broadcast & Presence: host or join a 6-character room code to see riders live on the map with speed and lean
- **Ride recording & history**: manual start/stop plus automatic start above `15 km/h` and stop after 3 minutes stopped, personal-best badges, and clean ride summaries
- **Ride Detail telemetry**: grouped stats card, scrollable layout, side-by-side Speed / Lean / GPS G chart with timeline scrubber, compact G-G reticle, and interactive route map (`LEAN` or `SPEED` heat modes) with peak markers
- **On-device diagnostics**: view and copy live Crew Up, GPS, and error logs from Settings or Crew Up

## How telemetry is measured

- **Lean angle** fuses the gyroscope (fast response) with the accelerometer when stationary and GPS speed + turn rate while moving.
- **Longitudinal G** is estimated from recorded GPS speed changes rather than a calibrated raw accelerometer stream; older ride files load safely with missing new fields defaulting to `0`.
- **Lateral G** is derived from the current lean angle (`tan(lean)`).

## Install

LeanTrack is sideloaded. Download the APK from the latest release (or the `LeanTrack-apk` GitHub Actions artifact), allow installs from your browser, and open it. Grant **precise location** and notification permissions when prompted.

## Build from source

- Kotlin, Jetpack Compose (`compose-bom:2024.12.01`), `minSdk 26`, `targetSdk 35`, `compileSdk 36`
- Dependencies: AndroidX Compose / Activity, Supabase Kotlin SDK (`auth-kt`, `realtime-kt`), Ktor OkHttp client, `kotlinx-serialization-json`
- Built via GitHub Actions (`.github/workflows/build.yml`) using Gradle 8.12 and JDK 17

### Optional GitHub Actions secrets

| Secret | Purpose |
| --- | --- |
| `CARTO_KEY` | Enables CARTO dark map tiles. When unset, LeanTrack falls back to darkened OpenStreetMap tiles. |
| `SUPABASE_URL` | Supabase project URL for Crew Up multiplayer (no trailing slash). |
| `SUPABASE_KEY` | Supabase **anon/publishable** client key only (never `service_role`). See `supabase_crew_setup.sql` for optional Realtime RLS policies. |

Solo mode works normally without any secrets configured.

## Known limitations

- Lean accuracy and GPS-derived G estimates still need real-world validation at speed
- Auto-start and auto-stop run while the app is open
- Metric units only for now
- No GPX/CSV ride export yet

## Credits

Map data © OpenStreetMap contributors. Map tiles © CARTO.

## Safety

LeanTrack is alpha software and not a safety device. Keep your eyes on the road and review telemetry only after stopping.
