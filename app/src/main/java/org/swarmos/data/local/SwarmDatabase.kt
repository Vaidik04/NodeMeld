package org.swarmos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration from schema version 1 (no attempts table) to version 2 (adds attempts table).
 * Non-destructive: all existing data is preserved.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `attempts` (
                `attemptId` TEXT NOT NULL PRIMARY KEY,
                `taskId` TEXT NOT NULL,
                `sessionId` TEXT NOT NULL,
                `peerId` TEXT NOT NULL,
                `attemptNumber` INTEGER NOT NULL,
                `state` TEXT NOT NULL,
                `offeredAtMs` INTEGER NOT NULL,
                `acceptedAtMs` INTEGER,
                `startedAtMs` INTEGER,
                `completedAtMs` INTEGER,
                `leaseDeadlineMs` INTEGER NOT NULL,
                `transferBytes` INTEGER NOT NULL,
                `executionDurationMs` INTEGER NOT NULL,
                `failureCode` TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_attempts_taskId` ON `attempts` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_attempts_peerId` ON `attempts` (`peerId`)")
    }
}

/**
 * Migration from schema version 2 to 3:
 * Adds verificationLevel column to results table.
 * Adds workflow_definitions, workflow_runs, workflow_node_runs, simulations, and federated_rounds tables.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Add verificationLevel to results
        db.execSQL("ALTER TABLE `results` ADD COLUMN `verificationLevel` TEXT NOT NULL DEFAULT 'TRANSFER_VALIDATED'")

        // Workflow tables
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workflow_definitions` (
                `workflowId` TEXT NOT NULL PRIMARY KEY,
                `version` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `serializedJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workflow_runs` (
                `runId` TEXT NOT NULL PRIMARY KEY,
                `workflowId` TEXT NOT NULL,
                `state` TEXT NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `completedAt` INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workflow_node_runs` (
                `runId` TEXT NOT NULL,
                `nodeId` TEXT NOT NULL,
                `taskId` TEXT,
                `state` TEXT NOT NULL,
                `outputArtifact` TEXT,
                `failureCode` TEXT,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY (`runId`, `nodeId`)
            )
            """.trimIndent()
        )

        // Digital Twin simulation table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `simulations` (
                `runId` TEXT NOT NULL PRIMARY KEY,
                `seed` INTEGER NOT NULL,
                `strategyName` TEXT NOT NULL,
                `workerCount` INTEGER NOT NULL,
                `taskCount` INTEGER NOT NULL,
                `makespanVirtualMs` INTEGER NOT NULL,
                `throughputTasksPerVirtualSec` REAL NOT NULL,
                `retriesCount` INTEGER NOT NULL,
                `failedTasksCount` INTEGER NOT NULL,
                `wastedWorkCount` INTEGER NOT NULL,
                `isSimulated` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )

        // Federated learning table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `federated_rounds` (
                `roundNumber` INTEGER NOT NULL PRIMARY KEY,
                `modelVersion` INTEGER NOT NULL,
                `participatingPeers` INTEGER NOT NULL,
                `weightsJson` TEXT NOT NULL,
                `meanLoss` REAL NOT NULL,
                `timestamp` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [
        SessionEntity::class,
        PeerEntity::class,
        TaskEntity::class,
        AttemptEntity::class,
        ResultEntity::class,
        SessionEventEntity::class,
        BenchmarkRunEntity::class,
        WorkflowDefinitionEntity::class,
        WorkflowRunEntity::class,
        WorkflowNodeRunEntity::class,
        SimulationRunEntity::class,
        FederatedRoundEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SwarmDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao
    abstract fun peerDao(): PeerDao
    abstract fun taskDao(): TaskDao
    abstract fun attemptDao(): AttemptDao
    abstract fun resultDao(): ResultDao
    abstract fun sessionEventDao(): SessionEventDao
    abstract fun benchmarkDao(): BenchmarkDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun simulationDao(): SimulationDao
    abstract fun federatedDao(): FederatedDao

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
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
