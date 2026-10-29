# SwarmOS Benchmark Methodology

**Version**: 1.0  
**Last Updated**: 2026-10-30

> [!IMPORTANT]
> All benchmarks must accurately describe what was measured, the hardware used, the sample count, and the conditions. Do not omit retry counts or failures from reported results.

---

## Benchmark Types

### 1. Baseline (Single-Device)
- **Definition**: The coordinator executes all tasks locally, in sequence, using the bundled ML Kit OCR executor.
- **Purpose**: Establishes the performance floor against which swarm efficiency is compared.
- **Mode label**: `BASELINE`

### 2. Swarm
- **Definition**: The coordinator distributes tasks to one or more workers using the active scheduler policy. Workers execute OCR and return results.
- **Purpose**: Shows actual achieved parallelism and overhead on real hardware.
- **Mode label**: `SWARM`

---

## Required Measurements

| Metric | Source | How Measured |
|---|---|---|
| Total wall time | Coordinator monotonic clock | `System.currentTimeMillis()` delta from first task dispatch to last result acknowledgement |
| Worker execution time | Worker-reported `processingDurationMs` in `TASK_RESULT` | From TASK_START to result computed (local monotonic) |
| Transfer time | Coordinator: payload send → TASK_START received | Derived from event timestamps |
| Queue delay | QUEUED timestamp → OFFERED timestamp | Room entity field deltas |
| Retry count | `currentAttempt` field minus 1 per task | Direct from DB |
| Failure count | Tasks in state `FAILED` | DB query |
| Bytes transferred | Image file sizes | `inputSizeBytes` sum |
| Speedup ratio | `baseline_duration / swarm_duration` | `BenchmarkCalculator.calculateSpeedup()` |
| Throughput | `successful_tasks / total_seconds` | `BenchmarkCalculator.calculateThroughput()` |

> [!WARNING]
> Do not compute speedup across different input datasets, different scheduler versions, or when the swarm run had a different task count than the baseline. `BenchmarkCalculator.calculateSpeedup()` returns `null` for invalid comparisons (zero or negative durations).

---

## Standard Benchmark Procedure

1. **Warm up**: Run one discard OCR task before the timed run to load the model into memory. Record this as "warm-up", not as a sample.
2. **Input set**: Use the same image files for baseline and swarm runs. Use the synthetic benchmark document (`createSyntheticDocumentImage()`) for reproducible comparisons; use real documents for realistic evaluation.
3. **Repeat**: Run at least 3 repetitions per condition. Report median and range.
4. **Record conditions**: Android version, device model alias (not IMEI), app version, executor version, model hash, strategy name/version, number of workers, battery charging state.
5. **Do not compare across radically different conditions** without explicit disclosure.

---

## What We Do NOT Claim

- **Energy savings**: Battery percentage delta is not a reliable energy measurement instrument. SwarmOS does not claim energy savings without a calibrated measurement tool.
- **Statistical significance**: Do not claim p-value significance without appropriate test and sufficient repetitions (n ≥ 30 for most parametric tests).
- **Throughput superiority**: The swarm may be slower than single-device for small task counts due to transfer and coordination overhead. Report the break-even point honestly.
- **Accuracy claims**: OCR accuracy is not reported as a benchmark metric unless a ground-truth dataset is used. `accuracy = 95%` without ground truth is fabricated.

---

## CSV Export Fields

```
RunId, Timestamp, Mode, DatasetCount, TotalBytes, PeerCount, DurationMs,
SuccessCount, FailureCount, RetryCount, SpeedupRatio, ThroughputTasksPerSec, Conditions
```

The `Conditions` field is a free-text description including device aliases, scheduler strategy, model version, and any notable conditions (e.g., "low battery", "thermal throttling observed").

---

## Cross-Device Timing Note

When measuring end-to-end time across two devices, clocks may differ. **Use coordinator-observed wall time** (from coordinator's perspective, measuring from dispatch to acknowledgement) as the primary end-to-end metric. Use worker-reported `processingDurationMs` for execution-only time (worker's local clock, no cross-device dependency).
