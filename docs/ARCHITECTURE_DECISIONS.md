# SwarmOS Architecture Decisions

## ADR 001: P2P Network Topology and Strategy Selection
- **Status**: Accepted
- **Context**: SwarmOS requires offline, nearby cooperative work among small groups of Android phones (1 coordinator, up to 4 workers) with no WAN internet, no cloud server, and no pre-existing infrastructure or shared router.
- **Decision**: Use Google Nearby Connections API with `Strategy.P2P_CLUSTER`.
- **Rationale**:
  - `P2P_CLUSTER` is an M-to-N mesh-like cluster strategy specifically optimized for small-group, ad-hoc connectivity where devices discover, connect, and exchange data at close range.
  - Unlike `P2P_STAR` (which strictly enforces a single hub that cannot easily form flexible multi-point pairings and requires rigid hub assignment upfront) and `P2P_POINT_TO_POINT` (which is strictly 1-to-1), `P2P_CLUSTER` allows arbitrary pairing topologies while maintaining high throughput and low latency over Wi-Fi Direct and Bluetooth.
  - For SwarmOS V1, the logical topology is coordinator-worker (hub-and-spoke in application logic), but utilizing `P2P_CLUSTER` under the hood gives robustness against device reconnection and dynamic role discovery.
- **Trade-offs**: Slightly higher battery consumption during multi-radio discovery than pure BLE beaconing, mitigated by strictly stopping discovery/advertising immediately upon session start or user cancellation.

## ADR 002: Bundled ML Kit Text Recognition for Offline Zero-Download OCR
- **Status**: Accepted
- **Context**: SwarmOS must function in full air-gap environments (no Wi-Fi internet, no cellular connection). Many ML solutions require downloading model weights post-install via Google Play Services.
- **Decision**: Depend on `com.google.mlkit:text-recognition:16.0.1` (bundled Latin) and optionally `com.google.mlkit:text-recognition-devanagari:16.0.1`.
- **Rationale**:
  - Bundled models package the weights directly within the APK.
  - Zero initial download or Google Play Services model-sync delay.
  - Verified on-device execution with deterministic inference offline.
- **Trade-offs**: Adds ~8–12 MB to APK size per script, which is an acceptable and honest engineering tradeoff for 100% offline air-gapped capability.

## ADR 003: Single-Writer Serialized Pipeline for Transport and Coordination
- **Status**: Accepted
- **Context**: Nearby Connections delivers callbacks across multiple internal binder threads (`onConnectionInitiated`, `onPayloadReceived`, `onPayloadTransferUpdate`, `onDisconnected`). Unsynchronized mutations cause race conditions, duplicate task allocations, and memory leaks.
- **Decision**: All transport callbacks are converted into immutable events sent over an unbuffered/bounded Kotlin `Channel<TransportEvent>`. A single coroutine loop (`EventLoop`) consumes and processes these events sequentially.
- **Rationale**:
  - Eliminates mutex deadlocks and shared mutable state hazards.
  - Pure state transitions in task coordination.
  - Deterministic testing and state replay.

## ADR 004: Pure Task State Machine & At-Least-Once Delivery with Idempotent Acceptance
- **Status**: Accepted
- **Context**: Wireless links in ad-hoc P2P are subject to RF interference, out-of-range drops, and process reclaims.
- **Decision**:
  - Explicit states: `CREATED`, `QUEUED`, `OFFERED`, `ACCEPTED`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCEL_REQUESTED`, `CANCELED`.
  - At-least-once delivery semantics: attempts are uniquely identified by UUID; the first valid result committed to Room wins (`UNIQUE(task_id)` constraint on results).
  - Any subsequent or duplicate results for an already-completed task are acknowledged with `duplicate_result` and safely discarded without corrupting state.
