# SwarmOS Digital Twin Simulator

**Status**: Implemented & Tested (Phase 7)  
**Package**: `org.swarmos.domain.simulator`

> [!WARNING]
> Simulation results are virtual-time discrete event estimates and are strictly isolated in Room (`simulations` table) with `isSimulated = true`. They are never combined with real physical-device benchmarks.

---

## 1. Purpose & Guarantees

The Digital Twin is a deterministic research simulation engine that models heterogeneous mobile swarms under repeatable virtual-time conditions without physical battery or network strain:

1. **Virtual Time Monotonicity**: No `Thread.sleep()` or real-time `delay()`; the engine processes events sorted in a `PriorityQueue<SimEvent>` by `virtualTimeMs`.
2. **Strict Seed Determinism**: Given identical `seed`, `workerCount`, `taskCount`, and `strategy`, the simulation produces identical makespans, throughput rates, and retry counts.
3. **Calibrated Heterogeneity**: Simulated worker nodes model distinct speed factors (0.8x to 1.4x), latency means (150–250ms), failure rates, and concurrency caps.

---

## 2. Supported Scheduler Policies

| Policy | Behavior in Simulator |
|---|---|
| `ROUND_ROBIN` | Rotates tasks sequentially through available eligible workers |
| `LEAST_IN_FLIGHT` | Dynamically dispatches to worker with lowest active task count |
| `COST_AWARE` | Evaluates $T_{\text{remote}} = T_{\text{wait}} + T_{\text{exec}} + T_{\text{latency}}$ and chooses optimal worker |

---

## 3. Metrics Computed

- **Makespan (Virtual ms)**: Total virtual clock time from time 0 to completion of final task.
- **Throughput (Tasks/Virtual Sec)**: $\text{completed\_tasks} / (\text{makespan} / 1000)$.
- **Retries**: Total retry attempts triggered by simulated transport dropouts or worker failures.
- **Failed Tasks**: Tasks that exhausted `maxRetries`.
- **Wasted Work**: In-flight computations discarded when a simulated worker drops out.
