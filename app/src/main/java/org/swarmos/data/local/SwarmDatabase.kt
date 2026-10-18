package org.swarmos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [
        SessionEntity::class,
        PeerEntity::class,
        TaskEntity::class,
        ResultEntity::class,
        SessionEventEntity::class,
        BenchmarkRunEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SwarmDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao
    abstract fun peerDao(): PeerDao
    abstract fun taskDao(): TaskDao
    abstract fun resultDao(): ResultDao
    abstract fun sessionEventDao(): SessionEventDao
    abstract fun benchmarkDao(): BenchmarkDao

    /**
     * Atomically commits a task result and marks the task as SUCCEEDED in one single database transaction.
     * If the task already has a result (enforced by UNIQUE(taskId) on results table),
     * the transaction will fail, preventing duplicate results.
     */
    suspend fun commitAcceptedResult(result: ResultEntity, updatedTask: TaskEntity) {
        withTransaction {
            resultDao().insertResult(result)
            taskDao().updateTask(updatedTask)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SwarmDatabase? = null

        fun getInstance(context: Context): SwarmDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SwarmDatabase::class.java,
                    "swarmos.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
