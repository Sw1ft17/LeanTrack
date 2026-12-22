package com.leantrack

import com.leantrack.ui.theme.LocalGlassTilt
import com.leantrack.ui.theme.GlassPanel
import com.leantrack.ui.drawLiveMap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.leantrack.ui.LiveMapState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import com.leantrack.ui.theme.glass
import com.leantrack.ui.LiveMap
import com.leantrack.ui.LiveFix
import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.ride.RideConfig
import com.leantrack.ui.theme.ambientGlow
import com.leantrack.ride.RideRecorder
import com.leantrack.ride.RideStore
import com.leantrack.ui.HistoryScreen
import com.leantrack.ui.RideDetailScreen
import com.leantrack.ui.SettingsScreen
import com.leantrack.ui.theme.LocalGlassEnabled
import com.leantrack.ride.RidePoint
import com.leantrack.ui.formatClock
import com.leantrack.ui.theme.LeanPrimaryButton
import com.leantrack.ui.theme.LeanSecondaryButton
import com.leantrack.ui.theme.LeanTrackColorScheme
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.animatedLeanColor
import kotlinx.coroutines.delay
import kotlin.math.*

private sealed interface Screen {
    data object Dashboard : Screen
    data object History : Screen
    data object Settings : Screen
    data class Detail(val id: Long) : Screen
}

