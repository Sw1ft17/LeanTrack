package com.leantrack

import com.leantrack.ui.GpsDot
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.crew.CrewConnectionStatus
import com.leantrack.crew.CrewManager
import com.leantrack.ride.RideConfig
import com.leantrack.ride.RidePoint
import com.leantrack.ride.RideRecorder
import com.leantrack.ride.RideStore
import com.leantrack.ui.CrewScreen
import com.leantrack.ui.LogsScreen
import com.leantrack.ui.FadingCompass
import com.leantrack.ui.HistoryScreen
import com.leantrack.ui.LiveFix
import com.leantrack.ui.LiveMap
import com.leantrack.ui.LiveMapState
import com.leantrack.ui.RideDetailScreen
import com.leantrack.ui.SettingsScreen
import com.leantrack.ui.drawLiveMap
import com.leantrack.ui.formatClock
import com.leantrack.ui.theme.GlassPanel
import com.leantrack.ui.theme.LeanPrimaryButton
import com.leantrack.ui.theme.LeanSecondaryButton
import com.leantrack.ui.theme.LeanTrackColorScheme
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.LocalGlassEnabled
import com.leantrack.ui.theme.LocalGlassTilt
import com.leantrack.ui.theme.animatedLeanColor
import com.leantrack.ui.theme.glass
import kotlinx.coroutines.delay
import kotlin.math.*

