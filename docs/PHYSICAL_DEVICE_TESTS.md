# SwarmOS Physical Device Test Runbook

**Last Updated**: 2026-10-30  
**Minimum Devices Required**: 2 physical Android phones (Android 8.0+ / API 26+)  
**Full Demo Devices**: 3–5 phones with different performance classes preferred

> [!IMPORTANT]
> Emulator-only tests do **not** prove radio-based discovery or actual phone-to-phone transport. Physical device tests are required before declaring P0 complete.

---

## Pre-Test Setup

1. Install the debug APK on both devices:
   ```
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
2. Grant all required permissions on both devices (Bluetooth, Nearby Wi-Fi Devices).
3. Complete onboarding on both devices; set distinct aliases (e.g. "Phone-A-Coordinator", "Phone-B-Worker").
4. **Disable WAN internet** on both devices (Airplane Mode + enable Wi-Fi/Bluetooth manually, or use a Wi-Fi AP without internet). Verify internet is unreachable.
5. Ensure Google Play Services is installed (required for Nearby Connections SDK).

---

## Test Matrix

### TC-01: Basic Two-Device Discovery and Connection
1. Phone A: Tap "Create Swarm" → Create session.
2. Phone B: Tap "Join Swarm" → Start discovery.
3. Phone B sees Phone A in the discovered list.
4. Phone B taps "Connect" to Phone A.
5. **BOTH devices display matching authentication digits.**
6. Both users verify digits match and tap "Accept".
7. Phone A (coordinator) shows Phone B in the connected peers list.

**Pass criteria**: Both devices display the same auth digits; connection established.  
**Fail criteria**: Connection fails, digits don't match, no discovery.

---

### TC-02: Real Image OCR via Swarm
**Precondition**: TC-01 passed; WAN disabled.

1. Phone A: Tap "Add Batch" → Select 3–5 images from gallery.
2. Tasks appear in Queue with state QUEUED.
3. Coordinator dispatches tasks to Phone B.
4. Phone B processes OCR; Phone A receives results.
5. Results appear in Phone A's Results screen with extracted text.

**Pass criteria**: Real OCR text returned; tasks in SUCCEEDED state; results persisted in DB.  
**Fail criteria**: No text returned; tasks stuck in OFFERED/RUNNING.

---

### TC-03: Worker Disconnect During Task Execution
**Precondition**: TC-02 passed.

1. While a task is in RUNNING state on Phone B, force-stop Phone B's app or disable Bluetooth.
2. Phone A's coordinator detects peer disconnect.
3. The in-flight task returns to QUEUED state (retry attempt 2).
4. If a second worker is available, it is offered the task. Otherwise task is retried on next cycle.
5. After max attempts (3), task transitions to FAILED.

**Pass criteria**: Task eventually reaches QUEUED (requeued) or FAILED; no duplicate accepted results.  
**Fail criteria**: Task stuck in RUNNING; UI shows wrong state; duplicate result accepted.

---

### TC-04: Duplicate / Late Result Rejection
**Precondition**: Coordinator has accepted a result for a task.

1. Inject a duplicate TASK_RESULT message for the same taskId (via failure-injection or replay).
2. Coordinator responds with `RESULT_ACK(accepted=false, rejectionCode="duplicate_result")`.
3. Room constraint prevents second insertion.

**Pass criteria**: Second result rejected; DB has exactly one result per taskId.

---

### TC-05: Permission Denial Flow
1. Revoke Bluetooth/Nearby Wi-Fi permission.
2. Tap "Create Swarm".
3. App shows permission rationale and requests permission.
4. Deny again.
5. App shows error state; does not crash; "Create Swarm" button remains tappable.

**Pass criteria**: Graceful degradation, no crash.

---

### TC-06: Large / Corrupt Image Handling
1. Select a 15+ MiB image → rejected before transfer.
2. Select a non-image file → rejected by validator.
3. Select a rotated JPEG → EXIF correction applied before OCR.
4. Select a very low-quality image → OCR returns empty or partial text (acceptable).

**Pass criteria**: No crash; appropriate error states; no file from peer used as executable.

---

### TC-07: Session Stop and Cleanup
1. Active session with connected workers.
2. Coordinator taps "Stop Session".
3. `SESSION_STOP` sent to all workers.
4. Workers disconnect.
5. Temp files purged.
6. Room session state set to STOPPED.

**Pass criteria**: Clean shutdown; no lingering files in cache dir; all peers show disconnected.

---

### TC-08: Multi-Worker Batch (3+ devices)
**Precondition**: 3 or more physical devices available.

1. Start session on Phone A as coordinator.
2. Phone B and Phone C join as workers.
3. Dispatch a batch of 10 images.
4. Observe distribution across both workers.
5. Record timings per task and total wall time.
6. Run same batch in baseline (single device) and compare.

**Pass criteria**: Both workers receive and process tasks; real-device benchmark records both modes.

---

### TC-09: Baseline vs Swarm Benchmark Repeatability
1. Run Benchmark screen → "Run Benchmark" (baseline, peerCount=1).
2. With a worker connected, run again (swarm, peerCount=2).
3. Export benchmarks as CSV.
4. Verify speedup is calculated and honest (may be < 1.0 for single-task benchmark due to overhead).

**Pass criteria**: Both records stored; speedup calculated; CSV contains real numbers not placeholders.

---

### TC-10: App Background Behavior
1. Start session; dispatch tasks.
2. Move both apps to background.
3. Observe: foreground service notification visible; tasks continue if Android allows.
4. Return app to foreground; observe resumed state.

**Pass criteria**: Foreground service notification visible; no silent background work if service was killed.

---

## Device Verification Status

| Test | Status | Devices | Notes |
|---|---|---|---|
| TC-01: Discovery & Auth | ⏳ PENDING | — | Requires physical devices |
| TC-02: Image OCR Swarm | ⏳ PENDING | — | Requires physical devices |
| TC-03: Worker Disconnect | ⏳ PENDING | — | Requires physical devices |
| TC-04: Duplicate Result | ⏳ PENDING | — | Can partially test via unit test |
| TC-05: Permission Denial | ⏳ PENDING | — | Requires physical devices |
| TC-06: Large/Corrupt Image | ⏳ PENDING | — | Requires physical devices |
| TC-07: Session Stop | ⏳ PENDING | — | Requires physical devices |
| TC-08: Multi-Worker Batch | ⏳ PENDING | — | Requires 3+ physical devices |
| TC-09: Benchmark Repeatability | ⏳ PENDING | — | Requires physical devices |
| TC-10: Background Behavior | ⏳ PENDING | — | Requires physical devices |

**Current device count**: 0 physical devices attached to development machine.  
Physical device verification is a blocker for P0 completion sign-off.
