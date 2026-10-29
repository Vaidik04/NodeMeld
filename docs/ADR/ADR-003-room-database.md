# ADR-003: Room as the Durable State Store

**Date**: 2026-10-30  
**Status**: Accepted

## Context

SwarmOS needs durable persistence for sessions, peers, tasks, attempts, results, events, and benchmarks. Data must survive process death and device restarts. The state machine requires atomic task+result commits to prevent duplicate accepted results.

## Decision

Use **Room** (`androidx.room:room-runtime:2.6.1`) as the sole structured data store. DataStore Preferences is used for small user settings only.

Schema versioning with explicit migrations is mandatory: a `MIGRATION_1_2` adds the `attempts` table added in v2.

## Rationale

1. Room provides compile-time SQL verification.
2. `Flow<List<...>>` DAOs integrate naturally with Compose `collectAsState`.
3. `withTransaction {}` provides atomic multi-table commits for the task+result acceptance pattern.
4. `OnConflictStrategy.ABORT` on `ResultDao.insertResult` enforces the unique task constraint at DB level.
5. Index on `results.taskId (UNIQUE)` prevents duplicate accepted results even if protocol-level checks are bypassed.

## Consequences

- Large binaries (images, model files) are **not** stored in Room; they are stored in app-private files with paths referenced by Room entities.
- Schema migrations must be additive and non-destructive. Destructive migrations are forbidden.
- `exportSchema = false` is used for now; exporting schema JSON and adding schema tests is a future hardening step.
