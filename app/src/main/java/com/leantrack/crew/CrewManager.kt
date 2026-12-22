package com.leantrack.crew

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.leantrack.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.util.Locale
import java.util.UUID

/**
 * Optional Crew Up multiplayer manager backed by Supabase Realtime (anonymous auth,
 * broadcast telemetry, and presence). Never crashes when SUPABASE_URL / SUPABASE_KEY are unset.
 */
object CrewManager {
    private const val TAG = "LeanTrackCrew"
    private const val PREFS_NAME = "leantrack_crew"
    private const val KEY_RIDER_ID = "rider_id"
    private const val KEY_RIDER_NAME = "rider_name"
    private const val KEY_ROOM_CODE = "room_code"
    private const val EVENT_TELEMETRY = "telemetry"
    private const val MIN_BROADCAST_INTERVAL_MS = 250L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val supabaseUrl: String get() = BuildConfig.SUPABASE_URL.trim()
    private val supabaseKey: String get() = BuildConfig.SUPABASE_KEY.trim()
    val isConfigured: Boolean get() = supabaseUrl.isNotBlank() && supabaseKey.isNotBlank()

    private var client: SupabaseClient? = null
    private var activeChannel: RealtimeChannel? = null
    private var jobs: MutableList<Job> = mutableListOf()

    private var riderId: String = ""
    private var lastBroadcastAt: Long = 0L
    private val riderMap = LinkedHashMap<String, CrewRider>()

    private val _state = MutableStateFlow(
        CrewUiState(
            configured = isConfigured,
            status = if (isConfigured) CrewConnectionStatus.IDLE else CrewConnectionStatus.NOT_CONFIGURED,
            statusMessage = if (isConfigured) {
                "Enter a room code to ride together"
            } else {
                "Supabase keys not set in build secrets (SUPABASE_URL / SUPABASE_KEY). Solo telemetry works normally."
            }
        )
    )
    val state: StateFlow<CrewUiState> = _state.asStateFlow()

