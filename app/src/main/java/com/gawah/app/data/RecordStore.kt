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
import com.gawah.app.core.HomeRecord
import kotlinx.coroutines.flow.Flow
import java.io.File

/** The user's one saved record of their gold. Stored only on this phone. */
@Entity(tableName = "record")
data class RecordEntity(
    @PrimaryKey val id: Int = 1,
    /** Null means "Not sure". */
    val carat: Int?,
    val grossMg: Int,
    val stonesMg: Int,
    /** Purity the user typed from the hallmark photo, as a carat. */
    val hallmarkCarat: Int?,
    val photoPath: String?,
    val hallmarkPath: String?,
    val savedAt: Long,
) {
    fun toHomeRecord() = HomeRecord(
        carat = carat,
        grossMg = grossMg,
        stonesMg = stonesMg,
        caratFromHallmark = hallmarkPath != null && hallmarkCarat != null && hallmarkCarat == carat,
    )
}

@Dao
interface RecordDao {
    @Query("SELECT * FROM record WHERE id = 1")
    fun observe(): Flow<RecordEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(r: RecordEntity)

    @Query("DELETE FROM record")
    suspend fun clear()
}

@Database(entities = [RecordEntity::class], version = 1, exportSchema = false)
abstract class GawahDb : RoomDatabase() {
    abstract fun records(): RecordDao

    companion object {
        @Volatile private var instance: GawahDb? = null
        fun get(context: Context): GawahDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, GawahDb::class.java, "gawah.db").build().also { instance = it }
        }
    }
}

/** App-private folders. Nothing here is shared or backed up. */
object Files {
    fun photos(context: Context) = File(context.filesDir, "photos").apply { mkdirs() }
    fun scratch(context: Context) = File(context.cacheDir, "capture").apply { mkdirs() }
    fun newCapture(context: Context, prefix: String) = File(scratch(context), "$prefix-${System.currentTimeMillis()}.jpg")

    /** Moves a captured photo into the kept folder and returns its new path. */
    fun keep(context: Context, path: String?): String? {
        if (path == null) return null
        val src = File(path)
        if (!src.exists()) return null
        if (src.parentFile == photos(context)) return path
        val dst = File(photos(context), src.name)
        return if (src.renameTo(dst)) dst.path else src.copyTo(dst, overwrite = true).path.also { src.delete() }
    }

    fun delete(path: String?) { if (path != null) File(path).delete() }
}