private sealed interface Screen {
    data object Dashboard : Screen
    data object History : Screen
    data object Settings : Screen
    data object Crew : Screen
    data object Logs : Screen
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
        RideStore.recoverParts(applicationContext, RideRecorder.activeId)
        AppLog.init(applicationContext)
        AppLog.i("LeanTrack", AppLog.buildHeader())
        CrewManager.init(applicationContext)
        if (savedInstanceState == null) askLocation.launch(permissionsToAsk())
        setContent {
            MaterialTheme(colorScheme = LeanTrackColorScheme) {
                LaunchedEffect(Unit) {
                    while (true) {
                        GpsStatus.refresh()
                        delay(1000)
                    }
                }
                Surface(color = LeanTrackColors.ScreenBackground, contentColor = LeanTrackColors.CrispWhite) {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            val dir = if (screenDepth(targetState) >= screenDepth(initialState)) 1 else -1
                            (fadeIn(tween(280, easing = FastOutSlowInEasing)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { dir * it / 10 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -dir * it / 10 })
                        },
                        label = "screen"
                    ) { s ->
                        CompositionLocalProvider(LocalGlassEnabled provides glassUiEnabled) {
                            when (s) {
                                Screen.Dashboard -> Dashboard()
                                Screen.History -> HistoryScreen(
                                    onBack = { screen = Screen.Dashboard },
                                    onOpen = { screen = Screen.Detail(it) }
                                )
                                Screen.Crew -> CrewScreen(onBack = { screen = Screen.Dashboard })
                                Screen.Logs -> LogsScreen(onBack = { screen = Screen.Settings })
                                Screen.Settings -> SettingsScreen(
                                    onBack = { screen = Screen.Dashboard },
                                    showLean = showLeanHud, onShowLean = { saveSetting("show_lean_hud", it); showLeanHud = it },
                                    showSpeed = showSpeedHud, onShowSpeed = { saveSetting("show_speed_hud", it); showSpeedHud = it },
                                    heatMap = heatMapEnabled, onHeatMap = { saveSetting("heat_map", it); heatMapEnabled = it },
                                    liveTrail = liveTrailEnabled, onLiveTrail = { saveSetting("live_trail", it); liveTrailEnabled = it; if (!it) livePoints.clear() },
                                    glassUi = glassUiEnabled, onGlassUi = { saveSetting("glass_ui", it); glassUiEnabled = it },
                                    onOpenLogs = { screen = Screen.Logs }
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
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return
        try {
            val recent = sequenceOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { it in locations.allProviders }
                .mapNotNull { provider -> runCatching { locations.getLastKnownLocation(provider) }.getOrNull() }
                .maxByOrNull { it.time }
            if (fix == null && recent != null) {
                fix = LiveFix(recent.latitude, recent.longitude, if (recent.hasBearing()) recent.bearing else lastBearing)
            }
            if (recent != null) {
                val f = fix ?: LiveFix(recent.latitude, recent.longitude, if (recent.hasBearing()) recent.bearing else lastBearing)
                val recentKmh = if (recent.hasSpeed() && recent.speed >= 0.8f) (recent.speed * 3.6f).roundToInt() else (kmh ?: 0)
                CrewManager.updateLocalLocation(f.lat, f.lon, f.bearing, recentKmh)
            }
            if (fine && LocationManager.GPS_PROVIDER in locations.allProviders) {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this)
            }
            if (LocationManager.NETWORK_PROVIDER in locations.allProviders) {
                locations.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2500L, 0f, this)
            }
        } catch (e: SecurityException) {
            AppLog.w("LeanTrack", "Location permission missing while starting updates", e)
        } catch (e: IllegalArgumentException) {
            AppLog.w("LeanTrack", "Location provider unavailable", e)
        }
    }

    private var autoArmed = true
    private var fastFixes = 0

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
        showLeanHud = appPrefs.getBoolean("show_lean_hud", true)
        showSpeedHud = appPrefs.getBoolean("show_speed_hud", true)
        heatMapEnabled = appPrefs.getBoolean("heat_map", true)
        liveTrailEnabled = appPrefs.getBoolean("live_trail", true)
        glassUiEnabled = appPrefs.getBoolean("glass_ui", true)
        for (type in intArrayOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE)) {
            sensors.getDefaultSensor(type)?.let {
                sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        startGps()
    }

    override fun onPause() {
        if (!RideRecorder.recording) {
            sensors.unregisterListener(this)
            locations.removeUpdates(this)
        }
        super.onPause()
    }

    override fun onDestroy() {
        sensors.unregisterListener(this)
        locations.removeUpdates(this)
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
        if (SystemClock.elapsedRealtime() - engine.speedAt > 3000) kmh = null
        if (degrees != null) {
            lean = degrees
            maxR = max(maxR, degrees)
            maxL = max(maxL, -degrees)
            RideRecorder.onLean(degrees)
            val f = fix
            CrewManager.updateLocalTelemetry(f?.lat, f?.lon, f?.bearing, kmh ?: 0, degrees)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onLocationChanged(location: Location) {
        GpsStatus.onFix(location)
        if (location.hasBearing() && location.speed > 1.5f) lastBearing = location.bearing
        fix = LiveFix(location.latitude, location.longitude, lastBearing)
        val locKmh = if (location.hasSpeed()) {
            if (location.speed < 0.8f) 0 else (location.speed * 3.6f).roundToInt()
        } else {
            kmh ?: 0
        }
        CrewManager.updateLocalLocation(location.latitude, location.longitude, lastBearing, locKmh)
        if (!location.hasSpeed()) return
        engine.speed = location.speed
        engine.speedAt = SystemClock.elapsedRealtime()
        kmh = if (location.speed < 0.8f) 0 else (location.speed * 3.6f).roundToInt()
        RideRecorder.onFix(applicationContext, location)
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
        val leanColor by animatedLeanColor(if (calibrated && !calibrating) lean else 0f)
        val trail = if (liveTrailEnabled) livePoints.toList() else emptyList()
        val crewState by CrewManager.state.collectAsState()
        val mapState = remember { LiveMapState() }
        var mapSize by remember { mutableStateOf(Size.Zero) }
        val backdrop: DrawScope.(Size) -> Unit = { sz -> drawLiveMap(ctx, sz, fix, kmh, trail, mapState, crewState.riders) }

        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val enter by animateFloatAsState(if (entered) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "enter")
        val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
            0.3f, 1f,
            infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "recDot"
        )
        val shownKmh by animateIntAsState(kmh ?: 0, tween(350, easing = FastOutSlowInEasing), label = "speed")
        val gaugeLean by animateFloatAsState(lean, spring(dampingRatio = 1f, stiffness = 1200f), label = "gaugeLean")
        val tickL by animateFloatAsState(maxL, tween(300, easing = FastOutSlowInEasing), label = "tickL")
        val tickR by animateFloatAsState(maxR, tween(300, easing = FastOutSlowInEasing), label = "tickR")

        val crewLive = crewState.status == CrewConnectionStatus.CONNECTED || crewState.status == CrewConnectionStatus.RECONNECTING
        val crewDotColor = when (crewState.status) {
            CrewConnectionStatus.CONNECTED -> LeanTrackColors.HeatGreen
            CrewConnectionStatus.RECONNECTING -> LeanTrackColors.SignalAmber
            else -> LeanTrackColors.TelemetryCyan
        }

        CompositionLocalProvider(LocalGlassTilt provides (lean / 45f).coerceIn(-1f, 1f)) {
            Box(
                Modifier.fillMaxSize().background(LeanTrackColors.ScreenBackground)
                    .onSizeChanged { mapSize = Size(it.width.toFloat(), it.height.toFloat()) }
            ) {
                LiveMap(fix, kmh, trail, mapState, Modifier.fillMaxSize(), crewState.riders)

                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // ---- Top bar: Status + Crew pill on left, clean icon cluster on right ----
                    Row(
                        Modifier.fillMaxWidth().graphicsLayer { alpha = enter },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPanel(Modifier.height(42.dp).animateContentSize(), CircleShape, backdrop, mapSize, 1.8f) {
                            Row(
                                Modifier.fillMaxHeight().padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                if (recording) {
                                    Box(Modifier.size(7.dp).background(LeanTrackColors.ApexOrangeRed.copy(alpha = pulse), CircleShape))
                                } else {
                                    GpsDot()
                                }
                                Text(
                                    if (recording) "REC ${formatClock(RideRecorder.elapsedMs(now))}"
                                    else when (GpsStatus.level) {
                                        GpsLevel.LOCKED -> "GPS ${GpsStatus.accuracyText()}".trim()
                                        GpsLevel.WEAK -> "GPS weak ${GpsStatus.accuracyText()}".trim()
                                        GpsLevel.SEARCHING -> "GPS searching"
                                    },
                                    color = if (recording) LeanTrackColors.ApexOrangeRed else LeanTrackColors.CrispWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Crew Up pill — always accessible from the top bar
                        Box(
                            Modifier
                                .height(42.dp)
                                .glass(CircleShape, 1.9f)
                                .clip(CircleShape)
                                .clickable { screen = Screen.Crew }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(7.dp).background(crewDotColor, CircleShape))
                                Text(
                                    if (crewLive) "${crewState.roomCode} · ${crewState.riders.size}" else "CREW",
                                    color = LeanTrackColors.CrispWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LeanSecondaryButton(
                                onClick = { screen = Screen.History },
                                modifier = Modifier.size(42.dp),
                                strength = 2.2f,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_history),
                                    contentDescription = "Rides",
                                    modifier = Modifier.size(20.dp).offset(y = 1.dp),
                                    colorFilter = ColorFilter.tint(LeanTrackColors.CrispWhite)
                                )
                            }
                            LeanSecondaryButton(
                                onClick = { screen = Screen.Settings },
                                modifier = Modifier.size(42.dp),
                                strength = 2.2f,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Settings",
                                    modifier = Modifier.size(20.dp),
                                    colorFilter = ColorFilter.tint(LeanTrackColors.CrispWhite)
                                )
                            }
                        }
                    }

                    // ---- Secondary map controls row: fading compass + recenter (only when needed) ----
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .graphicsLayer { alpha = enter },
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FadingCompass(
                                rotationDeg = mapState.rotationDeg,
                                visible = mapState.isRotated,
                                onResetNorth = { mapState.resetNorth() }
                            )
                            if (!mapState.following) {
                                LeanSecondaryButton(
                                    onClick = { mapState.recenter() },
                                    modifier = Modifier.size(44.dp),
                                    strength = 2.2f,
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_fit),
                                        contentDescription = "Recenter",
                                        modifier = Modifier.size(21.dp),
                                        colorFilter = ColorFilter.tint(LeanTrackColors.CrispWhite)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // ---- Unified Bottom Telemetry Deck (Speed + Lean + Controls in one clean card) ----
                    GlassPanel(
                        Modifier.fillMaxWidth().blockTouches()
                            .graphicsLayer { alpha = enter; translationY = (1f - enter) * 110.dp.toPx() },
                        RoundedCornerShape(26.dp), backdrop, mapSize, 1.85f
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (showLeanHud) {
                                // Lean gauge arc with center angle readout
                                Box(Modifier.fillMaxWidth().aspectRatio(2.35f), contentAlignment = Alignment.BottomCenter) {
                                    Canvas(Modifier.matchParentSize()) {
                                        val w = 13.dp.toPx()
                                        val radius = min(size.width / 2f, size.height) - w
                                        val c = Offset(size.width / 2f, size.height - w * 0.7f)
                                        val topLeft = c - Offset(radius, radius)
                                        val box = Size(radius * 2f, radius * 2f)
                                        val style = Stroke(w, cap = StrokeCap.Round)
                                        drawArc(LeanTrackColors.GaugeTrack, 180f, 180f, false, topLeft, box, style = style)
                                        drawArc(Color.White.copy(alpha = 0.20f), 180f, 180f, false, topLeft, box, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                                        drawArc(leanColor, 270f, gaugeLean.coerceIn(-60f, 60f) * 1.5f, false, topLeft, box, style = style)
                                        for (mark in floatArrayOf(-tickL, tickR)) {
                                            val a = (270f + mark.coerceIn(-60f, 60f) * 1.5f) * PI.toFloat() / 180f
                                            val dir = Offset(cos(a), sin(a))
                                            drawLine(LeanTrackColors.GaugeTicks, c + dir * (radius - w * 0.9f), c + dir * (radius + w * 0.9f), 3.5.dp.toPx(), cap = StrokeCap.Round)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${abs(lean).roundToInt()}°",
                                            color = LeanTrackColors.LeanReadout,
                                            fontSize = 56.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            when {
                                                calibrating && calibrationSeconds > 0 -> "HOLD LEVEL • ${calibrationSeconds}s"
                                                calibrating -> "CALIBRATING…"
                                                !calibrated -> "TAP CALIBRATE"
                                                abs(lean) < 2f -> "UPRIGHT"
                                                lean > 0f -> "RIGHT"
                                                else -> "LEFT"
                                            },
                                            color = leanColor,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                }

                                // 3-column symmetric telemetry strip: MAX L | SPEED | MAX R
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(LeanTrackColors.ScreenBackground.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TelemetryCell(
                                        label = "MAX LEFT",
                                        value = "${maxL.roundToInt()}°",
                                        modifier = Modifier.weight(1f),
                                        align = Alignment.Start
                                    )
                                    if (showSpeedHud) {
                                        Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.12f)))
                                        TelemetryCell(
                                            label = "SPEED",
                                            value = if (kmh == null) "--" else "$shownKmh",
                                            unit = "km/h",
                                            emphasize = true,
                                            modifier = Modifier.weight(1.25f),
                                            align = Alignment.CenterHorizontally
                                        )
                                        Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.12f)))
                                    }
                                    TelemetryCell(
                                        label = "MAX RIGHT",
                                        value = "${maxR.roundToInt()}°",
                                        modifier = Modifier.weight(1f),
                                        align = Alignment.End
                                    )
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LeanSecondaryButton(
                                        onClick = { maxL = 0f; maxR = 0f; engine.calibrate(); calibrating = true; calibrationSeconds = 5 },
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) { Text("Calibrate", fontSize = 14.sp) }
                                    LeanSecondaryButton(
                                        onClick = { maxL = 0f; maxR = 0f },
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) { Text("Reset max", fontSize = 14.sp) }
                                }
                            } else if (showSpeedHud) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        if (kmh == null) "--" else shownKmh.toString(),
                                        color = LeanTrackColors.SpeedReadout,
                                        fontSize = 60.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "km/h",
                                        color = LeanTrackColors.UnitLabel,
                                        fontSize = 16.sp,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                }
                            }

                            LeanPrimaryButton(
                                onClick = { toggleRide() },
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) { Crossfade(recording, label = "ride") { r -> Text(if (r) "Stop ride" else "Start ride") } }
                        }
                    }

                    Text(
                        "LeanTrack v${BuildConfig.VERSION_NAME}",
                        color = LeanTrackColors.UnitLabel.copy(alpha = 0.55f),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    emphasize: Boolean = false,
    align: Alignment.Horizontal = Alignment.CenterHorizontally
) {
    Column(modifier, horizontalAlignment = align) {
        Text(label, color = LeanTrackColors.StatLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = LeanTrackColors.StatValue,
                fontSize = if (emphasize) 28.sp else 21.sp,
                fontWeight = if (emphasize) FontWeight.Black else FontWeight.Bold
            )
            if (unit != null) {
                Spacer(Modifier.width(3.dp))
                Text(unit, color = LeanTrackColors.UnitLabel, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
    }
}

/** Stops map gestures from passing through a panel to the map underneath. */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/** How deep a screen is: deeper screens slide in from the right, shallower ones from the left. */
private fun screenDepth(s: Screen): Int = when (s) {
    Screen.Dashboard -> 0
    Screen.History, Screen.Crew, Screen.Settings -> 1
    else -> 2
}