    fun init(ctx: Context) {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (riderId.isBlank()) {
            riderId = prefs.getString(KEY_RIDER_ID, null)?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_RIDER_ID, it).apply() }
        }
        val savedName = prefs.getString(KEY_RIDER_NAME, "Rider").orEmpty().ifBlank { "Rider" }
        val savedRoom = prefs.getString(KEY_ROOM_CODE, "").orEmpty()
        _state.update {
            it.copy(
                configured = isConfigured,
                riderName = savedName,
                roomCode = savedRoom,
                status = if (isConfigured) it.status else CrewConnectionStatus.NOT_CONFIGURED
            )
        }
    }

    fun updateProfile(ctx: Context, name: String, roomCode: String) {
        val cleanName = name.trim().take(24).ifBlank { "Rider" }
        val cleanRoom = normalizeRoom(roomCode)
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RIDER_NAME, cleanName)
            .putString(KEY_ROOM_CODE, cleanRoom)
            .apply()
        _state.update { it.copy(riderName = cleanName, roomCode = cleanRoom) }
    }

    private fun normalizeRoom(raw: String): String =
        raw.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_-]"), "").take(20)

    private fun ensureClient(): SupabaseClient {
        client?.let { return it }
        return createSupabaseClient(
            supabaseUrl = supabaseUrl,
            supabaseKey = supabaseKey
        ) {
            install(Auth)
            install(Realtime)
        }.also { client = it }
    }

    fun joinRoom(ctx: Context, riderName: String, roomCode: String) {
        init(ctx)
        updateProfile(ctx, riderName, roomCode)
        val room = normalizeRoom(roomCode)
        val name = riderName.trim().take(24).ifBlank { "Rider" }

        if (!isConfigured) {
            _state.update {
                it.copy(
                    status = CrewConnectionStatus.NOT_CONFIGURED,
                    statusMessage = "Missing SUPABASE_URL / SUPABASE_KEY build secrets. Solo mode unaffected."
                )
            }
            return
        }
        if (room.isBlank()) {
            _state.update {
                it.copy(
                    status = CrewConnectionStatus.ERROR,
                    statusMessage = "Enter a room code (letters, numbers, - or _)."
                )
            }
            return
        }

        scope.launch {
            leaveInternal(updateStatus = false)
            _state.update {
                it.copy(
                    status = CrewConnectionStatus.CONNECTING,
                    roomCode = room,
                    riderName = name,
                    statusMessage = "Joining crew $room…"
                )
            }
            try {
                val sb = ensureClient()
                // Anonymous sign-in lets riders join without creating accounts.
                if (sb.auth.currentSessionOrNull() == null) {
                    runCatching { sb.auth.signInAnonymously() }
                        .onFailure { Log.w(TAG, "Anonymous auth failed (continuing with public channel): ${it.message}") }
                }

                val channel = sb.channel("crew:$room")
                activeChannel = channel

                synchronized(riderMap) {
                    riderMap.clear()
                    riderMap[riderId] = CrewRider(
                        riderId = riderId,
                        name = name,
                        isSelf = true,
                        lastSeenMs = System.currentTimeMillis()
                    )
                }
                publishRiders()

                // Listen for presence joins/leaves.
                val presenceJob = launch {
                    channel.presenceChangeFlow().collect { action ->
                        synchronized(riderMap) {
                            action.joins.values.forEach { presence ->
                                runCatching {
                                    json.decodeFromString(CrewPresenceState.serializer(), presence.state.toString())
                                }.getOrNull()?.let { p ->
                                    val existing = riderMap[p.riderId]
                                    riderMap[p.riderId] = existing?.copy(
                                        name = p.name,
                                        lastSeenMs = System.currentTimeMillis()
                                    ) ?: CrewRider(
                                        riderId = p.riderId,
                                        name = p.name,
                                        isSelf = p.riderId == riderId,
                                        lastSeenMs = System.currentTimeMillis()
                                    )
                                }
                            }
                            action.leaves.values.forEach { presence ->
                                runCatching {
                                    json.decodeFromString(CrewPresenceState.serializer(), presence.state.toString())
                                }.getOrNull()?.let { p ->
                                    if (p.riderId != riderId) riderMap.remove(p.riderId)
                                }
                            }
                        }
                        publishRiders()
                    }
                }
                jobs.add(presenceJob)

                // Listen for live telemetry broadcasts.
                val broadcastJob = launch {
                    channel.broadcastFlow<CrewTelemetryPacket>(event = EVENT_TELEMETRY).collect { packet ->
                        synchronized(riderMap) {
                            riderMap[packet.riderId] = CrewRider(
                                riderId = packet.riderId,
                                name = packet.name,
                                lat = packet.lat,
                                lon = packet.lon,
                                bearing = packet.bearing,
                                speedKmh = packet.speedKmh,
                                leanDeg = packet.leanDeg,
                                lastSeenMs = System.currentTimeMillis(),
                                isSelf = packet.riderId == riderId
                            )
                        }
                        publishRiders()
                    }
                }
                jobs.add(broadcastJob)

                channel.subscribe(blockUntilSubscribed = true)
                channel.track(
                    json.encodeToJsonElement(
                        CrewPresenceState.serializer(),
                        CrewPresenceState(
                            riderId = riderId,
                            name = name,
                            joinedAtMs = System.currentTimeMillis()
                        )
                    ).jsonObject
                )

                _state.update {
                    it.copy(
                        status = CrewConnectionStatus.CONNECTED,
                        statusMessage = "Connected to crew $room"
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to join room $room", e)
                _state.update {
                    it.copy(
                        status = CrewConnectionStatus.ERROR,
                        statusMessage = "Could not connect: ${e.message ?: "network error"}"
                    )
                }
            }
        }
    }

    fun leaveRoom() {
        scope.launch {
            leaveInternal(updateStatus = true)
        }
    }

    private suspend fun leaveInternal(updateStatus: Boolean) {
        jobs.forEach { it.cancel() }
        jobs.clear()
        val ch = activeChannel
        activeChannel = null
        if (ch != null) {
            runCatching { ch.untrack() }
            runCatching { ch.unsubscribe() }
            runCatching { client?.realtime?.removeChannel(ch) }
        }
        synchronized(riderMap) { riderMap.clear() }
        if (updateStatus) {
            _state.update {
                it.copy(
                    status = if (isConfigured) CrewConnectionStatus.IDLE else CrewConnectionStatus.NOT_CONFIGURED,
                    riders = emptyList(),
                    statusMessage = if (isConfigured) "Left crew room" else "Supabase keys not configured"
                )
            }
        }
    }

    fun updateLocalTelemetry(
        lat: Double?,
        lon: Double?,
        bearing: Float?,
        speedKmh: Int,
        leanDeg: Float
    ) {
        val ch = activeChannel ?: return
        if (_state.value.status != CrewConnectionStatus.CONNECTED) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastBroadcastAt < MIN_BROADCAST_INTERVAL_MS) return
        lastBroadcastAt = nowElapsed

        val name = _state.value.riderName
        val packet = CrewTelemetryPacket(
            riderId = riderId,
            name = name,
            lat = lat,
            lon = lon,
            bearing = bearing,
            speedKmh = speedKmh,
            leanDeg = leanDeg,
            timestampMs = System.currentTimeMillis()
        )
        synchronized(riderMap) {
            riderMap[riderId] = CrewRider(
                riderId = riderId,
                name = name,
                lat = lat,
                lon = lon,
                bearing = bearing,
                speedKmh = speedKmh,
                leanDeg = leanDeg,
                lastSeenMs = packet.timestampMs,
                isSelf = true
            )
        }
        publishRiders()

        scope.launch {
            runCatching {
                ch.broadcast(event = EVENT_TELEMETRY, message = packet)
            }.onFailure { e ->
                Log.w(TAG, "Broadcast failed: ${e.message}")
                _state.update {
                    if (it.status == CrewConnectionStatus.CONNECTED) {
                        it.copy(
                            status = CrewConnectionStatus.RECONNECTING,
                            statusMessage = "Connection interrupted, retrying…"
                        )
                    } else it
                }
            }
        }
    }

    private fun publishRiders() {
        val list = synchronized(riderMap) {
            riderMap.values.sortedWith(compareByDescending<CrewRider> { it.isSelf }.thenBy { it.name.lowercase(Locale.US) })
        }
        _state.update { it.copy(riders = list) }
    }
}
