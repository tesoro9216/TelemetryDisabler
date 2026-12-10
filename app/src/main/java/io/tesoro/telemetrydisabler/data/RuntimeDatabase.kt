package io.tesoro.telemetrydisabler.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction

data class RuntimeCounts(
    val blocked: Int,
    val spoof: Int,
    val hidden: Int
)

class RuntimeDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_EVENTS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_EVENT_ID TEXT NOT NULL UNIQUE,
                $COL_TIME INTEGER NOT NULL,
                $COL_TYPE TEXT NOT NULL,
                $COL_APP TEXT NOT NULL,
                $COL_HOST TEXT NOT NULL,
                $COL_MSG TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_events_time ON $TABLE_EVENTS($COL_TIME)")
        db.execSQL(
            """
            CREATE TABLE $TABLE_STATUS (
                $COL_STATUS_APP TEXT PRIMARY KEY,
                $COL_STATUS_JSON TEXT NOT NULL,
                $COL_STATUS_UPDATED INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_COUNTERS (
                $COL_COUNTER_NAME TEXT PRIMARY KEY,
                $COL_COUNTER_VALUE INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Runtime logs are best-effort diagnostics; discard old records on schema changes.
        recreate(db)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        recreate(db)
    }

    private fun recreate(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_EVENTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_STATUS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_COUNTERS")
        onCreate(db)
    }

    fun insertEvent(
        eventId: String,
        time: Long,
        type: String,
        appPackage: String,
        host: String?,
        message: String
    ): Boolean {
        return writableDatabase.transaction {
            val values = ContentValues().apply {
                put(COL_EVENT_ID, eventId)
                put(COL_TIME, if (time > 0L) time else System.currentTimeMillis())
                put(COL_TYPE, type)
                put(COL_APP, appPackage)
                put(COL_HOST, host ?: "")
                put(COL_MSG, message)
            }
            val rowId = insertWithOnConflict(
                TABLE_EVENTS,
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE
            )
            if (rowId == -1L) {
                false
            } else {
                incrementCounter(this, type)
                trimLocked(this, System.currentTimeMillis())
                true
            }
        }
    }

    fun putStatus(appPackage: String, statusJson: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_STATUS_APP, appPackage)
            put(COL_STATUS_JSON, statusJson)
            put(COL_STATUS_UPDATED, System.currentTimeMillis())
        }
        db.insertWithOnConflict(
            TABLE_STATUS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun status(appPackage: String): String? {
        readableDatabase.query(
            TABLE_STATUS,
            arrayOf(COL_STATUS_JSON),
            "$COL_STATUS_APP = ?",
            arrayOf(appPackage),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    fun events(limit: Int = MAX_EVENTS): List<LogEvent> {
        val safeLimit = limit.coerceIn(1, MAX_EVENTS)
        val result = ArrayList<LogEvent>(safeLimit)
        readableDatabase.query(
            TABLE_EVENTS,
            arrayOf(COL_TIME, COL_TYPE, COL_APP, COL_HOST, COL_MSG),
            null,
            null,
            null,
            null,
            "$COL_ID DESC",
            safeLimit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toLogEvent())
            }
        }
        return result
    }

    fun counts(): RuntimeCounts {
        var blocked = 0
        var spoof = 0
        var hidden = 0
        readableDatabase.query(
            TABLE_COUNTERS,
            arrayOf(COL_COUNTER_NAME, COL_COUNTER_VALUE),
            null,
            null,
            null,
            null,
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                when (cursor.getString(0)) {
                    COUNTER_BLOCKED -> blocked = cursor.getInt(1)
                    COUNTER_SPOOF -> spoof = cursor.getInt(1)
                    COUNTER_HIDDEN -> hidden = cursor.getInt(1)
                }
            }
        }
        return RuntimeCounts(blocked, spoof, hidden)
    }

    fun clearEvents() {
        writableDatabase.transaction {
            delete(TABLE_EVENTS, null, null)
            delete(TABLE_COUNTERS, null, null)
        }
    }

    fun trim() {
        writableDatabase.transaction {
            trimLocked(this, System.currentTimeMillis())
        }
    }

    private fun incrementCounter(db: SQLiteDatabase, type: String) {
        val counter = when (type) {
            "SPOOF" -> COUNTER_SPOOF
            "BLOCK", "NETWORK" -> COUNTER_BLOCKED
            "REDACT" -> COUNTER_HIDDEN
            else -> return
        }
        db.execSQL(
            "INSERT OR IGNORE INTO $TABLE_COUNTERS($COL_COUNTER_NAME, $COL_COUNTER_VALUE) VALUES(?, 0)",
            arrayOf(counter)
        )
        db.execSQL(
            "UPDATE $TABLE_COUNTERS SET $COL_COUNTER_VALUE = $COL_COUNTER_VALUE + 1 WHERE $COL_COUNTER_NAME = ?",
            arrayOf(counter)
        )
    }

    private fun trimLocked(db: SQLiteDatabase, now: Long) {
        db.delete(
            TABLE_EVENTS,
            "$COL_TIME < ?",
            arrayOf((now - MAX_AGE_MILLIS).toString())
        )
        db.execSQL(
            "DELETE FROM $TABLE_EVENTS WHERE $COL_ID NOT IN " +
                "(SELECT $COL_ID FROM $TABLE_EVENTS ORDER BY $COL_ID DESC LIMIT ?)",
            arrayOf(MAX_EVENTS)
        )
    }

    private fun Cursor.toLogEvent(): LogEvent = LogEvent(
        time = getLong(0),
        type = getString(1),
        appPackage = getString(2).takeIf { it.isNotBlank() },
        host = getString(3).takeIf { it.isNotBlank() },
        message = getString(4)
    )

    companion object {
        const val MAX_EVENTS = 1000
        const val MAX_AGE_MILLIS = 7L * 24L * 60L * 60L * 1000L

        private const val DATABASE_NAME = "td_runtime.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_EVENTS = "events"
        private const val TABLE_STATUS = "status"
        private const val TABLE_COUNTERS = "counters"
        private const val COL_ID = "id"
        private const val COL_EVENT_ID = "event_id"
        private const val COL_TIME = "t"
        private const val COL_TYPE = "type"
        private const val COL_APP = "app"
        private const val COL_HOST = "host"
        private const val COL_MSG = "msg"
        private const val COL_STATUS_APP = "app"
        private const val COL_STATUS_JSON = "json"
        private const val COL_STATUS_UPDATED = "updated"
        private const val COL_COUNTER_NAME = "name"
        private const val COL_COUNTER_VALUE = "value"
        private const val COUNTER_BLOCKED = "blocked"
        private const val COUNTER_SPOOF = "spoof"
        private const val COUNTER_HIDDEN = "hidden"

        @Volatile
        private var instance: RuntimeDatabase? = null

        fun get(context: Context): RuntimeDatabase {
            return instance ?: synchronized(this) {
                instance ?: RuntimeDatabase(
                    context.applicationContext.createDeviceProtectedStorageContext()
                ).also { instance = it }
            }
        }
    }
}