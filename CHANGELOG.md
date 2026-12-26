# LeanTrack Changelog

## 0.0.2 (versionCode 12)
- Promoted the `0.0.2-glass-blur` build to the official `v0.0.2` release (`versionName = "0.0.2"`, `versionCode = 12`).
- Renamed the `Glass UI` toggle in Settings to `Advanced Textures` with a clear subtitle covering GPU backdrop blur on Android 12+ and translucent fallback on older versions.
- Updated the Settings About section (`BuildConfig.VERSION_NAME`, G-G telemetry description, Supabase Realtime credit) and refreshed `README.md`, `MapTiles.kt` User-Agent (`LeanTrack/0.0.2`), and `supabase_crew_setup.sql`.
- Cleaned and dead-centered `ic_history.png`, `ic_settings.png`, and `ic_fit.png` (stray alpha specks removed, uniform 144×144 icon box centered on 192×192 canvas).
- Kept all `0.0.2-glass-blur` visual and telemetry upgrades: real GPU backdrop blur across live floating controls and telemetry deck, live G-G load strip, de-cramped Ride Detail screen with custom Slider and side-by-side chart + compact G-G reticle, TopEnd `FIT` button, and static glass buttons without press scaling.

## 0.0.2-glass-blur (versionCode 11)
- Replaced flat white-fade overlay in `GlassPanel` with real GPU backdrop blur (`Modifier.blur` on Android 12+) using dark smoked tint and subtle hairline rim; removed milky white gradient wash from `Modifier.glass`.
- Applied real backdrop blur across all live map floating controls (GPS pill, Crew pill, History, Settings, Compass, Recenter) and bottom telemetry deck.
- Removed manual `offset(y = 1.dp)` on the History icon button.
- Added live G-G load telemetry strip (mini reticle, lateral G, signed longitudinal G, total G) to the live Dashboard.
- De-cramped Ride Detail screen: scrollable layout, grouped stats card, side-by-side taller telemetry graph + compact G-G reticle, custom-styled Slider, taller fixed-height map (`320.dp`), moved `FIT` button to `TopEnd`, and increased auto-fit route padding.
- Fixed hardcoded version label in Settings to read `BuildConfig.VERSION_NAME` and removed unused `pressScale` state in `GlassButtons.kt`.

## 0.0.2 G-G + Liquid Glass upgrade (draft)
- Added selected-sample G-G load plot to ride detail: longitudinal GPS speed-change G and lean-derived lateral G.
- Reworked glass panels/surfaces with layered border and shadow.

## 0.0.2-telemetry-draft (versionCode 9)
- Corrected History route-map drag direction so the map follows the finger.
- Added a ride telemetry chart for speed, lean angle, and longitudinal acceleration estimated from GPS speed changes.
- Added a timeline scrubber that selects a sample and highlights its corresponding location on the ride map.
- Ride samples retain optional GPS altitude and acceleration values; older LT1 ride files remain readable with safe defaults.
- Removed button press scaling for a restrained Liquid Glass interaction style.

## 0.0.3a1 draft (developer/test build)
- Added GPS elevation profile in ride details with filtered ascent/descent totals and elevation range.
- Added ride telemetry CSV sharing/export (timestamp, GPS, speed, lean estimate, longitudinal G, altitude).
- Added off-screen Crew rider edge indicators with rider initials so connected riders remain locatable outside the map viewport.
- Ride Activity Story: four selectable layouts (Route Focus, Stats Focus, Minimal, Cinematic), improved spacing/typography, optional photo background support, soft glow on route line, cleaner selection dialog.
- Existing ride recording, map, Crew/Supabase configuration and settings remain based on the supplied 0.0.2 source.
