package com.stride.run

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

/** One reading as its source wrote it. The key (app, record id) makes storing the same record twice harmless. */
@Entity(tableName = "record", primaryKeys = ["pkg", "id"], indices = [Index("metric", "start"), Index("metric", "end")])
data class RecordRow(val pkg: String, val id: String, val metric: String, val start: Long, val end: Long, val value: Double, val value2: Double?,
    val startOffset: Int?, val endOffset: Int?, val device: Int, val modified: Long, val data: String?)

/** How far each source and measure has been read, and how the last attempt went. */
@Entity(tableName = "cursor", primaryKeys = ["source", "metric"])
data class CursorRow(val source: String, val metric: String, val token: String? = null, val lastSuccess: Long = 0, val lastAttempt: Long = 0,
    /** ok, denied, failed or unsupported. */
    val state: String = "", val error: String? = null)

/** Figures made from the merged readings. period: H hour ("2026-12-20T09"), D day, W week (its Monday), M month ("2026-12"). */
@Entity(tableName = "rollup", primaryKeys = ["period", "key", "metric"])
data class RollupRow(val period: String, val key: String, val metric: String, val value: Double, val min: Double, val max: Double, val n: Int, val source: String)

/** Days whose figures must be worked out again. Kept in the database, so a sync cut short picks up where it stopped. */
@Entity(tableName = "dirty") data class DirtyRow(@PrimaryKey val day: String)
/** The time zone each day was lived in. */
@Entity(tableName = "day") data class DayRow(@PrimaryKey val day: String, val zone: String, val conflicts: Int = 0)
@Entity(tableName = "log") data class LogRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val at: Long, val level: String, val source: String, val text: String)

data class SourceCount(val pkg: String, val metric: String, val n: Int, val last: Long)

@Dao interface HealthDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(rows: List<RecordRow>)
    @Query("SELECT * FROM record WHERE metric=:metric AND start<:to AND `end`>=:from") suspend fun between(metric: String, from: Long, to: Long): List<RecordRow>
    @Query("SELECT * FROM record WHERE id IN (:ids) AND pkg!=:notPkg") suspend fun byIds(ids: List<String>, notPkg: String): List<RecordRow>
    @Query("DELETE FROM record WHERE id IN (:ids) AND pkg!=:notPkg") suspend fun deleteIds(ids: List<String>, notPkg: String)
    @Query("SELECT pkg, metric, COUNT(*) AS n, MAX(`end`) AS last FROM record WHERE `end`>=:since GROUP BY pkg, metric") suspend fun counts(since: Long): List<SourceCount>
    /** Heart-rate samples, not records: one record can hold hours of them. */
    @Query("SELECT COALESCE(SUM(LENGTH(data)-LENGTH(REPLACE(data,';',''))+1),0) FROM record WHERE metric=:metric AND `end`>=:since") suspend fun samples(metric: String, since: Long): Int
    @Query("SELECT * FROM record WHERE metric=:metric ORDER BY `end` DESC LIMIT 1") suspend fun newest(metric: String): RecordRow?
    @Query("DELETE FROM record WHERE `end`<:before") suspend fun prune(before: Long)
    @Query("SELECT * FROM cursor") suspend fun cursors(): List<CursorRow>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(c: CursorRow)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun dirty(d: List<DirtyRow>)
    @Query("SELECT day FROM dirty ORDER BY day DESC") suspend fun dirtyDays(): List<String>
    @Query("DELETE FROM dirty WHERE day IN (:days)") suspend fun clean(days: List<String>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRollups(r: List<RollupRow>)
    @Query("DELETE FROM rollup WHERE period=:period AND `key` LIKE :key || '%'") suspend fun dropRollups(period: String, key: String)
    @Query("SELECT * FROM rollup WHERE period=:period AND `key`>=:from AND `key`<=:to") suspend fun rollups(period: String, from: String, to: String): List<RollupRow>
    @Query("SELECT * FROM rollup WHERE period=:period AND `key`>=:from ORDER BY `key`") fun watchRollups(period: String, from: String): Flow<List<RollupRow>>
    @Query("SELECT * FROM day") suspend fun days(): List<DayRow>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(d: DayRow)
    @Insert suspend fun log(l: LogRow)
    @Query("SELECT * FROM log ORDER BY id DESC LIMIT :n") suspend fun logs(n: Int): List<LogRow>
    @Query("DELETE FROM log WHERE id<(SELECT MAX(id) FROM log)-500") suspend fun trimLog()
}

/**
 * Synced readings and the figures made from them, beside the sessions' own database. Everything here can be read
 * again from its source, so backups carry the finished figures (Snapshot) and not this file.
 *
 * Changing a table: raise the version and add a Migration to [MIGRATIONS]. There is no destructive fallback on
 * purpose: a missing migration must fail in the tests, never empty someone's data.
 */
@Database(entities = [RecordRow::class, CursorRow::class, RollupRow::class, DirtyRow::class, DayRow::class, LogRow::class], version = 1, exportSchema = true)
abstract class HealthStore : RoomDatabase() {
    abstract fun dao(): HealthDao
    companion object {
        const val NAME = "kadamm_health.db"
        val MIGRATIONS = arrayOf<Migration>()
        @Volatile private var one: HealthStore? = null
        @JvmStatic fun get(c: Context): HealthStore = one ?: synchronized(this) { one ?: Room.databaseBuilder(c.applicationContext, HealthStore::class.java, NAME).addMigrations(*MIGRATIONS).build().also { one = it } }
    }
}

fun HealthRecord.row() = RecordRow(pkg, id, metric.key, start, end, value, value2, startOffset, endOffset, device, modified, data)
fun RecordRow.record(): HealthRecord? = Metric.of(metric)?.let { HealthRecord(it, pkg, id, start, end, value, value2, startOffset, endOffset, device, modified, data) }
