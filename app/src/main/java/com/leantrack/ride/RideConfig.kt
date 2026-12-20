package com.leantrack.ride

/** Tunable ride-detection settings. */
object RideConfig {
    /** Recording starts by itself once GPS speed stays above this. */
    const val AUTO_START_KMH = 15f

    /** After a manual stop, auto-start waits until speed drops below this. */
    const val AUTO_REARM_KMH = 5f

    /** Consecutive good GPS fixes above the speed before a ride starts. */
    const val AUTO_START_FIXES = 3

    /** Fixes less accurate than this (metres) don't count towards auto-start. */
    const val AUTO_START_MAX_ACCURACY_M = 25f
}
