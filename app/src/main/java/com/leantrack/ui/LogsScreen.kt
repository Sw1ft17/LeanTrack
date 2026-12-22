package com.leantrack.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.AppLog
import com.leantrack.crew.CrewManager
import com.leantrack.ui.theme.LeanPrimaryButton
import com.leantrack.ui.theme.LeanSecondaryButton
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.ambientGlow
import com.leantrack.ui.theme.glass

@Composable
fun LogsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val allLogs by AppLog.entries.collectAsState()
    var crewOnly by remember { mutableStateOf(false) }

    val shown = remember(allLogs, crewOnly) {
        if (crewOnly) allLogs.filter { it.tag == "LeanTrackCrew" || it.tag == "Crash" }
        else allLogs
    }
    val listState = rememberLazyListState()
    LaunchedEffect(shown.size) {
        if (shown.isNotEmpty()) listState.scrollToItem(shown.lastIndex)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(LeanTrackColors.ScreenBackground)
            .ambientGlow()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                Modifier.clickable(onClick = onBack).padding(end = 18.dp),
                color = LeanTrackColors.CrispWhite,
                fontSize = 34.sp
            )
            Text("APP LOGS", color = LeanTrackColors.CrispWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${shown.size}", color = LeanTrackColors.UnitLabel, fontSize = 12.sp)
        }

        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp), 1.0f).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                AppLog.buildHeader(CrewManager.configSummary()),
                color = LeanTrackColors.UnitLabel,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChipPill("All", !crewOnly) { crewOnly = false }
            FilterChipPill("Crew", crewOnly) { crewOnly = true }
            Spacer(Modifier.weight(1f))
            Text(
                "${shown.size} lines",
                color = LeanTrackColors.UnitLabel,
                fontSize = 11.sp
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LeanSecondaryButton(
                onClick = {
                    AppLog.clear()
                    Toast.makeText(ctx, "Logs cleared", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f).height(44.dp)
            ) { Text("Clear", fontSize = 14.sp) }
            LeanPrimaryButton(
                onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val text = AppLog.dump(shown, CrewManager.configSummary())
                    cm?.setPrimaryClip(ClipData.newPlainText("LeanTrack logs", text))
                    Toast.makeText(ctx, "Copied ${shown.size} lines", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f).height(44.dp)
            ) { Text("Copy logs", fontSize = 14.sp) }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .glass(RoundedCornerShape(16.dp), 0.95f)
                .padding(12.dp)
        ) {
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No log entries yet.",
                        color = LeanTrackColors.UnitLabel,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(shown, key = { it.id }) { entry ->
                        val c = when (entry.level) {
                            "E" -> LeanTrackColors.HeatRed
                            "W" -> LeanTrackColors.SignalAmber
                            else -> LeanTrackColors.CrispWhite.copy(alpha = 0.88f)
                        }
                        Text(
                            entry.format(),
                            color = c,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(
                if (selected) LeanTrackColors.ApexOrangeRed.copy(alpha = 0.25f)
                else LeanTrackColors.AsphaltSlate
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) LeanTrackColors.ApexOrangeRed else LeanTrackColors.UnitLabel,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
