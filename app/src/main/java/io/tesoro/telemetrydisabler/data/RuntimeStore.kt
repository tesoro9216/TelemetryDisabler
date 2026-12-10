package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.util.UUID

object RuntimeStore {
    private const val AUTHORITY_SUFFIX = ".runtime"
    private const val PATH_EVENTS = "events"
    private const val PATH_STATUS = "status"
    const val MAX_EVENTS = RuntimeDatabase.MAX_EVENTS
    const val MAX_MESSAGE_CHARS = 8192

    fun insertEvent(
        context: Context,
        eventId: String?,
        time: Long,
        type: String,
        appPackage: String,
        host: String?,
        message: String
    ): Boolean {
        val safeId = eventId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val safeMessage = message.take(MAX_MESSAGE_CHARS)
        val safeHost = host?.take(512)
        return RuntimeDatabase.get(context).insertEvent(
            eventId = safeId,
            time = time,
            type = type,
            appPackage = appPackage,
            host = safeHost,
            message = safeMessage
        )
    }

    fun putStatus(context: Context, appPackage: String, statusJson: String) {
        RuntimeDatabase.get(context).putStatus(appPackage, statusJson)
    }

    fun status(context: Context, appPackage: String): String? =
        runCatching { RuntimeDatabase.get(context).status(appPackage) }.getOrNull()

    fun events(context: Context, limit: Int = MAX_EVENTS): List<LogEvent> =
        runCatching { RuntimeDatabase.get(context).events(limit) }.getOrDefault(emptyList())

    fun counts(context: Context): RuntimeCounts =
        runCatching { RuntimeDatabase.get(context).counts() }
            .getOrDefault(RuntimeCounts(0, 0, 0))

    fun clear(context: Context) {
        RuntimeDatabase.get(context).clearEvents()
        context.contentResolver.notifyChange(eventsUri(context), null)
    }

    fun trim(context: Context) {
        runCatching { RuntimeDatabase.get(context).trim() }
    }

    fun eventsUri(context: Context): Uri =
        "content://${context.packageName}$AUTHORITY_SUFFIX/$PATH_EVENTS".toUri()

    fun statusUri(context: Context): Uri =
        "content://${context.packageName}$AUTHORITY_SUFFIX/$PATH_STATUS".toUri()
}