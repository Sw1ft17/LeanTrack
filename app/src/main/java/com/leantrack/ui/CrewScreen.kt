package com.leantrack.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.AppLog
import com.leantrack.crew.CrewConnectionStatus
import com.leantrack.crew.CrewManager
import com.leantrack.crew.CrewRider
import com.leantrack.ui.theme.LeanPrimaryButton
import com.leantrack.ui.theme.LeanSecondaryButton
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.ambientGlow
import com.leantrack.ui.theme.glass
import com.leantrack.ui.theme.leanColorFor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private fun generateRoomCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
}

@Composable
fun CrewScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val ui by CrewManager.state.collectAsState()
    val logLines by AppLog.lines.collectAsState()
    var name by remember(ui.riderName) { mutableStateOf(ui.riderName) }
    var room by remember(ui.roomCode) { mutableStateOf(ui.roomCode) }
    var showLog by remember { mutableStateOf(false) }

    val connected = ui.status == CrewConnectionStatus.CONNECTED || ui.status == CrewConnectionStatus.RECONNECTING
    val busy = ui.status == CrewConnectionStatus.CONNECTING

    val statusColor = when (ui.status) {
        CrewConnectionStatus.CONNECTED -> LeanTrackColors.HeatGreen
        CrewConnectionStatus.CONNECTING, CrewConnectionStatus.RECONNECTING -> LeanTrackColors.SignalAmber
        CrewConnectionStatus.ERROR -> LeanTrackColors.HeatRed
        CrewConnectionStatus.NOT_CONFIGURED -> LeanTrackColors.MutedSteel
        CrewConnectionStatus.IDLE -> LeanTrackColors.TelemetryCyan
    }

    val messageColor = when (ui.status) {
        CrewConnectionStatus.ERROR -> LeanTrackColors.HeatRed
        CrewConnectionStatus.CONNECTING, CrewConnectionStatus.RECONNECTING -> LeanTrackColors.SignalAmber
        else -> LeanTrackColors.UnitLabel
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
            Text("CREW UP", color = LeanTrackColors.CrispWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.glass(CircleShape, 1.0f).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(8.dp).background(statusColor, CircleShape))
                Text(
                    when (ui.status) {
                        CrewConnectionStatus.CONNECTED -> "LIVE"
                        CrewConnectionStatus.CONNECTING -> "JOINING"
                        CrewConnectionStatus.RECONNECTING -> "RETRY"
                        CrewConnectionStatus.ERROR -> "ERROR"
                        CrewConnectionStatus.NOT_CONFIGURED -> "SOLO"
                        CrewConnectionStatus.IDLE -> "OFFLINE"
                    },
                    color = LeanTrackColors.CrispWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), 1.0f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("SHARED ROOM", color = LeanTrackColors.ApexOrangeRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                if (connected) "Share code ${ui.roomCode} with your crew — anyone who joins appears live on the map."
                else ui.statusMessage,
                color = messageColor,
                fontSize = 12.sp
            )

            // Separate GPS status so riders can tell satellite lock apart from room connection.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(
                            if (ui.hasLocalGps) LeanTrackColors.HeatGreen else LeanTrackColors.SignalAmber,
                            CircleShape
                        )
                )
                Text(
                    if (ui.hasLocalGps) "GPS: Live fix ready"
                    else "GPS: Waiting for lock (joining won't wait · enable Precise Location or step outdoors)",
                    color = if (ui.hasLocalGps) LeanTrackColors.HeatGreen else LeanTrackColors.UnitLabel,
                    fontSize = 11.sp
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rider name") },
                singleLine = true,
                enabled = !connected && !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LeanTrackColors.ApexOrangeRed,
                    unfocusedBorderColor = LeanTrackColors.MutedSteel.copy(alpha = 0.5f),
                    focusedTextColor = LeanTrackColors.CrispWhite,
                    unfocusedTextColor = LeanTrackColors.CrispWhite,
                    focusedLabelColor = LeanTrackColors.ApexOrangeRed,
                    unfocusedLabelColor = LeanTrackColors.MutedSteel
                )
            )
            OutlinedTextField(
                value = room,
                onValueChange = { room = it.uppercase() },
                label = { Text("Crew room code") },
                placeholder = { Text("e.g. DAVAO-17") },
                singleLine = true,
                enabled = !connected && !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LeanTrackColors.ApexOrangeRed,
                    unfocusedBorderColor = LeanTrackColors.MutedSteel.copy(alpha = 0.5f),
                    focusedTextColor = LeanTrackColors.CrispWhite,
                    unfocusedTextColor = LeanTrackColors.CrispWhite,
                    focusedLabelColor = LeanTrackColors.ApexOrangeRed,
                    unfocusedLabelColor = LeanTrackColors.MutedSteel
                )
            )

            if (connected) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LeanSecondaryButton(
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Crew room code", ui.roomCode))
                            Toast.makeText(ctx, "Copied ${ui.roomCode}", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) { Text("Copy code", fontSize = 14.sp) }
                    LeanSecondaryButton(
                        onClick = { CrewManager.leaveRoom() },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) { Text("Leave crew", fontSize = 14.sp) }
                }
            } else if (busy) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LeanSecondaryButton(
                        onClick = { CrewManager.leaveRoom("Join cancelled") },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Cancel joining", fontSize = 14.sp) }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LeanSecondaryButton(
                        onClick = {
                            val code = generateRoomCode()
                            room = code
                            CrewManager.joinRoom(ctx, name, code, isHost = true)
                        },
                        enabled = ui.configured,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Host new", fontSize = 14.sp) }
                    LeanPrimaryButton(
                        onClick = { CrewManager.joinRoom(ctx, name, room, isHost = false) },
                        enabled = ui.configured && room.isNotBlank(),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Join room", fontSize = 14.sp) }
                }
            }
        }

        Text(
            "CONNECTED RIDERS (${ui.riders.size})",
            color = LeanTrackColors.ApexOrangeRed,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        if (ui.riders.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (ui.configured) "Tap Host new to create a room code, or enter a buddy's code and tap Join room."
                    else "Add SUPABASE_URL and SUPABASE_KEY GitHub Actions secrets to enable Crew Up.",
                    color = LeanTrackColors.UnitLabel,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ui.riders, key = { it.riderId }) { rider ->
                    CrewRiderRow(rider)
                }
            }
        }

        // Collapsible on-device diagnostics panel for handshake/timeout inspection.
        Column(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(14.dp), 0.9f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { showLog = !showLog },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (showLog) "DIAGNOSTICS (${logLines.size}) ▾" else "DIAGNOSTICS (${logLines.size}) ▸",
                    color = LeanTrackColors.MutedSteel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                if (showLog) {
                    Text(
                        "Copy",
                        Modifier
                            .clickable {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("LeanTrack Crew Log", AppLog.dump(headerExtra = CrewManager.configSummary())))
                                Toast.makeText(ctx, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 8.dp),
                        color = LeanTrackColors.TelemetryCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Clear",
                        Modifier
                            .clickable { AppLog.clear() }
                            .padding(start = 4.dp),
                        color = LeanTrackColors.MutedSteel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text("Tap to inspect", color = LeanTrackColors.UnitLabel, fontSize = 11.sp)
                }
            }
            if (showLog) {
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp, max = 160.dp)
                        .background(LeanTrackColors.ScreenBackground.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                ) {
                    Text(
                        if (logLines.isEmpty()) "No events logged yet." else logLines.joinToString("\n"),
                        color = LeanTrackColors.CrispWhite,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CrewRiderRow(rider: CrewRider) {
    val leanColor = leanColorFor(rider.leanDeg)
    val side = when {
        abs(rider.leanDeg) < 2f -> "UPRIGHT"
        rider.leanDeg > 0f -> "R"
        else -> "L"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(16.dp), 0.9f)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(if (rider.isSelf) LeanTrackColors.TelemetryCyan else leanColor, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (rider.isSelf) "${rider.name} (You)" else rider.name,
                color = LeanTrackColors.CrispWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                when {
                    rider.lat != null && rider.lon != null -> "GPS live"
                    rider.isSelf -> "Waiting for GPS… (move outdoors / Precise)"
                    else -> "Waiting for GPS…"
                },
                color = if (rider.lat != null && rider.lon != null) LeanTrackColors.HeatGreen else LeanTrackColors.UnitLabel,
                fontSize = 12.sp
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${rider.speedKmh} km/h", color = LeanTrackColors.CrispWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("${abs(rider.leanDeg).roundToInt()}° $side", color = leanColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
