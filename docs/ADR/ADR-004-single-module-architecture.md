# ADR-004: Single-Module Architecture with Disciplined Package Boundaries

**Date**: 2026-10-30  
**Status**: Accepted

## Context

The spec recommends either a multi-module Gradle project or a single app module with disciplined package boundaries. Multi-module requires significant Gradle configuration investment.

## Decision

Use a **single `app` module** with the following package structure enforced by convention:

```
org.swarmos
├── coordinator/        # CoordinatorEngine
├── worker/             # WorkerEngine
├── data/
│   ├── local/          # Room DB, DAOs, Entities, PreferencesRepository
│   └── export/         # ExportUtils
├── domain/
│   ├── model/          # Domain models (Models.kt)
│   ├── benchmark/      # BenchmarkRunner, BenchmarkCalculator
│   ├── scheduler/      # SchedulerPolicy
│   └── statemachine/   # TaskStateMachine
├── executor/           # TaskExecutor interface, MlKitOcrExecutor, ExecutorRegistry
├── protocol/           # Protocol.kt (envelopes, payloads, codec)
├── security/           # HashUtils, ImageValidator, TempFileManager, SafeLogger
├── service/            # SwarmSessionService (foreground)
├── transport/          # NearbyTransport interface + NearbyConnectionsTransport
└── presentation/       # MainActivity, screens/, theme/
```

**Rules**:
- `presentation/` packages may only import `domain/`, `data/`, and application-level classes.
- `coordinator/` and `worker/` may import `domain/`, `data/`, `executor/`, `protocol/`, `security/`, `transport/`.
- No circular imports between packages.
- No networking, database, or ML Kit calls on the main thread.

## Consequences

- Simpler build setup; no cross-module dependency management.
- Package-level discipline must be enforced by code review rather than build system.
- If the codebase grows significantly, extraction to Gradle modules is the next step. An ADR will be written at that time.
