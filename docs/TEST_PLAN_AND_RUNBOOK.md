# SwarmOS Test Plan & Two-Phone Runbook

This document details the complete test suite (unit, integration, and UI) and provides a step-by-step physical verification runbook for testing on two Android phones.

---

## 1. Automated Unit Test Coverage Matrix

1. **State Machine Transitions (`TaskStateMachineTest`)**:
   - `CREATED` -> `QUEUED` -> `OFFERED` -> `ACCEPTED` -> `RUNNING` -> `SUCCEEDED`.
   - Requeue transitions on lease timeout or worker disconnect.
   - Terminal state immutability (no transitions out of `SUCCEEDED`, `FAILED`, `CANCELED`).
   - Idempotent duplicate result rejection (`duplicate_result`).
   - Late result arriving after cancellation/timeout (`late_result`).
2. **Scheduler & Allocation (`SchedulerTest`)**:
   - Worker eligibility filter (connected, authenticated, supports `TASK_TYPE_OCR_MLKIT`, not paused, below in-flight limit).
   - Least in-flight worker selection.
   - Round-robin tie breaker with persisted cursor.
   - Human-readable selection reason generation.
3. **Protocol Envelopes & Security (`ProtocolSerializationTest`)**:
   - Serialization and deserialization of all 14 message types.
   - Rejection of oversized envelopes (>16 KiB).
   - Validation of SHA-256 hashes.
   - Unknown JSON fields safely ignored.
4. **Input Image Validation & Resizing (`ImageValidatorTest`)**:
   - Image format content inspection (JPEG, PNG, WEBP).
   - Maximum file size enforcement (15 MiB).
   - Maximum megapixel guard (40 MP).
   - Downscaling proportionally when longest edge > 2,560 px.
5. **Benchmark Math & Metric Integrity (`BenchmarkCalculatorTest`)**:
   - Speedup ratio calculation (`baselineMs / swarmMs`).
   - Guard against divide-by-zero or negative duration.
   - Honest reporting of slowdowns (< 1.0x).
   - Throughput tasks-per-second calculation.
6. **CSV Export Escaping (`ExportEscapingTest`)**:
   - Proper RFC 4180 quotation of multiline text, commas, and quotes.

---

## 2. Physical Two-Phone Verification Runbook

### Prerequisites:
- Device A (Phone 1) and Device B (Phone 2) running Android 8.0+ (API 26 to 35/36).
- Wi-Fi and Bluetooth turned ON on both devices (no internet connection required).
- Airplane mode with Wi-Fi + Bluetooth enabled can be used to simulate complete offline air-gap.

### Step 1: Onboarding & Permissions
1. Install and launch `SwarmOS` on Phone A and Phone B.
2. Verify onboarding screens explain that SwarmOS works offline over nearby wireless links.
3. On prompt, grant Nearby Devices / Bluetooth permissions and Location (if required on Android 11 or lower).
4. Verify denying a permission displays an educational rationale and a "Retry" button.

### Step 2: Session Creation & Discovery
1. Phone A: Tap **Create Swarm**. Sets alias as "Coordinator-A". Tap **Start Advertising**.
2. Phone B: Tap **Join Swarm**. Sets alias as "Worker-B". Tap **Start Discovery**.
3. Phone B should discover Phone A within 5–15 seconds and display Phone A's card.
4. Tap **Connect** on Phone B.

### Step 3: Mutual Auth-Digit Confirmation
1. A dialog appears on both Phone A and Phone B displaying a 4-to-6 digit authentication code.
2. Verify the numbers match on both screens.
3. Tap **Confirm & Accept** on both devices.
4. Verify connection transitions to `Connected & Authenticated`.
5. Verify both devices enter the **Live Swarm Room**. Phone A displays Phone B as an active worker with 0 active jobs.

### Step 4: Single Task OCR Dispatch
1. On Phone A (Coordinator), tap **Add Tasks / Select Images**.
2. Select 1 document image containing text.
3. Review the Batch Creation screen. Verify image size, preview, and target worker allocation are displayed truthfully.
4. Tap **Dispatch Batch**.
5. Observe Phone A: Task moves from `QUEUED` -> `OFFERED` -> `RUNNING (Worker-B)`.
6. Observe Phone B: Real ML Kit OCR runs locally. Progress stages update truthfully.
7. Observe Phone A: Result returns, SHA-256 verified, committed to Room.
8. Tap the task to view the extracted OCR text and duration.

### Step 5: Multi-Worker & Multi-Task Batch Dispatch
1. Connect a third phone (Phone C) if available, or dispatch a batch of 4 images to Phone B.
2. Verify that in-flight limit (e.g. 2 concurrent) is respected.
3. Verify tasks are scheduled fairly and completed sequentially or concurrently without race conditions.

### Step 6: Disconnect & Fault Recovery Test
1. Start a batch of 3 large images.
2. While a task is in state `RUNNING` on Phone B, toggle Bluetooth/Wi-Fi OFF on Phone B (or force quit the app).
3. Observe Phone A: Connection to Phone B drops. The unfinished task lease expires or detects disconnect.
4. Verify Phone A automatically requeues the task instead of claiming failure or getting stuck.
5. If coordinator worker toggle is ON, Phone A processes the task locally, or holds it until a worker reconnects.

### Step 7: Export & History Deletion
1. In Results screen, tap **Export All**.
2. Export as CSV. Open in a spreadsheet app and verify all columns and multiline OCR text are escaped properly.
3. Tap **Clear History**. Confirm warning dialog. Verify Room database rows and private temp files are deleted.
