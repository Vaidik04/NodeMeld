package org.swarmos.domain.simulator

import org.swarmos.data.local.SimulationRunEntity
import org.swarmos.domain.model.SimWorkerProfile
import org.swarmos.domain.model.SimulationRun
import org.swarmos.domain.scheduler.SchedulerStrategy
import java.util.PriorityQueue
import java.util.Random
import java.util.UUID

data class SimulationParameters(
    val seed: Long = 42L,
    val workerCount: Int = 4,
    val taskCount: Int = 20,
    val taskSizeBytes: Long = 1_500_000L, // 1.5 MB typical document
    val baseExecutionTimeMs: Long = 800L,
    val baseTransferLatencyMs: Long = 200L,
    val workerFailureProbability: Double = 0.05,
    val strategy: SchedulerStrategy = SchedulerStrategy.LEAST_IN_FLIGHT,
    val maxRetries: Int = 3
)

sealed interface SimEvent : Comparable<SimEvent> {
    val virtualTimeMs: Long

    override fun compareTo(other: SimEvent): Int = virtualTimeMs.compareTo(other.virtualTimeMs)

    data class TaskReady(override val virtualTimeMs: Long, val taskId: Int) : SimEvent
    data class TaskTransferComplete(override val virtualTimeMs: Long, val taskId: Int, val workerIndex: Int, val attempt: Int) : SimEvent
    data class TaskExecutionComplete(override val virtualTimeMs: Long, val taskId: Int, val workerIndex: Int, val attempt: Int) : SimEvent
    data class ResultTransferComplete(override val virtualTimeMs: Long, val taskId: Int, val workerIndex: Int, val attempt: Int) : SimEvent
    data class TaskFailed(override val virtualTimeMs: Long, val taskId: Int, val workerIndex: Int, val attempt: Int, val isRetryable: Boolean) : SimEvent
}

/**
 * Pure Kotlin, deterministic virtual-time Digital Twin simulation engine.
 * Never sleeps real time; advances through discrete events with reproducible seed.
 */
class DigitalTwinSimulator {

