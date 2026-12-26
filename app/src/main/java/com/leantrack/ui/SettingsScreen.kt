package com.leantrack.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.BuildConfig
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.ambientGlow
import com.leantrack.ui.theme.glass

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    showLean: Boolean,
    onShowLean: (Boolean) -> Unit,
    showSpeed: Boolean,
    onShowSpeed: (Boolean) -> Unit,
    heatMap: Boolean,
    onHeatMap: (Boolean) -> Unit,
    liveTrail: Boolean,
    onLiveTrail: (Boolean) -> Unit,
    glassUi: Boolean,
    onGlassUi: (Boolean) -> Unit,
    onOpenLogs: () -> Unit = {},
    onExportDiagnostics: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(LeanTrackColors.ScreenBackground).ambientGlow()
            .safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(end = 18.dp), color = LeanTrackColors.CrispWhite, fontSize = 34.sp)
            Text("SETTINGS", color = LeanTrackColors.CrispWhite, fontSize = 20.sp)
        }
        Text("LIVE HUD", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp)
        SettingRow("Lean angle meter", "Show the live lean gauge and lean readout", showLean, onShowLean)
        SettingRow("Speedometer", "Show the live GPS speed panel", showSpeed, onShowSpeed)
        Text("MAP & HISTORY", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp)
        SettingRow("Heat map", "Color recorded routes by lean or speed", heatMap, onHeatMap)
        SettingRow("Recent live trail", "Show a short trail behind you; clears after 3 minutes stopped", liveTrail, onLiveTrail)
        Text("APPEARANCE", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp)
        SettingRow("Advanced Textures", "Enable GPU backdrop blur and translucent glass surfaces (Android 12+ blur)", glassUi, onGlassUi)
        Text("DIAGNOSTICS", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp)
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).clickable(onClick = onExportDiagnostics)
                .padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Export sensor diagnostics CSV", color = LeanTrackColors.CrispWhite, fontSize = 16.sp)
                Text("Recent raw accelerometer + gyroscope samples and lean estimate", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
            }
            Text("⇧", color = LeanTrackColors.UnitLabel, fontSize = 22.sp)
        }
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).clickable(onClick = onOpenLogs)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("App logs", color = LeanTrackColors.CrispWhite, fontSize = 16.sp)
                Text("View and copy live Crew Up, GPS, and error logs", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
            }
            Text("›", color = LeanTrackColors.UnitLabel, fontSize = 22.sp)
        }
        Text("ABOUT LEANTRACK", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp)
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("LeanTrack v${BuildConfig.VERSION_NAME}", color = LeanTrackColors.CrispWhite, fontSize = 16.sp)
            Text("Live lean, speed & G-G motorcycle telemetry", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
            Text(
                "GitHub repository ↗",
                Modifier.clickable {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Sw1ft17/LeanTrack")))
                },
                color = LeanTrackColors.CrispWhite, fontSize = 14.sp
            )
            Text("Built with Kotlin, Jetpack Compose, Supabase Realtime, Android GPS/sensor APIs, and CARTO / OpenStreetMap map tiles.", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("LeanTrack preferences are saved on this device.", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).clickable { onChecked(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LeanTrackColors.CrispWhite, fontSize = 16.sp)
            Text(subtitle, color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
