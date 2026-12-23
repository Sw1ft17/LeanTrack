# Changelog

## v0.0.2-fix3
- Ride recording now automatically stops after 3 minutes continuously below 4 km/h and trims the trailing stationary samples before saving.
- Cache dashboard/settings preferences in Activity state; refresh them on resume instead of reading SharedPreferences on every gyro callback.
- Align the Settings version label with this hotfix.


Versions look like `0.0.1a1`: version 0.0.1, alpha, build 1.

## v0.0.2-fix2
- GPS status is live: searching, weak or locked with accuracy, on the main screen and in Crew Up
- Smoother motion: screens slide by direction, the lean arc and max ticks glide, map tiles fade in, lists animate

## v0.0.2
- Added a Settings page with on-device persistent preferences
- Independently show or hide the live lean meter and speedometer
- Toggle ride-history route heat coloring; disabled mode shows a neutral route
- Optional recent live GPS trail, limited to 400 points and cleared after 3 minutes stopped
- Toggle frosted glass panels and buttons for a simpler solid-surface look

## v0.0.1a2
- Liquid-glass interface: real blur of the live map behind the panels, and a light that slides across glass edges as you lean
- Smooth animations: spring buttons, panels that rise in, pulsing REC dot, rolling speed number, fading screen changes

## v0.0.1a1 (first build)
- Live lean angle gauge with calibration, max left and right
- GPS speed
- Ride recording with automatic start (above 15 km/h) and automatic stop (3 minutes stopped)
- Ride history with route map, peak lean and peak speed markers
- Live map on the main screen that follows you, with pan, pinch zoom and fit
- Dark CARTO map tiles, glass-style interface

### Draft UI polish (not an official release)
- Reworked the dashboard top bar into a GPS status chip and compact, dedicated icon controls for map recenter, Settings, and History to reduce crowding.
- Added an About LeanTrack section to Settings with draft version, repository link, and technology/map attribution.
- Made Settings vertically scrollable to keep the About section reachable on shorter displays.
