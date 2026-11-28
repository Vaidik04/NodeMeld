package org.swarmos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionEntity)

    @Update
    suspend fun updateSession(session: SessionEntity)

    @Query("SELECT * FROM sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): SessionEntity?

    @Query("SELECT * FROM sessions ORDER BY createdAt DESC")
    fun getAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE state = 'ACTIVE' LIMIT 1")
    suspend fun getActiveSession(): SessionEntity?

    @Query("UPDATE sessions SET state = 'STOPPED', stoppedAt = :nowMs WHERE sessionId = :sessionId")
    suspend fun stopSession(sessionId: String, nowMs: Long)

    @Query("DELETE FROM sessions")
    suspend fun clearAllSessions()
}

@Dao
interface PeerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdatePeer(peer: PeerEntity)

    @Query("SELECT * FROM peers WHERE sessionId = :sessionId")
    fun getPeersForSession(sessionId: String): Flow<List<PeerEntity>>

    @Query("SELECT * FROM peers WHERE sessionId = :sessionId")
    suspend fun getPeersForSessionOnce(sessionId: String): List<PeerEntity>

    @Query("SELECT * FROM peers WHERE peerId = :peerId LIMIT 1")
    suspend fun getPeerById(peerId: String): PeerEntity?

    @Query("DELETE FROM peers WHERE sessionId = :sessionId")
    suspend fun deletePeersForSession(sessionId: String)

    @Query("DELETE FROM peers")
    suspend fun clearAllPeers()
}

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("SELECT * FROM tasks WHERE taskId = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun getTasksForSession(sessionId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getTasksForSessionOnce(sessionId: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE sessionId = :sessionId AND state = :state")
    suspend fun getTasksByState(sessionId: String, state: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE sessionId = :sessionId AND state IN ('QUEUED', 'OFFERED', 'ACCEPTED', 'RUNNING')")
    suspend fun getActiveTasks(sessionId: String): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE sessionId = :sessionId AND assignedPeerId = :peerId AND state IN ('OFFERED', 'ACCEPTED', 'RUNNING')")
    suspend fun getInFlightCountForPeer(sessionId: String, peerId: String): Int

    @Query("UPDATE tasks SET state = 'QUEUED', assignedPeerId = NULL, currentAttemptId = NULL, leaseDeadlineMs = 0, progressStage = 'REQUEUED', updatedAt = :nowMs WHERE sessionId = :sessionId AND state IN ('OFFERED', 'ACCEPTED', 'RUNNING')")
    suspend fun requeueUnfinishedTasks(sessionId: String, nowMs: Long): Int

    @Query("UPDATE tasks SET state = 'CANCELED', completedAt = :nowMs, updatedAt = :nowMs WHERE taskId = :taskId")
    suspend fun cancelTask(taskId: String, nowMs: Long)

    @Query("DELETE FROM tasks WHERE sessionId = :sessionId")
    suspend fun deleteTasksForSession(sessionId: String)

    @Query("DELETE FROM tasks")
    suspend fun clearAllTasks()
}

@Dao
interface ResultDao {
    // ABORT on conflict guarantees that if a result with the same taskId already exists,
    // the transaction fails and late/duplicate results cannot corrupt the database.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertResult(result: ResultEntity)

    @Query("SELECT * FROM results WHERE taskId = :taskId LIMIT 1")
    suspend fun getResultByTaskId(taskId: String): ResultEntity?

    @Query("SELECT * FROM results ORDER BY acceptedAt DESC")
    fun getAllResults(): Flow<List<ResultEntity>>

    @Query("SELECT * FROM results WHERE text LIKE '%' || :query || '%' ORDER BY acceptedAt DESC")
    fun searchResults(query: String): Flow<List<ResultEntity>>

    @Query("DELETE FROM results WHERE resultId = :resultId")
    suspend fun deleteResult(resultId: String)

    @Query("DELETE FROM results")
    suspend fun clearAllResults()
}

@Dao
interface SessionEventDao {
    @Insert
    suspend fun insertEvent(event: SessionEventEntity)

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getEventsForSession(sessionId: String): Flow<List<SessionEventEntity>>

    @Query("DELETE FROM session_events WHERE sessionId = :sessionId")
    suspend fun deleteEventsForSession(sessionId: String)

    @Query("DELETE FROM session_events")
    suspend fun clearAllEvents()
}

@Dao
interface BenchmarkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBenchmark(benchmark: BenchmarkRunEntity)

    @Query("SELECT * FROM benchmarks ORDER BY timestamp DESC")
    fun getAllBenchmarks(): Flow<List<BenchmarkRunEntity>>

    @Query("DELETE FROM benchmarks")
    suspend fun clearAllBenchmarks()
}

@Dao
interface AttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: AttemptEntity)

    @Update
    suspend fun updateAttempt(attempt: AttemptEntity)

    @Query("SELECT * FROM attempts WHERE taskId = :taskId ORDER BY attemptNumber ASC")
    suspend fun getAttemptsForTask(taskId: String): List<AttemptEntity>

    @Query("SELECT * FROM attempts WHERE attemptId = :attemptId LIMIT 1")
    suspend fun getAttemptById(attemptId: String): AttemptEntity?

    @Query("DELETE FROM attempts WHERE taskId = :taskId")
    suspend fun deleteAttemptsForTask(taskId: String)

    @Query("DELETE FROM attempts WHERE sessionId = :sessionId")
    suspend fun deleteAttemptsForSession(sessionId: String)

    @Query("DELETE FROM attempts")
    suspend fun clearAllAttempts()
}

@Dao
interface WorkflowDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDefinition(definition: WorkflowDefinitionEntity)

    @Query("SELECT * FROM workflow_definitions")
    fun getAllDefinitions(): Flow<List<WorkflowDefinitionEntity>>

    @Query("SELECT * FROM workflow_definitions WHERE workflowId = :id LIMIT 1")
    suspend fun getDefinition(id: String): WorkflowDefinitionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: WorkflowRunEntity)

    @Update
    suspend fun updateRun(run: WorkflowRunEntity)

    @Query("SELECT * FROM workflow_runs ORDER BY startedAt DESC")
    fun getAllRuns(): Flow<List<WorkflowRunEntity>>

    @Query("DELETE FROM workflow_runs")
    suspend fun clearAllRuns()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodeRuns(nodeRuns: List<WorkflowNodeRunEntity>)

    @Update
    suspend fun updateNodeRun(nodeRun: WorkflowNodeRunEntity)

    @Query("SELECT * FROM workflow_node_runs WHERE runId = :runId")
    fun getNodeRunsForRun(runId: String): Flow<List<WorkflowNodeRunEntity>>

    @Query("SELECT * FROM workflow_node_runs WHERE runId = :runId")
    suspend fun getNodeRunsForRunOnce(runId: String): List<WorkflowNodeRunEntity>
}

@Dao
interface SimulationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSimulation(simulation: SimulationRunEntity)

    @Query("SELECT * FROM simulations ORDER BY createdAt DESC")
    fun getAllSimulations(): Flow<List<SimulationRunEntity>>

    @Query("DELETE FROM simulations")
    suspend fun clearAllSimulations()
}

@Dao
interface FederatedDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRound(round: FederatedRoundEntity)

    @Query("SELECT * FROM federated_rounds ORDER BY roundNumber DESC")
    fun getAllRounds(): Flow<List<FederatedRoundEntity>>

    @Query("DELETE FROM federated_rounds")
    suspend fun clearAllRounds()
}
