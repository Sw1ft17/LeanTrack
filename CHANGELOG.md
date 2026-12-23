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
