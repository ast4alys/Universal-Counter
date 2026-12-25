package com.ast4alys.universalcounter

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.contentValuesOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class LedgerMigrationAndOpsTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private var ledger: Ledger? = null

    @Before
    fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        dbName = "test_ledger_${System.nanoTime()}.db"
    }

    @After
    fun tearDown() {
        ledger?.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun v1ToV2MigrationPreservesIdsDatesPricesAndTotals() = runBlocking {
        // Create an authentic v1 database with two counters and dated taps.
        val v1Helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE counter(id INTEGER PRIMARY KEY, name TEXT NOT NULL, price INTEGER NOT NULL CHECK(price>0))")
                db.execSQL("CREATE TABLE tap(id INTEGER PRIMARY KEY, counterId INTEGER NOT NULL REFERENCES counter(id), day TEXT NOT NULL, cost INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX tap_day_counter ON tap(day,counterId)")
            }
            override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val today = LocalDate.of(2026, 12, 25)
        val thursday = today.minusDays(1)
        val teaId: Long
        val waterId: Long
        v1Helper.writableDatabase.use { db ->
            teaId = db.insertOrThrow("counter", null, contentValuesOf("name" to "Tea", "price" to 1_000L))
            waterId = db.insertOrThrow("counter", null, contentValuesOf("name" to "Water", "price" to 2_000L))
            db.insertOrThrow("tap", null, contentValuesOf("counterId" to teaId, "day" to thursday.toString(), "cost" to 1_000L))
            db.insertOrThrow("tap", null, contentValuesOf("counterId" to waterId, "day" to thursday.toString(), "cost" to 2_000L))
            db.insertOrThrow("tap", null, contentValuesOf("counterId" to teaId, "day" to today.toString(), "cost" to 1_000L))
        }
        v1Helper.close()

        // Reopen with v2 Ledger (triggers migration).
        val migrated = Ledger(context, dbName).also { ledger = it }
        val snap = migrated.read(today, LocalDate.of(2026, 12, 21), 7, thursday)

        assertEquals(2, snap.counters.size)
        assertEquals(teaId, snap.counters[0].id)
        assertEquals(waterId, snap.counters[1].id)
        assertEquals(1L, snap.todayUnits)
        assertEquals(1_000L, snap.todaySpent)
        assertEquals(2, snap.selectedDayEntries.size)
        assertEquals(3_000L, snap.selectedDayEntries.sumOf { it.cost })
        assertEquals(3L, snap.days.sumOf { it.units })
        assertEquals(4_000L, snap.days.sumOf { it.spent })
    }

    @Test
    fun incrementDecrementUndoAndYesterdaySafety() = runBlocking {
        val repo = Ledger(context, dbName).also { ledger = it }
        val today = LocalDate.of(2026, 12, 25)
        val yesterday = today.minusDays(1)

        val teaId = repo.add("Tea", 1_000L)
        repo.increment(teaId, yesterday)

        repo.increment(teaId, today)
        repo.increment(teaId, today)
        repo.increment(teaId, today)

        var snap = repo.read(today, yesterday, 2, today)
        assertEquals(3L, snap.todayUnits)
        assertEquals(3_000L, snap.todaySpent)

        // Minus -> 2 / BDT 20
        val removed = repo.decrementLatest(teaId, today)
        assertNotNull(removed)
        snap = repo.read(today, yesterday, 2, today)
        assertEquals(2L, snap.todayUnits)
        assertEquals(2_000L, snap.todaySpent)

        // Undo -> 3 / BDT 30 (repeat undo is a no-op)
        assertTrue(repo.restoreTap(removed!!.id))
        assertFalse(repo.restoreTap(removed.id))
        snap = repo.read(today, yesterday, 2, today)
        assertEquals(3L, snap.todayUnits)
        assertEquals(3_000L, snap.todaySpent)

        // Repeated minus stops at 0 and yesterday survives
        assertNotNull(repo.decrementLatest(teaId, today))
        assertNotNull(repo.decrementLatest(teaId, today))
        assertNotNull(repo.decrementLatest(teaId, today))
        assertNull(repo.decrementLatest(teaId, today))

        snap = repo.read(today, yesterday, 2, yesterday)
        assertEquals(0L, snap.todayUnits)
        assertEquals(1, snap.selectedDayEntries.size)
        assertEquals(yesterday, snap.selectedDayEntries[0].day)
    }

    @Test
    fun archiveRetainsHistoryGuardsStaleIncrementAndRestoresSameId() = runBlocking {
        val repo = Ledger(context, dbName).also { ledger = it }
        val today = LocalDate.of(2026, 12, 25)
        val start = LocalDate.of(2026, 12, 21)

        val teaId = repo.add("Tea", 1_000L)
        repo.add("Water", 2_000L)
        val tapId = repo.increment(teaId, today)!!

        // Archive Tea
        val archived = repo.archiveCounter(teaId)
        assertNotNull(archived)

        // Today active list hides Tea, but total and Day entries keep its expense
        var snap = repo.read(today, start, 7, today)
        assertEquals(listOf("Water"), snap.counters.map { it.name })
        assertEquals(1L, snap.todayUnits)
        assertEquals(1_000L, snap.todaySpent)
        assertEquals(1, snap.selectedDayEntries.size)
        assertTrue(snap.selectedDayEntries[0].counterArchived)

        // Stale PendingIntent cannot add to archived counter
        assertNull(repo.increment(teaId, today))

        // Deleting tap from archived counter updates totals and Undo restores it
        val deleted = repo.deleteTap(tapId)
        assertNotNull(deleted)
        snap = repo.read(today, start, 7, today)
        assertEquals(0L, snap.todayUnits)
        assertEquals(0L, snap.todaySpent)
        assertTrue(repo.restoreTap(tapId))

        // Undo archive restores exact same counter ID
        assertTrue(repo.restoreCounter(teaId))
        assertFalse(repo.restoreCounter(teaId))
        snap = repo.read(today, start, 7, today)
        assertEquals(listOf(teaId), snap.counters.filter { it.name == "Tea" }.map { it.id })
    }

    @Test
    fun concurrentWritesDoNotLoseUpdatesOrDoubleDelete() = runBlocking {
        val repo = Ledger(context, dbName).also { ledger = it }
        val today = LocalDate.of(2026, 12, 25)
        val teaId = repo.add("Tea", 1_000L)

        // Two concurrent increments (and 10 total for stress)
        val insertedIds = coroutineScope {
            List(10) {
                async { repo.increment(teaId, today) }
            }.awaitAll()
        }
        assertTrue(insertedIds.all { it != null })

        // Two concurrent decrements must delete 2 distinct taps
        val removed = coroutineScope {
            List(2) {
                async { repo.decrementLatest(teaId, today) }
            }.awaitAll()
        }.filterNotNull()
        assertEquals(2, removed.map { it.id }.toSet().size)

        val snap = repo.read(today, today, 1, today)
        assertEquals(8L, snap.todayUnits)
        assertEquals(8_000L, snap.todaySpent)

        // Local midnight rollover shows 0 for tomorrow while preserving today
        val tomorrowSnap = repo.read(today.plusDays(1), today, 2, today.plusDays(1))
        assertEquals(0L, tomorrowSnap.todayUnits)
        assertEquals(8L, tomorrowSnap.days[0].units)
    }
}
