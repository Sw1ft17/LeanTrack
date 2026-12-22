LeanTrack — CARTO Map Tone Update

This is a COMPLETE Android project ZIP based on the LeanTrack.zip project you supplied.
It preserves the existing project files and changes only:
  app/src/main/java/com/leantrack/ui/MapTiles.kt

Change:
- Applies a subtle cool graphite tone to CARTO's existing dark raster tiles.
- Keeps the OpenStreetMap fallback's existing DarkTiles color filter unchanged.
- Does not alter map behavior, tile caching, route colors, attribution, or other app features.

How to use:
1. Download and extract this ZIP.
2. Upload/replace the project files in your existing LeanTrack GitHub repository (use the same project root layout).
3. Run your existing GitHub Actions Android build workflow.

This is source code, not an APK. The project was not built or tested in Android Studio/CI here.
