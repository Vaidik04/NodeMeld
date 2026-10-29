# SwarmOS Architecture

> [!NOTE]
> This document describes the current implemented architecture. See `docs/ADR/` for decision records explaining why each choice was made.

## System Overview

SwarmOS is a native Android application that coordinates nearby phones into a cooperative, local-first edge-computing cluster for AI workflow tasks. It requires no cloud infrastructure for the core workflow.

```
┌─────────────────────────────────────────────────────┐
│                  SwarmOS App                         │
│  ┌────────────────┐      ┌────────────────────────┐  │
│  │ Coordinator    │◄────►│ Worker Engine           │  │
│  │ Engine         │      │ (on joining device)     │  │
│  └───────┬────────┘      └────────────┬───────────┘  │
│          │                            │               │
│  ┌───────▼────────────────────────────▼───────────┐  │
│  │       NearbyTransport (Nearby Connections)      │  │
│  └────────────────────────────────────────────────┘  │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────┐  │
│  │ Room Database│  │ ML Kit OCR   │  │ Preferences│  │
│  │ (SwarmDB v2) │  │ Executor     │  │ DataStore  │  │
│  └──────────────┘  └──────────────┘  └────────────┘  │
└─────────────────────────────────────────────────────┘
```

## Layer Responsibilities

### Transport Layer (`transport/`)
- `NearbyTransport` interface — abstracts all peer discovery, connection, and payload operations
- `NearbyConnectionsTransport` — production implementation using Google Nearby Connections SDK
- Events are serialized through a single `Channel<TransportEvent>` to prevent race conditions
- Byte payloads ≤16 KiB for control envelopes; file payloads for images

### Protocol Layer (`protocol/`)
- `Envelope` — typed, versioned wrapper for all control messages
- `ProtocolCodec` — JSON serialization via kotlinx.serialization with 16 KiB hard cap
- Typed payload classes: `HelloPayload`, `CapabilitiesPayload`, `TaskOfferPayload`, etc.
- `ProtocolLimits` and `ErrorCodes` — shared constants

### Domain Layer (`domain/`)
- `TaskStateMachine` — pure deterministic state transitions; no side effects
- `SchedulerPolicy` — eligibility filter + least-in-flight + round-robin tie-breaking
- `BenchmarkCalculator` — speedup ratio and throughput calculations with guard clauses

### Coordinator Engine (`coordinator/`)
- Manages session lifecycle, peer approval, task scheduling, and result validation
- Runs advertising, scheduler loop, and lease watcher on `Dispatchers.IO`
- Commits task+result atomically via `SwarmDatabase.commitAcceptedResult()`
- Sends `TASK_CANCEL` to worker when coordinator cancels an in-flight task

### Worker Engine (`worker/`)
- Manages discovery, connection, task acceptance, and local OCR execution
- Validates incoming file payloads by SHA-256 hash before executing
- Responds to `TASK_CANCEL` with `CANCEL_ACK`; removes pending offer immediately

### Execution Layer (`executor/`)
- `TaskExecutor` interface — stable contract for all task types
- `MlKitOcrExecutor` — bundled ML Kit Latin/Devanagari OCR
- `ExecutorRegistry` — allow-list of compiled-in executors; no runtime registration from peers

### Security Layer (`security/`)
- `HashUtils` — SHA-256 for file integrity and output verification
- `ImageValidator` — header-only validation (40MP limit, 15 MiB, dimension checks); EXIF rotation
- `TempFileManager` — UUID-named private files; purge on startup and session stop
- `SafeLogger` — redacted structured logging (no OCR text, no paths, 128-char truncation)

### Data Layer (`data/`)
- **Room v2** — Sessions, Peers, Tasks, Attempts, Results, Events, Benchmarks
- `MIGRATION_1_2` — adds `attempts` table non-destructively
- `OnConflictStrategy.ABORT` on result insertion prevents duplicate accepted results
- `DataStore<Preferences>` — user alias, opt-in flags, theme

### Presentation Layer (`presentation/`)
- Jetpack Compose + Material 3
- `MainActivity` — permission handling, navigation, auth-digit confirmation dialog
- All state flows from `StateFlow` / Room `Flow` — no mutable state in screens

## Threading Policy

| Operation | Dispatcher |
|---|---|
| Room DAO queries/inserts | `Dispatchers.IO` |
| ML Kit OCR | `Dispatchers.Default` |
| Nearby SDK callbacks | Background thread (via Channel) |
| UI state reads | Main thread (via `collectAsState`) |
| File copy/hash | `Dispatchers.IO` |

## Key Invariants

1. A task result with a duplicate `taskId` cannot be inserted (Room UNIQUE constraint).
2. A task already in a terminal state (`SUCCEEDED`, `FAILED`, `CANCELED`) is rejected by `TaskStateMachine` for further transitions.
3. Only allow-listed built-in executor types are executable; no peer-supplied code runs.
4. All temporary files use UUID-generated names; no peer-provided filenames are used.
5. Envelopes exceeding 16 KiB are rejected at both serialization and deserialization.
