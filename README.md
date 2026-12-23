# LeanTrack

Motorcycle lean angle and speed telemetry for Android. Mount your phone on the bars, calibrate, and ride: LeanTrack shows how far you're leaning, how fast you're going and where you've been, then keeps every ride so you can look at your peak lean and top speed on a map.

> **Status: alpha (v0.0.2).** Lean angle has not yet been checked against real riding at speed. Treat the numbers as experimental, and read them after you stop, not while you ride.

## Features

- **Live lean gauge** with left/right, an UPRIGHT dead zone, and MAX L / MAX R markers on the arc
- **Calibration** for any phone mount: bike upright, screen facing you, hold still for 2 seconds. Saved on the device
- **GPS speed** in km/h
- **Live map** on the main screen: follows you with a heading arrow, shows the ride trail coloured by lean, zooms out as you speed up. Drag to pan, pinch to zoom, **FIT** to snap back
- **Ride recording**: start and stop by hand, **starts automatically above 15 km/h**, **stops automatically after 3 minutes stopped** (the idle time is trimmed off). Very short rides are not saved
- **Ride history** with personal-best badges, and a ride detail screen with top speed, distance, time, average speed, max left and max right
- **Route map** for each ride, coloured by lean or by speed, with peak lean and peak speed markers, a legend and a scale bar
- **Settings page** with persistent toggles for lean HUD, speedometer, route heat map, recent live trail, and glass UI
- Dark, high-contrast interface with optional glass styling, built for glanceable use on a handlebar mount

## How lean is measured

Lean comes from the gyroscope, which is fast and smooth but drifts. It is corrected by the accelerometer when you are stopped, and by GPS speed plus turn rate when you are moving. An accelerometer on its own reads close to zero in a steady corner, so it can't be used alone on a bike.

## Install

LeanTrack is sideloaded. Download the APK from the latest release (or the build artifact in GitHub Actions), allow installs from your browser, and open it. Grant **precise location** and notifications when asked.

## Build from source

- Kotlin, Jetpack Compose, minSdk 26, no third-party libraries
- Built by GitHub Actions (`.github/workflows/build.yml`)
- Optional secret `CARTO_KEY` enables CARTO's dark map tiles. Without it the app falls back to darkened OpenStreetMap tiles

## Known limitations

- Lean accuracy still to be validated on real rides
- Auto-start and auto-stop only work while the app is open
- Metric units only for now
- No export or multiplayer yet

## Roadmap

Units, GPS filtering and crash recovery, lean and speed timeline chart, landscape handlebar mode, bike profiles, shareable ride cards, GPX and CSV export, diagnostics, live crews.

## Credits

Map data © OpenStreetMap contributors. Map tiles © CARTO.

## Safety

LeanTrack is alpha software and not a safety device. Don't operate it while riding.

> Draft UI polish: the dashboard uses compact dedicated top-bar icon controls, and Settings includes an About section with app version, repository link, and technology/map attribution. This remains a development draft, not the official 0.0.2 release.


## Telemetry draft update
Ride History includes a speed/lean/G timeline scrubber linked to the route cursor. Longitudinal G is estimated from GPS speed changes and is not a calibrated raw accelerometer reading. Ride files written before this update remain compatible; their added telemetry fields default to zero.
