package com.leantrack

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight in-memory ring buffer for runtime diagnostics, mirrored to Logcat.
 * Also persists the most recent uncaught crash so it appears on next launch.
 */
object AppLog {
    private const val MAX_ENTRIES = 400
    private const val CRASH_FILE = "last_crash.log"

    data class Entry(
        val id: Long,
        val timestamp: String,
        val level: String,
        val tag: String,
        val message: String
    ) {
        fun format(): String = "$timestamp [$level/$tag] $message"
    }

    private val nextId = AtomicLong(1L)
    private val timeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }
    private val bufferLock = Any()
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    @Volatile
    private var crashFile: File? = null

    @Volatile
    private var crashHandlerInstalled = false

    fun init(ctx: Context) {
        val file = File(ctx.applicationContext.filesDir, CRASH_FILE)
        crashFile = file
        if (file.exists() && _entries.value.none { it.tag == "Crash" }) {
            val saved = runCatching { file.readText() }.getOrNull()?.trim().orEmpty()
            if (saved.isNotEmpty()) {
                append("E", "Crash", "Previous session crash:\n$saved")
            }
        }
        if (!crashHandlerInstalled) {
            crashHandlerInstalled = true
            val prev = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val text = buildString {
                        append("Thread: ").append(thread.name).append('\n')
                        append(throwable::class.java.name).append(": ").append(throwable.message.orEmpty()).append('\n')
                        throwable.stackTrace.take(12).forEach { frame ->
                            append("  at ").append(frame).append('\n')
                        }
                    }
                    crashFile?.writeText(text)
                }
                prev?.uncaughtException(thread, throwable)
            }
        }
    }

    fun d(tag: String, message: String) {
        Log.d(tag, message)
        append("D", tag, message)
    }

    fun i(tag: String, message: String) {
        Log.i(tag, message)
        append("I", tag, message)
    }

    fun w(tag: String, message: String, error: Throwable? = null) {
        Log.w(tag, message, error)
        append("W", tag, formatWithError(message, error))
    }

    fun e(tag: String, message: String, error: Throwable? = null) {
        Log.e(tag, message, error)
        append("E", tag, formatWithError(message, error))
    }

    fun clear() {
        synchronized(bufferLock) {
            _entries.value = emptyList()
            _lines.value = emptyList()
        }
        runCatching { crashFile?.delete() }
    }

    fun buildHeader(extra: String = ""): String = buildString {
        append("LeanTrack v").append(BuildConfig.VERSION_NAME)
            .append(" (").append(BuildConfig.VERSION_CODE).append(") | ")
            .append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(" | Android ").append(Build.VERSION.RELEASE)
            .append(" (SDK ").append(Build.VERSION.SDK_INT).append(')')
        if (extra.isNotBlank()) {
            append('\n').append(extra)
        }
    }

    fun dump(items: List<Entry> = _entries.value, headerExtra: String = ""): String = buildString {
        append(buildHeader(headerExtra)).append("\n\n")
        if (items.isEmpty()) {
            append("(no logs yet)")
        } else {
            items.forEach { append(it.format()).append('\n') }
        }
    }

    private fun formatWithError(message: String, error: Throwable?): String {
        if (error == null) return message
        val cause = error.cause
        val frames = error.stackTrace.take(3).joinToString(" | ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        return buildString {
            append(message)
            append(" [").append(error::class.simpleName ?: error::class.java.simpleName)
            error.message?.takeIf { it.isNotBlank() }?.let { append(": ").append(it) }
            if (cause != null && cause !== error) {
                append(" | cause=").append(cause::class.simpleName ?: "Throwable")
                cause.message?.takeIf { it.isNotBlank() }?.let { append(": ").append(it) }
            }
            append(']')
            if (frames.isNotBlank()) append(" @ ").append(frames)
        }
    }

    private fun append(level: String, tag: String, message: String) {
        val ts = timeFmt.get()?.format(Date()) ?: "--:--:--.---"
        val entry = Entry(
            id = nextId.getAndIncrement(),
            timestamp = ts,
            level = level,
            tag = tag,
            message = message
        )
        synchronized(bufferLock) {
            val current = _entries.value
            val next = ArrayList<Entry>(minOf(current.size + 1, MAX_ENTRIES))
            val drop = (current.size + 1 - MAX_ENTRIES).coerceAtLeast(0)
            for (idx in drop until current.size) next.add(current[idx])
            next.add(entry)
            _entries.value = next
            _lines.value = next.map { it.format() }
        }
    }
}