    fun runSimulation(params: SimulationParameters): SimulationRun {
        val random = Random(params.seed)

        // Generate synthetic worker profiles with realistic heterogeneity
        val workers = List(params.workerCount) { index ->
            val speed = 0.8 + (random.nextDouble() * 0.6) // 0.8x to 1.4x relative speed
            val failureChance = (params.workerFailureProbability * (0.5 + random.nextDouble())).coerceIn(0.0, 0.4)
            SimWorkerProfile(
                alias = "Sim-Worker-${index + 1}",
                speedFactor = speed,
                failureRate = failureChance,
                maxInFlight = 2,
                latencyMeanMs = params.baseTransferLatencyMs + (random.nextInt(100) - 50)
            )
        }

        // Discrete-event PriorityQueue sorted by virtualTimeMs
        val eventQueue = PriorityQueue<SimEvent>()
        var virtualClock = 0L

        // Worker state tracking
        val workerInFlight = IntArray(params.workerCount) { 0 }
        val taskAttempts = IntArray(params.taskCount) { 0 }
        val taskCompleted = BooleanArray(params.taskCount) { false }
        val taskFailed = BooleanArray(params.taskCount) { false }

        var totalRetries = 0
        var totalFailures = 0
        var wastedWork = 0
        var rotationCursor = 0

        // Schedule all tasks as ready at virtual time 0
        for (i in 0 until params.taskCount) {
            eventQueue.add(SimEvent.TaskReady(virtualTimeMs = 0L, taskId = i))
        }

        val pendingTasks = ArrayDeque<Int>()

        fun tryDispatchPending() {
            while (pendingTasks.isNotEmpty()) {
                val nextTaskId = pendingTasks.first()

                // Check available workers
                val availableWorkerIndices = workers.indices.filter { workerInFlight[it] < workers[it].maxInFlight }
                if (availableWorkerIndices.isEmpty()) break

                pendingTasks.removeFirst()

                val chosenWorkerIndex = when (params.strategy) {
                    SchedulerStrategy.ROUND_ROBIN -> {
                        val idx = availableWorkerIndices[Math.floorMod(rotationCursor, availableWorkerIndices.size)]
                        rotationCursor++
                        idx
                    }
                    SchedulerStrategy.LEAST_IN_FLIGHT -> {
                        val minInFlight = availableWorkerIndices.minOf { workerInFlight[it] }
                        val tied = availableWorkerIndices.filter { workerInFlight[it] == minInFlight }
                        val idx = tied[Math.floorMod(rotationCursor, tied.size)]
                        rotationCursor++
                        idx
                    }
                    SchedulerStrategy.COST_AWARE -> {
                        // Pick worker with fastest projected speed and least in-flight queue
                        availableWorkerIndices.minByOrNull {
                            val waitEst = workerInFlight[it] * params.baseExecutionTimeMs
                            val execEst = (params.baseExecutionTimeMs / workers[it].speedFactor).toLong()
                            waitEst + execEst + workers[it].latencyMeanMs
                        } ?: availableWorkerIndices.first()
                    }
                }

                workerInFlight[chosenWorkerIndex]++
                taskAttempts[nextTaskId]++
                val attempt = taskAttempts[nextTaskId]

                // Event: task transfer complete
                val transferDuration = (workers[chosenWorkerIndex].latencyMeanMs * (0.8 + random.nextDouble() * 0.4)).toLong()
                eventQueue.add(
                    SimEvent.TaskTransferComplete(
                        virtualTimeMs = virtualClock + transferDuration,
                        taskId = nextTaskId,
                        workerIndex = chosenWorkerIndex,
                        attempt = attempt
                    )
                )
            }
        }

        // Main event loop
        while (eventQueue.isNotEmpty()) {
            val event = eventQueue.poll() ?: break
            virtualClock = event.virtualTimeMs

            when (event) {
                is SimEvent.TaskReady -> {
                    pendingTasks.add(event.taskId)
                    tryDispatchPending()
                }

                is SimEvent.TaskTransferComplete -> {
                    // Check if simulated network failure or worker disconnect occurs
                    val worker = workers[event.workerIndex]
                    val willFail = random.nextDouble() < worker.failureRate

                    if (willFail) {
                        eventQueue.add(
                            SimEvent.TaskFailed(
                                virtualTimeMs = virtualClock + 100L,
                                taskId = event.taskId,
                                workerIndex = event.workerIndex,
                                attempt = event.attempt,
                                isRetryable = true
                            )
                        )
                    } else {
                        // Execution duration scaled by worker speed factor
                        val execDuration = ((params.baseExecutionTimeMs / worker.speedFactor) * (0.85 + random.nextDouble() * 0.3)).toLong()
                        eventQueue.add(
                            SimEvent.TaskExecutionComplete(
                                virtualTimeMs = virtualClock + execDuration,
                                taskId = event.taskId,
                                workerIndex = event.workerIndex,
                                attempt = event.attempt
                            )
                        )
                    }
                }

                is SimEvent.TaskExecutionComplete -> {
                    // Result return
                    val returnTransfer = 40L + random.nextInt(30)
                    eventQueue.add(
                        SimEvent.ResultTransferComplete(
                            virtualTimeMs = virtualClock + returnTransfer,
                            taskId = event.taskId,
                            workerIndex = event.workerIndex,
                            attempt = event.attempt
                        )
                    )
                }

                is SimEvent.ResultTransferComplete -> {
                    workerInFlight[event.workerIndex] = (workerInFlight[event.workerIndex] - 1).coerceAtLeast(0)
                    taskCompleted[event.taskId] = true
                    tryDispatchPending()
                }

                is SimEvent.TaskFailed -> {
                    workerInFlight[event.workerIndex] = (workerInFlight[event.workerIndex] - 1).coerceAtLeast(0)
                    wastedWork++

                    if (event.isRetryable && event.attempt < params.maxRetries) {
                        totalRetries++
                        // Requeue with backoff delay
                        val backoff = event.attempt * 500L
                        eventQueue.add(
                            SimEvent.TaskReady(
                                virtualTimeMs = virtualClock + backoff,
                                taskId = event.taskId
                            )
                        )
                    } else {
                        totalFailures++
                        taskFailed[event.taskId] = true
                    }
                    tryDispatchPending()
                }
            }
        }

        val makespan = virtualClock.coerceAtLeast(1L)
        val completedCount = taskCompleted.count { it }
        val throughput = if (makespan > 0) (completedCount.toDouble() / (makespan.toDouble() / 1000.0)) else 0.0

        return SimulationRun(
            runId = UUID.randomUUID().toString(),
            seed = params.seed,
            strategyName = params.strategy.name,
            workerCount = params.workerCount,
            taskCount = params.taskCount,
            makespanVirtualMs = makespan,
            throughputTasksPerVirtualSec = String.format(java.util.Locale.US, "%.2f", throughput).toDouble(),
            retriesCount = totalRetries,
            failedTasksCount = totalFailures,
            wastedWorkCount = wastedWork
        )
    }

    fun toEntity(run: SimulationRun): SimulationRunEntity {
        return SimulationRunEntity(
            runId = run.runId,
            seed = run.seed,
            strategyName = run.strategyName,
            workerCount = run.workerCount,
            taskCount = run.taskCount,
            makespanVirtualMs = run.makespanVirtualMs,
            throughputTasksPerVirtualSec = run.throughputTasksPerVirtualSec,
            retriesCount = run.retriesCount,
            failedTasksCount = run.failedTasksCount,
            wastedWorkCount = run.wastedWorkCount,
            isSimulated = true,
            createdAt = run.createdAt
        )
    }
}

