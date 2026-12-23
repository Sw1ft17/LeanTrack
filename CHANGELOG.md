# LeanTrack changelog

## 0.0.2-telemetry-draft (versionCode 9)
- Corrected History route-map drag direction so the map follows the finger.
- Added a ride telemetry chart for speed, lean angle, and longitudinal acceleration estimated from GPS speed changes.
- Added a timeline scrubber that selects a sample and highlights its corresponding location on the ride map.
- Ride samples now retain optional GPS altitude and acceleration values; old LT1 ride files remain readable with safe defaults.
- Added selected-sample speed, lean, acceleration, and elevation readouts.
- Removed button press scaling to keep the Liquid Glass interaction style restrained and static.
- Existing Liquid Glass surfaces and the Settings glass toggle remain in place.

**Telemetry note:** longitudinal G is an estimate derived from recorded GPS speed changes, not a calibrated raw accelerometer measurement. Older rides show 0 G where the new fields were not stored.


## 0.0.2 G-G + Liquid Glass upgrade (draft)
- Added selected-sample G-G load plot to ride detail: longitudinal GPS speed-change G and lean-derived lateral G.
- Reworked glass panels/surfaces with brighter translucent upper layer, multi-stop tint, top-edge reflection, layered border and shadow.
- Kept existing telemetry chart and scrubber.


## 0.0.2-glass-blur (versionCode 11)
- Replaced flat white-fade overlay in `GlassPanel` with real GPU backdrop blur (`Modifier.blur` on Android 12+) using dark smoked tint and subtle hairline rim; removed milky white gradient wash from `Modifier.glass`.
- Applied real backdrop blur across all live map floating controls (GPS pill, Crew pill, History, Settings, Compass, Recenter) and bottom telemetry deck.
- Fixed History, Settings, and Fit icon alignment and size balance by stripping stray alpha specks and dead-centering all three PNG drawables; removed manual `offset(y = 1.dp)` on History.
- Added live G-G load telemetry strip (mini reticle, lateral G, signed longitudinal G, total G) to the live Dashboard.
- De-cramped Ride Detail screen: scrollable layout, clean grouped stats card, side-by-side taller telemetry graph + compact G-G reticle, custom-styled non-purple Slider, taller fixed-height map, moved FIT button to TopEnd, and increased auto-fit route padding.
- Fixed hardcoded version label in Settings to read `BuildConfig.VERSION_NAME` and removed unused `pressScale` state in `GlassButtons.kt`.