class MainActivity : ComponentActivity(), SensorEventListener, LocationListener {
    private lateinit var engine: LeanEngine
    private lateinit var sensors: SensorManager
    private lateinit var locations: LocationManager
    private var lean by mutableFloatStateOf(0f)
    private var maxL by mutableFloatStateOf(0f)
    private var maxR by mutableFloatStateOf(0f)
    private var kmh by mutableStateOf<Int?>(null)
    private var fix by mutableStateOf<LiveFix?>(null)
    private var lastBearing: Float? = null
    private var calibrating by mutableStateOf(false)
    private var calibrationSeconds by mutableIntStateOf(0)
    private var calibrated by mutableStateOf(false)
    private var screen by mutableStateOf<Screen>(Screen.Dashboard)
    private val appPrefs by lazy { getSharedPreferences("leantrack_settings", MODE_PRIVATE) }
    private var showLeanHud by mutableStateOf(true)
    private var showSpeedHud by mutableStateOf(true)
    private var heatMapEnabled by mutableStateOf(true)
    private var liveTrailEnabled by mutableStateOf(true)
    private var glassUiEnabled by mutableStateOf(true)
    private val livePoints = mutableListOf<RidePoint>()
    private var lastMovingAt = SystemClock.elapsedRealtime()
    private var lastTrailSampleAt = 0L
    private val askLocation =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startGps() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        engine = LeanEngine(getSharedPreferences("lean", MODE_PRIVATE))
        calibrated = engine.calibrated
        showLeanHud = appPrefs.getBoolean("show_lean_hud", true)
        showSpeedHud = appPrefs.getBoolean("show_speed_hud", true)
        heatMapEnabled = appPrefs.getBoolean("heat_map", true)
        liveTrailEnabled = appPrefs.getBoolean("live_trail", true)
        glassUiEnabled = appPrefs.getBoolean("glass_ui", true)
        sensors = getSystemService(SensorManager::class.java)
        locations = getSystemService(LocationManager::class.java)
        // A ride that was cut off by a crash or a killed app becomes a saved ride.
        RideStore.recoverParts(applicationContext, RideRecorder.activeId)
        if (savedInstanceState == null) askLocation.launch(permissionsToAsk())
        setContent {
            MaterialTheme(colorScheme = LeanTrackColorScheme) {
                Surface(color = LeanTrackColors.ScreenBackground, contentColor = LeanTrackColors.CrispWhite) {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.97f)) togetherWith fadeOut(tween(160)) },
                        label = "screen"
                    ) { s ->
                    CompositionLocalProvider(LocalGlassEnabled provides glassUiEnabled) {
                        when (s) {
                            Screen.Dashboard -> Dashboard()
                            Screen.History -> HistoryScreen(
                                onBack = { screen = Screen.Dashboard },
                                onOpen = { screen = Screen.Detail(it) }
                            )
                            Screen.Settings -> SettingsScreen(
                                onBack = { screen = Screen.Dashboard },
                                showLean = showLeanHud, onShowLean = { saveSetting("show_lean_hud", it); showLeanHud = it },
                                showSpeed = showSpeedHud, onShowSpeed = { saveSetting("show_speed_hud", it); showSpeedHud = it },
                                heatMap = heatMapEnabled, onHeatMap = { saveSetting("heat_map", it); heatMapEnabled = it },
                                liveTrail = liveTrailEnabled, onLiveTrail = { saveSetting("live_trail", it); liveTrailEnabled = it; if (!it) livePoints.clear() },
                                glassUi = glassUiEnabled, onGlassUi = { saveSetting("glass_ui", it); glassUiEnabled = it }
                            )
                            is Screen.Detail -> RideDetailScreen(
                                id = s.id,
                                onBack = { screen = Screen.History },
                                onDeleted = { screen = Screen.History },
                                heatMapEnabled = heatMapEnabled
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    private fun saveSetting(key: String, value: Boolean) { appPrefs.edit().putBoolean(key, value).apply() }

    private fun permissionsToAsk(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        return list.toTypedArray()
    }

    private fun startGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
            LocationManager.GPS_PROVIDER in locations.allProviders
        ) locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, this)
    }

    private var autoArmed = true
    private var fastFixes = 0

    /** Starts recording by itself once the bike is clearly moving. */
    private fun autoStartCheck(location: Location) {
        val now = location.speed * 3.6f
        if (now < RideConfig.AUTO_REARM_KMH) autoArmed = true
        if (RideRecorder.recording || !autoArmed) {
            fastFixes = 0
            return
        }
        val good = !location.hasAccuracy() || location.accuracy <= RideConfig.AUTO_START_MAX_ACCURACY_M
        fastFixes = if (good && now > RideConfig.AUTO_START_KMH) fastFixes + 1 else 0
        if (fastFixes >= RideConfig.AUTO_START_FIXES) {
            fastFixes = 0
            RideRecorder.start(applicationContext)
            Toast.makeText(this, "Ride started automatically", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleRide() {
        if (RideRecorder.recording) {
            autoArmed = false
            val saved = RideRecorder.stop(applicationContext)
            if (saved != null) {
                screen = Screen.Detail(saved.id)
            } else {
                Toast.makeText(this, "Ride too short to save", Toast.LENGTH_SHORT).show()
            }
        } else if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            askLocation.launch(permissionsToAsk())
        } else {
            RideRecorder.start(applicationContext)
        }
    }

    override fun onResume() {
        super.onResume()
        for (type in intArrayOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE)) {
            sensors.getDefaultSensor(type)?.let {
                sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        startGps()
    }

    override fun onPause() {
        // While recording, keep listening in the background so a ride survives the screen turning off.
        if (!RideRecorder.recording) {
            sensors.unregisterListener(this)
            locations.removeUpdates(this)
        }
        super.onPause()
    }

    override fun onDestroy() {
        sensors.unregisterListener(this)
        locations.removeUpdates(this)
        // Leaving for good (swiped away or reclaimed by the system) ends the ride and saves it.
        if (!isChangingConfigurations && RideRecorder.recording) RideRecorder.stop(applicationContext)
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            engine.onAccel(event.values)
            return
        }
        val degrees = engine.onGyro(event.values, event.timestamp)
        calibrating = engine.calibrating
        calibrationSeconds = engine.calibrationSecondsRemaining
        calibrated = engine.calibrated
        showLeanHud = appPrefs.getBoolean("show_lean_hud", true)
        showSpeedHud = appPrefs.getBoolean("show_speed_hud", true)
        heatMapEnabled = appPrefs.getBoolean("heat_map", true)
        liveTrailEnabled = appPrefs.getBoolean("live_trail", true)
        glassUiEnabled = appPrefs.getBoolean("glass_ui", true)
        if (SystemClock.elapsedRealtime() - engine.speedAt > 3000) kmh = null
        if (degrees != null) {
            lean = degrees
            maxR = max(maxR, degrees)
            maxL = max(maxL, -degrees)
            RideRecorder.onLean(degrees)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onLocationChanged(location: Location) {
        if (location.hasBearing() && location.speed > 1.5f) lastBearing = location.bearing
        fix = LiveFix(location.latitude, location.longitude, lastBearing)
        if (!location.hasSpeed()) return
        engine.speed = location.speed
        engine.speedAt = SystemClock.elapsedRealtime()
        kmh = if (location.speed < 0.8f) 0 else (location.speed * 3.6f).roundToInt()
        RideRecorder.onFix(location)
        val now = SystemClock.elapsedRealtime()
        if (liveTrailEnabled) {
            val speedNow = location.speed * 3.6f
            if (speedNow >= 4f) lastMovingAt = now
            if (now - lastMovingAt >= 180_000L) livePoints.clear()
            if (speedNow >= 4f && now - lastTrailSampleAt >= 2500L) {
                livePoints.add(RidePoint(now, location.latitude, location.longitude, speedNow, lean))
                if (livePoints.size > 400) livePoints.removeAt(0)
                lastTrailSampleAt = now
            }
        } else livePoints.clear()
        autoStartCheck(location)
    }

    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    @Composable
    private fun Dashboard() {
        val ctx = LocalContext.current
        val recording = RideRecorder.recording
        var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(recording) {
            while (recording) {
                now = SystemClock.elapsedRealtime()
                delay(500)
            }
        }
        // Indicator color follows the size of the lean. Stays cyan until calibrated.
        val leanColor by animatedLeanColor(if (calibrated && !calibrating) lean else 0f)
        val trail = if (liveTrailEnabled) livePoints.toList() else emptyList()
        val mapState = remember { LiveMapState() }
        var mapSize by remember { mutableStateOf(Size.Zero) }
        val backdrop: DrawScope.(Size) -> Unit = { sz -> drawLiveMap(ctx, sz, fix, kmh, trail, mapState) }

        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val enter by animateFloatAsState(if (entered) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "enter")
        val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
            0.3f, 1f,
            infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "recDot"
        )
        val shownKmh by animateIntAsState(kmh ?: 0, tween(350, easing = FastOutSlowInEasing), label = "speed")

        CompositionLocalProvider(LocalGlassTilt provides (lean / 45f).coerceIn(-1f, 1f)) {
            Box(
                Modifier.fillMaxSize().background(LeanTrackColors.ScreenBackground)
                    .onSizeChanged { mapSize = Size(it.width.toFloat(), it.height.toFloat()) }
            ) {
                LiveMap(fix, kmh, trail, mapState, Modifier.fillMaxSize())
                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = enter }, verticalAlignment = Alignment.CenterVertically) {
                        GlassPanel(Modifier.blockTouches(), CircleShape, backdrop, mapSize, 1.6f) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (recording) {
                                    Text("●", color = LeanTrackColors.ApexOrangeRed.copy(alpha = pulse), fontSize = 15.sp)
                                    Text(
                                        "  REC  ${formatClock(RideRecorder.elapsedMs(now))}",
                                        color = LeanTrackColors.ApexOrangeRed, fontSize = 15.sp, fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Text(
                                        if (kmh == null) "Waiting for GPS" else "GPS locked",
                                        color = LeanTrackColors.UnitLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (!mapState.following) {
                            LeanSecondaryButton(onClick = { mapState.recenter() }, modifier = Modifier.height(42.dp), strength = 2.2f) { Text("FIT") }
                            Spacer(Modifier.width(8.dp))
                        }
                        LeanSecondaryButton(
                            onClick = { screen = Screen.Settings },
                            modifier = Modifier.height(42.dp), strength = 2.2f
                        ) { Text("Settings") }
                        Spacer(Modifier.width(8.dp))
                        LeanSecondaryButton(
                            onClick = { screen = Screen.History },
                            modifier = Modifier.height(42.dp), strength = 2.2f
                        ) { Text("History") }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (showSpeedHud) GlassPanel(
                        Modifier.blockTouches().graphicsLayer { alpha = enter },
                        RoundedCornerShape(24.dp), backdrop, mapSize, 1.6f
                    ) {
                        Column(Modifier.padding(horizontal = 28.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (kmh == null) "--" else shownKmh.toString(),
                                color = LeanTrackColors.SpeedReadout, fontSize = 72.sp, fontWeight = FontWeight.Bold
                            )
                            Text("km/h", color = LeanTrackColors.UnitLabel)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    GlassPanel(
                        Modifier.fillMaxWidth().blockTouches()
                            .graphicsLayer { alpha = enter; translationY = (1f - enter) * 120.dp.toPx() },
                        RoundedCornerShape(28.dp), backdrop, mapSize, 1.8f
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (showLeanHud) {
                            Box(Modifier.fillMaxWidth().aspectRatio(2.2f), contentAlignment = Alignment.BottomCenter) {
                                Canvas(Modifier.matchParentSize()) {
                                    val w = 14.dp.toPx()
                                    val radius = min(size.width / 2, size.height) - w
                                    val c = Offset(size.width / 2, size.height - w)
                                    val topLeft = c - Offset(radius, radius)
                                    val box = Size(radius * 2, radius * 2)
                                    val style = Stroke(w, cap = StrokeCap.Round)
                                    drawArc(LeanTrackColors.GaugeTrack, 180f, 180f, false, topLeft, box, style = style)
                                    drawArc(Color.White.copy(alpha = 0.24f), 180f, 180f, false, topLeft, box, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                    drawArc(leanColor, 270f, lean.coerceIn(-60f, 60f) * 1.5f, false, topLeft, box, style = style)
                                    for (mark in floatArrayOf(-maxL, maxR)) {
                                        val a = (270f + mark.coerceIn(-60f, 60f) * 1.5f) * PI.toFloat() / 180f
                                        val dir = Offset(cos(a), sin(a))
                                        drawLine(LeanTrackColors.GaugeTicks, c + dir * (radius - w), c + dir * (radius + w), 4.dp.toPx())
                                    }
                                }
                                Text(
                                    "${abs(lean).roundToInt()}°",
                                    color = LeanTrackColors.LeanReadout, fontSize = 64.sp, fontWeight = FontWeight.Black
                                )
                            }
                            Text(
                                when {
                                    calibrating && calibrationSeconds > 0 -> "POSITION PHONE • ${calibrationSeconds}s"
                                    calibrating -> "HOLD STILL…"
                                    !calibrated -> "TAP CALIBRATE"
                                    abs(lean) < 2f -> "UPRIGHT"
                                    lean > 0f -> "RIGHT"
                                    else -> "LEFT"
                                },
                                color = leanColor, fontSize = 20.sp, fontWeight = FontWeight.Bold
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StatReadout("MAX L", maxL.roundToInt())
                                StatReadout("MAX R", maxR.roundToInt())
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LeanSecondaryButton(
                                    onClick = { maxL = 0f; maxR = 0f; engine.calibrate(); calibrating = true; calibrationSeconds = 5 },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Calibrate") }
                                LeanSecondaryButton(
                                    onClick = { maxL = 0f; maxR = 0f },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Reset max") }
                            }
                            }
                            LeanPrimaryButton(
                                onClick = { toggleRide() },
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) { Crossfade(recording, label = "ride") { r -> Text(if (r) "Stop ride" else "Start ride") } }
                        }
                    }
                    Text(
                        "LeanTrack v${BuildConfig.VERSION_NAME}",
                        color = LeanTrackColors.UnitLabel.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

/** "MAX L  12°": label in Muted Steel, number in Crisp White. */
@Composable
private fun StatReadout(label: String, degrees: Int) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = LeanTrackColors.StatLabel)) { append("$label  ") }
            withStyle(SpanStyle(color = LeanTrackColors.StatValue)) { append("$degrees°") }
        },
        fontSize = 22.sp
    )
}

/** Stops map gestures from passing through a panel to the map underneath. */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }
