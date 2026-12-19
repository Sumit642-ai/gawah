package com.gawah.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.gawah.app.core.Rule
import kotlinx.coroutines.flow.Flow

/**
 * What the app learned from the person's corrections (see CorrectionMemory): a rule and how many
 * papers showed it. Stored only on this phone, in its own small database, so the gold record's
 * database is never touched by it. "Forget what I taught" empties it.
 */
@Entity(tableName = "learned")
data class LearnedEntity(
    @PrimaryKey val id: String,
    val seen: Int,
    val updatedAt: Long,
)

@Dao
interface LearnedDao {
    @Query("SELECT * FROM learned")
    suspend fun all(): List<LearnedEntity>

    @Query("SELECT * FROM learned WHERE id = :id")
    suspend fun one(id: String): LearnedEntity?

    @Query("SELECT COUNT(*) FROM learned WHERE seen >= :minSeen")
    fun observeUsable(minSeen: Int): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(e: LearnedEntity)

    @Query("DELETE FROM learned")
    suspend fun clear()
}

@Database(entities = [LearnedEntity::class], version = 1, exportSchema = false)
abstract class LearnDb : RoomDatabase() {
    abstract fun learned(): LearnedDao

    companion object {
        @Volatile private var instance: LearnDb? = null
        fun get(context: Context): LearnDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LearnDb::class.java, "learned.db").build().also { instance = it }
        }
    }
}

/** Rules and how often each was seen. */
suspend fun LearnedDao.counts(): Map<Rule, Int> =
    all().mapNotNull { e -> Rule.fromId(e.id)?.let { it to e.seen } }.toMap()

/** One more paper showed each of these rules. */
suspend fun LearnedDao.saw(rules: Set<Rule>, now: Long) {
    for (r in rules) put(LearnedEntity(r.id(), (one(r.id())?.seen ?: 0) + 1, now))
}
