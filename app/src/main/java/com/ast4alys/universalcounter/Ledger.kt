package com.ast4alys.universalcounter

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.contentValuesOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate

const val MAX_COUNTER_NAME_LENGTH = 32
const val MAX_PRICE_MINOR = 999_999_999L // BDT 9,999,999.99

data class Counter(
    val id: Long,
    val name: String,
    val price: Long,
    val units: Long,
    val spent: Long,
)

data class DaySummary(
    val date: LocalDate,
    val units: Long,
    val spent: Long,
)

data class TapEntry(
    val id: Long,
    val counterId: Long,
    val counterName: String,
    val day: LocalDate,
    val cost: Long,
    val counterArchived: Boolean,
)

data class DeletedTap(
    val id: Long,
    val counterId: Long,
    val counterName: String,
    val day: LocalDate,
    val cost: Long,
    val counterArchived: Boolean,
)

data class ArchivedCounter(
    val id: Long,
    val name: String,
    val price: Long,
)

data class LedgerSnapshot(
    val today: LocalDate,
    val counters: List<Counter>,
    val todayUnits: Long,
    val todaySpent: Long,
    val days: List<DaySummary>,
    val selectedDay: LocalDate,
    val selectedDayEntries: List<TapEntry>,
)

fun parsePrice(input: String): Long? {
    val trimmed = input.trim()
    if (!Regex("""[0-9]{1,7}(\.[0-9]{1,2})?""").matches(trimmed)) return null
    return try {
        val minor = trimmed.toBigDecimal().movePointRight(2).longValueExact()
        minor.takeIf { it in 1L..MAX_PRICE_MINOR }
    } catch (_: ArithmeticException) {
        null
    }
}

fun validateCounterName(input: String): String? {
    val trimmed = input.trim()
    return when {
        trimmed.isEmpty() -> "Enter a counter name."
        trimmed.length > MAX_COUNTER_NAME_LENGTH -> "Use at most $MAX_COUNTER_NAME_LENGTH characters."
        else -> null
    }
}

fun validateCounterPrice(input: String): String? {
    val trimmed = input.trim()
    return when {
        trimmed.isEmpty() -> "Enter a unit price."
        parsePrice(trimmed) == null -> "Use 0.01–9999999.99 with up to 2 decimals."
        else -> null
    }
}

/** Formats integer poisha as "BDT 30.00". */
fun money(minor: Long): String = "BDT " + BigDecimal.valueOf(minor, 2).toPlainString()

fun unitsLabel(count: Long): String = if (count == 1L) "1 unit" else "$count units"

fun entriesLabel(count: Long): String = if (count == 1L) "1 entry" else "$count entries"

/**
 * SQLite schema v2:
 * - counter.archived (0 = active, 1 = archived; history keeps its name and price)
 * - tap.deleted      (0 = live,   1 = soft-deleted so Undo restores the exact row ID)
 */
internal class LedgerDb(
    context: Context,
    name: String? = "ledger.db",
) : SQLiteOpenHelper(context, name, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE counter(
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                price INTEGER NOT NULL CHECK(price > 0),
                archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0, 1))
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE tap(
                id INTEGER PRIMARY KEY,
                counterId INTEGER NOT NULL REFERENCES counter(id),
                day TEXT NOT NULL,
                cost INTEGER NOT NULL,
                deleted INTEGER NOT NULL DEFAULT 0 CHECK(deleted IN (0, 1))
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX tap_day_counter ON tap(day, counterId)")
        db.execSQL("CREATE INDEX tap_counter_day_live ON tap(counterId, day, deleted, id)")
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.beginTransaction()
        try {
            if (oldVersion < 2) {
                migrateV1ToV2(db)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun migrateV1ToV2(db: SQLiteDatabase) {
        if (!hasColumn(db, "counter", "archived")) {
            db.execSQL(
                "ALTER TABLE counter ADD COLUMN archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0, 1))",
            )
        }
        if (!hasColumn(db, "tap", "deleted")) {
            db.execSQL(
                "ALTER TABLE tap ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0 CHECK(deleted IN (0, 1))",
            )
        }
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS tap_counter_day_live ON tap(counterId, day, deleted, id)",
        )
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx) == column) return true
            }
        }
        return false
    }

    companion object {
        const val DB_VERSION = 2
    }
}

