# LeanTrack

An Android app for tracking motorcycle lean angles, speed, and ride telemetry—built with Kotlin and designed for clean, high-contrast glanceability on the road.

[![Build Status](https://github.com/Sw1ft17/LeanTrack/actions/workflows/<your-workflow-file>.yml/badge.svg)](https://github.com/Sw1ft17/LeanTrack/actions)
[![Latest Release](https://img.shields.io/github/v/release/Sw1ft17/LeanTrack?label=Download)](https://github.com/Sw1ft17/LeanTrack/releases/latest)

## Features

- **Live Telemetry:** Real-time lean angle and speed readout with a dark UI optimized for riding conditions.
- **Color-Coded Lean Thresholds:** Visual cues across lean zones (`0°–29°` cyan, `30°–44°` amber, `45°+` orange-red).
- **Ride History & Map Tiles:** Review past rides with route maps and ride detail breakdowns.
- **Automated Builds:** Compiled via GitHub Actions.

## Download & Install

1. Go to the [Releases](https://github.com/Sw1ft17/LeanTrack/releases/latest) page.
2. Download the latest `.apk` file under **Assets**.
3. Open the APK on your Android device (you may need to allow **Install from unknown sources**).

> **Note:** Mount your phone securely and never interact with the screen while riding.

## Building from Source

```bash
git clone [https://github.com/Sw1ft17/LeanTrack.git](https://github.com/Sw1ft17/LeanTrack.git)
cd LeanTrack
./gradlew assembleDebug
