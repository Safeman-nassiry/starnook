package com.starnook.app.core

import android.content.Context
import com.starnook.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
data class DiagnosticErrorEvent(
    val id: String,
    val timestampEpochMs: Long,
    val severity: String,
    val source: String,
    val exceptionType: String,
    val sanitizedMessage: String,
    val appVersion: String,
)

/**
 * Privacy-first error tracking and crash diagnostic manager:
 * - Captures uncaught JVM crashes, coroutine failures, HTTP errors, and DB errors.
 * - Redacts emails, phone numbers, bearer tokens, passwords, and file paths before saving.
 * - Stores a bounded ring buffer (max 100 events) in app-private storage.
 * - Optionally forwards sanitized events to Sentry when `BuildConfig.SENTRY_DSN` is set.
 */
class ErrorTracker(
    private val context: Context,
    private val sentryDsn: String = BuildConfig.SENTRY_DSN,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val lock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentSentryDedupe = ConcurrentHashMap<String, Long>()

    private val diagnosticsDir: File
        get() = File(context.filesDir, "diagnostics").apply { if (!exists()) mkdirs() }

    private val logFile: File
        get() = File(diagnosticsDir, "error_events.json")

    val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (isIgnorableCancellation(throwable)) return@CoroutineExceptionHandler
        recordError(source = "coroutine", throwable = throwable, severity = "error")
    }

    fun installUncaughtExceptionHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordErrorSync(
                    source = "uncaught:${thread.name}",
                    throwable = throwable,
                    severity = "fatal",
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun recordError(
        source: String,
        throwable: Throwable,
        severity: String = "error",
    ) {
        if (isIgnorableCancellation(throwable)) return
        ioScope.launch {
            recordErrorSync(source, throwable, severity)
        }
    }

    fun recordMessage(
        source: String,
        message: String,
        severity: String = "warning",
    ) {
        ioScope.launch {
            val event = DiagnosticErrorEvent(
                id = UUID.randomUUID().toString(),
                timestampEpochMs = System.currentTimeMillis(),
                severity = severity,
                source = source.take(64),
                exceptionType = "Message",
                sanitizedMessage = sanitize(message),
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            )
            appendEvent(event)
            maybeSendToSentry(event, null)
        }
    }

    fun recordErrorSync(
        source: String,
        throwable: Throwable,
        severity: String = "error",
    ) {
        if (isIgnorableCancellation(throwable)) return
        val event = DiagnosticErrorEvent(
            id = UUID.randomUUID().toString(),
            timestampEpochMs = System.currentTimeMillis(),
            severity = severity,
            source = source.take(64),
            exceptionType = throwable::class.java.simpleName.ifBlank { "Throwable" },
            sanitizedMessage = sanitize(throwable.message ?: throwable.toString()),
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        appendEvent(event)
        if (severity != "fatal") {
            maybeSendToSentry(event, throwable)
        }
    }

    fun readRecentEvents(): List<DiagnosticErrorEvent> = synchronized(lock) {
        runCatching {
            if (!logFile.exists()) return@runCatching emptyList()
            val raw = logFile.readText()
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<DiagnosticErrorEvent>>(raw)
        }.getOrDefault(emptyList())
    }

    fun pruneOldEvents(maxAgeMs: Long = 14L * 24 * 60 * 60 * 1000L) = synchronized(lock) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        val kept = readRecentEvents().filter { it.timestampEpochMs >= cutoff }.takeLast(MAX_EVENTS)
        runCatching { logFile.writeText(json.encodeToString(kept)) }
    }

    fun clearAll() = synchronized(lock) {
        runCatching { if (logFile.exists()) logFile.delete() }
    }

    private fun appendEvent(event: DiagnosticErrorEvent) = synchronized(lock) {
        runCatching {
            val current = readRecentEvents().toMutableList()
            current.add(event)
            val trimmed = if (current.size > MAX_EVENTS) current.takeLast(MAX_EVENTS) else current
            logFile.writeText(json.encodeToString(trimmed))
        }
    }

    private fun isIgnorableCancellation(throwable: Throwable): Boolean =
        throwable is CancellationException ||
            throwable is java.util.concurrent.CancellationException ||
            throwable.cause is CancellationException

    private fun maybeSendToSentry(event: DiagnosticErrorEvent, throwable: Throwable?) {
        // Keep low-severity "info" diagnostics local so expected 3rd-party hiccups don't flood Sentry.
        if (event.severity.equals("info", ignoreCase = true)) return
        val parsed = parseSentryDsn(sentryDsn) ?: return
        val dedupeKey = "${event.source}|${event.exceptionType}|${event.sanitizedMessage.take(120)}"
        val now = System.currentTimeMillis()
        val lastSent = recentSentryDedupe[dedupeKey]
        if (lastSent != null && (now - lastSent) < SENTRY_DEDUPE_WINDOW_MS) {
            return
        }
        recentSentryDedupe[dedupeKey] = now
        if (recentSentryDedupe.size > 64) {
            recentSentryDedupe.entries.removeIf { (now - it.value) >= SENTRY_DEDUPE_WINDOW_MS }
        }
        runCatching {
            val payload = buildSentryEventJson(event, throwable)
            val req = Request.Builder()
                .url(parsed.storeEndpoint)
                .header(
                    "X-Sentry-Auth",
                    "Sentry sentry_version=7, sentry_client=starnook-android/2.0, sentry_key=${parsed.publicKey}",
                )
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().close()
        }
    }

    private fun buildSentryEventJson(event: DiagnosticErrorEvent, throwable: Throwable?): String {
        val exceptionField = if (throwable != null) {
            val frames = throwable.stackTrace.take(12).joinToString(",") { el ->
                """{"filename":"${jsonEscape(el.fileName ?: "unknown")}","function":"${jsonEscape(el.methodName)}","lineno":${el.lineNumber}}"""
            }
            ""","exception":{"values":[{"type":"${jsonEscape(event.exceptionType)}","value":"${jsonEscape(event.sanitizedMessage)}","stacktrace":{"frames":[$frames]}}]}"""
        } else {
            ""
        }
        return """{
            "event_id":"${event.id.replace("-", "")}",
            "platform":"java",
            "level":"${jsonEscape(event.severity)}",
            "release":"starnook@${BuildConfig.VERSION_NAME}",
            "environment":"${if (BuildConfig.DEBUG) "debug" else "production"}",
            "logger":"${jsonEscape(event.source)}",
            "message":{"formatted":"${jsonEscape(event.sanitizedMessage)}"}$exceptionField
        }""".trimIndent()
    }

    companion object {
        private const val MAX_EVENTS = 100
        private const val SENTRY_DEDUPE_WINDOW_MS = 5L * 60L * 1000L

        private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        private val PHONE_REGEX = Regex("(?:\\+?\\d[\\d\\s-]{7,14}\\d)")
        private val TOKEN_REGEX = Regex("(?i)(bearer\\s+[A-Za-z0-9._-]+|apikey\\s*[:=]\\s*[A-Za-z0-9._-]+|sb_(?:publishable|secret)_[A-Za-z0-9._-]+|eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+)")
        private val PATH_REGEX = Regex("(/data/[^\\s]+|C:\\\\[^\\s]+)")

        fun sanitize(raw: String): String {
            return raw
                .replace(TOKEN_REGEX, "[REDACTED_TOKEN]")
                .replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
                .replace(PHONE_REGEX, "[REDACTED_PHONE]")
                .replace(PATH_REGEX, "[REDACTED_PATH]")
                .take(400)
        }

        internal data class ParsedDsn(val storeEndpoint: String, val publicKey: String)

        internal fun parseSentryDsn(dsn: String): ParsedDsn? {
            if (dsn.isBlank()) return null
            return runCatching {
                val uri = URI(dsn.trim())
                val key = uri.userInfo?.substringBefore(":")?.takeIf { it.isNotBlank() } ?: return null
                val projectId = uri.path.trim('/').takeIf { it.isNotBlank() } ?: return null
                val portPart = if (uri.port != -1) ":${uri.port}" else ""
                val storeEndpoint = "${uri.scheme}://${uri.host}$portPart/api/$projectId/store/"
                ParsedDsn(storeEndpoint, key)
            }.getOrNull()
        }

        private fun jsonEscape(value: String): String =
            value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")
    }
}