open class Ledger(
    context: Context,
    databaseName: String? = "ledger.db",
) {
    private val helper = LedgerDb(context.applicationContext, databaseName)
    val revision = MutableStateFlow(0L)

    open fun close() {
        helper.close()
    }

    /** Creates a new active counter and returns its row ID. */
    suspend fun add(name: String, price: Long): Long = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        require(trimmed.length in 1..MAX_COUNTER_NAME_LENGTH && price in 1L..MAX_PRICE_MINOR) {
            "Invalid counter name or price"
        }
        val db = helper.writableDatabase
        val id = db.insertOrThrow(
            "counter",
            null,
            contentValuesOf(
                "name" to trimmed,
                "price" to price,
                "archived" to 0,
            ),
        )
        revision.update { it + 1 }
        id
    }

    /**
     * Atomically records one tap for an active counter on [day] using its current price snapshot.
     * Returns the new tap row ID, or null if the counter is missing or archived (stale PendingIntent guard).
     */
    suspend fun increment(counterId: Long, day: LocalDate): Long? = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val insertedId = inWriteTransaction(db) {
            db.compileStatement(
                """
                INSERT INTO tap(counterId, day, cost, deleted)
                SELECT id, ?, price, 0
                FROM counter
                WHERE id = ? AND archived = 0
                """.trimIndent(),
            ).use { stmt ->
                stmt.bindString(1, day.toString())
                stmt.bindLong(2, counterId)
                stmt.executeInsert()
            }
        }
        if (insertedId > 0L) {
            revision.update { it + 1 }
            insertedId
        } else {
            null
        }
    }

    /**
     * Atomically soft-deletes the most recent live tap for [counterId] on [day].
     * Uses the same soft-delete path as [deleteTap] so Undo restores the exact row ID and price.
     * Returns null when there is no live tap for that counter on [day] (no-op).
     */
    suspend fun decrementLatest(counterId: Long, day: LocalDate): DeletedTap? =
        withContext(Dispatchers.IO) {
            val db = helper.writableDatabase
            val deleted = inWriteTransaction(db) {
                val targetId = db.rawQuery(
                    """
                    SELECT id FROM tap
                    WHERE counterId = ? AND day = ? AND deleted = 0
                    ORDER BY id DESC
                    LIMIT 1
                    """.trimIndent(),
                    arrayOf(counterId.toString(), day.toString()),
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getLong(0) else null
                } ?: return@inWriteTransaction null

                softDeleteTapLocked(db, targetId)
            }
            if (deleted != null) revision.update { it + 1 }
            deleted
        }

    /**
     * Atomically soft-deletes a specific live tap by its stable row ID (works for past dates
     * and taps belonging to archived counters). Returns null if already deleted or missing.
     */
    suspend fun deleteTap(tapId: Long): DeletedTap? = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val deleted = inWriteTransaction(db) {
            softDeleteTapLocked(db, tapId)
        }
        if (deleted != null) revision.update { it + 1 }
        deleted
    }

    /** Shared repository path for soft-deleting a single tap with affected-row verification. */
    private fun softDeleteTapLocked(db: SQLiteDatabase, tapId: Long): DeletedTap? {
        val snapshot = db.rawQuery(
            """
            SELECT t.id, t.counterId, c.name, t.day, t.cost, c.archived
            FROM tap t
            JOIN counter c ON c.id = t.counterId
            WHERE t.id = ? AND t.deleted = 0
            """.trimIndent(),
            arrayOf(tapId.toString()),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                DeletedTap(
                    id = cursor.getLong(0),
                    counterId = cursor.getLong(1),
                    counterName = cursor.getString(2),
                    day = LocalDate.parse(cursor.getString(3)),
                    cost = cursor.getLong(4),
                    counterArchived = cursor.getInt(5) != 0,
                )
            } else {
                null
            }
        } ?: return null

        val affected = db.compileStatement(
            "UPDATE tap SET deleted = 1 WHERE id = ? AND deleted = 0",
        ).use { stmt ->
            stmt.bindLong(1, tapId)
            stmt.executeUpdateDelete()
        }
        return if (affected == 1) snapshot else null
    }

    /**
     * Restores a soft-deleted tap once, keeping its exact ID, date, counter ID, and price.
     * Repeating Undo returns false and does nothing.
     */
    suspend fun restoreTap(tapId: Long): Boolean = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val affected = inWriteTransaction(db) {
            db.compileStatement(
                "UPDATE tap SET deleted = 0 WHERE id = ? AND deleted = 1",
            ).use { stmt ->
                stmt.bindLong(1, tapId)
                stmt.executeUpdateDelete()
            }
        }
        if (affected == 1) {
            revision.update { it + 1 }
            true
        } else {
            false
        }
    }

    /**
     * Archives an active counter without removing its historical taps.
     * Returns null if already archived or missing.
     */
    suspend fun archiveCounter(counterId: Long): ArchivedCounter? = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val archived = inWriteTransaction(db) {
            val row = db.rawQuery(
                "SELECT id, name, price FROM counter WHERE id = ? AND archived = 0",
                arrayOf(counterId.toString()),
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    ArchivedCounter(
                        id = cursor.getLong(0),
                        name = cursor.getString(1),
                        price = cursor.getLong(2),
                    )
                } else {
                    null
                }
            } ?: return@inWriteTransaction null

            val affected = db.compileStatement(
                "UPDATE counter SET archived = 1 WHERE id = ? AND archived = 0",
            ).use { stmt ->
                stmt.bindLong(1, counterId)
                stmt.executeUpdateDelete()
            }
            if (affected == 1) row else null
        }
        if (archived != null) revision.update { it + 1 }
        archived
    }

    /** Restores an archived counter under the exact same counter ID. Repeat Undo is a no-op. */
    suspend fun restoreCounter(counterId: Long): Boolean = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val affected = inWriteTransaction(db) {
            db.compileStatement(
                "UPDATE counter SET archived = 0 WHERE id = ? AND archived = 1",
            ).use { stmt ->
                stmt.bindLong(1, counterId)
                stmt.executeUpdateDelete()
            }
        }
        if (affected == 1) {
            revision.update { it + 1 }
            true
        } else {
            false
        }
    }

    /** Reads active counters, today's full totals (including archived), period summaries, and day entries. */
    suspend fun read(
        today: LocalDate,
        start: LocalDate,
        length: Int,
        selectedDay: LocalDate = today,
    ): LedgerSnapshot = withContext(Dispatchers.IO) {
        val db = helper.readableDatabase
        db.beginTransaction()
        try {
            val counters = mutableListOf<Counter>()
            db.rawQuery(
                """
                SELECT c.id, c.name, c.price, COUNT(t.id), COALESCE(SUM(t.cost), 0)
                FROM counter c
                LEFT JOIN tap t ON t.counterId = c.id AND t.day = ? AND t.deleted = 0
                WHERE c.archived = 0
                GROUP BY c.id
                ORDER BY c.id
                """.trimIndent(),
                arrayOf(today.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    counters += Counter(
                        id = cursor.getLong(0),
                        name = cursor.getString(1),
                        price = cursor.getLong(2),
                        units = cursor.getLong(3),
                        spent = cursor.getLong(4),
                    )
                }
            }

            // Include surviving taps from archived counters in today's total.
            var todayUnits = 0L
            var todaySpent = 0L
            db.rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(cost), 0) FROM tap WHERE day = ? AND deleted = 0",
                arrayOf(today.toString()),
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    todayUnits = cursor.getLong(0)
                    todaySpent = cursor.getLong(1)
                }
            }

            val byDay = mutableMapOf<String, Pair<Long, Long>>()
            db.rawQuery(
                """
                SELECT day, COUNT(*), COALESCE(SUM(cost), 0)
                FROM tap
                WHERE day >= ? AND day < ? AND deleted = 0
                GROUP BY day
                """.trimIndent(),
                arrayOf(start.toString(), start.plusDays(length.toLong()).toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    byDay[cursor.getString(0)] = cursor.getLong(1) to cursor.getLong(2)
                }
            }

            val days = List(length) { offset ->
                val date = start.plusDays(offset.toLong())
                val totals = byDay[date.toString()]
                DaySummary(date, totals?.first ?: 0L, totals?.second ?: 0L)
            }

            val selectedEntries = mutableListOf<TapEntry>()
            db.rawQuery(
                """
                SELECT t.id, t.counterId, c.name, t.day, t.cost, c.archived
                FROM tap t
                JOIN counter c ON c.id = t.counterId
                WHERE t.day = ? AND t.deleted = 0
                ORDER BY t.id DESC
                """.trimIndent(),
                arrayOf(selectedDay.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    selectedEntries += TapEntry(
                        id = cursor.getLong(0),
                        counterId = cursor.getLong(1),
                        counterName = cursor.getString(2),
                        day = LocalDate.parse(cursor.getString(3)),
                        cost = cursor.getLong(4),
                        counterArchived = cursor.getInt(5) != 0,
                    )
                }
            }

            db.setTransactionSuccessful()
            LedgerSnapshot(
                today = today,
                counters = counters,
                todayUnits = todayUnits,
                todaySpent = todaySpent,
                days = days,
                selectedDay = selectedDay,
                selectedDayEntries = selectedEntries,
            )
        } finally {
            db.endTransaction()
        }
    }

    private inline fun <T> inWriteTransaction(db: SQLiteDatabase, block: () -> T): T {
        db.beginTransaction()
        return try {
            val result = block()
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }
}

class CounterApp : Application() {
    val ledger by lazy { Ledger(this) }
}
