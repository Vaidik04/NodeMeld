# SwarmOS Protocol Specification

**Protocol Version**: `1`  
**Wire Encoding**: UTF-8 JSON for control envelopes; Raw Byte/Stream/File for binary image and text payloads over Google Nearby Connections.  
**Control Message Hard Cap**: 16,384 bytes (16 KiB). Messages exceeding this cap are immediately rejected.

---

## 1. Envelope Structure
All control and signaling messages are wrapped in a typed `Envelope`:
```json
{
  "type": "HELLO | CAPABILITIES | TASK_OFFER | TASK_ACCEPT | TASK_REJECT | TASK_START | TASK_PROGRESS | TASK_RESULT | RESULT_ACK | TASK_CANCEL | CANCEL_ACK | HEARTBEAT | ERROR | SESSION_STOP",
  "messageId": "UUID string (cryptographically random)",
  "protocolVersion": 1,
  "sessionId": "UUID string (session-scoped)",
  "senderPeerId": "UUID string (session-scoped ephemeral)",
  "sentAt": 1729272000000,
  "payload": { ... }
}
```

### Validation Rules:
1. `protocolVersion` must match `1`. Mismatched versions trigger `protocol_incompatible` ERROR and session drop.
2. `sessionId` must strictly match the active local session. Mismatched sessions trigger `session_mismatch`.
3. `senderPeerId` must match the authenticated endpoint's verified peer ID.
4. Total serialized JSON length must be <= 16,384 bytes.

---

## 2. Message Types and Payload Schemas

### 2.1 HELLO
Sent immediately upon connection authentication to establish protocol and peer identity.
```json
{
  "alias": "Pixel 6 (Coordinator)",
  "appVersion": "1.0.0",
  "appVersionCode": 1,
  "role": "COORDINATOR | WORKER"
}
```

### 2.2 CAPABILITIES
Announces supported capabilities and worker limits.
```json
{
  "supportedTaskTypes": ["TASK_TYPE_OCR_MLKIT"],
  "supportedOcrScripts": ["LATIN", "DEVANAGARI"],
  "maxInputBytes": 15728640,
  "maxInputPixels": 40000000,
  "maxInFlightTasks": 2,
  "isAvailable": true,
  "batteryPercentHint": -1,
  "isThermalThrottledHint": false
}
```
*Note: If battery or thermal hints cannot be measured reliably via platform APIs, they are omitted or set to `-1` / `unknown`. Never fabricated.*

### 2.3 TASK_OFFER
Coordinator offers a task attempt to an eligible worker. The binary image payload follows separately as a Nearby file/stream payload.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "taskType": "TASK_TYPE_OCR_MLKIT",
  "inputSizeBytes": 2048500,
  "inputSha256": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "declaredWidthHint": 1920,
  "declaredHeightHint": 1080,
  "declaredMimeHint": "image/jpeg",
  "leaseDeadlineMs": 120000
}
```

### 2.4 TASK_ACCEPT
Worker confirms it accepted the task offer and is ready to receive/process the payload.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid"
}
```

### 2.5 TASK_REJECT
Worker rejects the offer with a documented reason code.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "reasonCode": "worker_busy | low_storage | unsupported_task_type | worker_paused | image_too_large"
}
```

### 2.6 TASK_START
Worker notifies coordinator that image receipt/hash validation succeeded and processing has begun.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "startedAt": 1729272005000
}
```

### 2.7 TASK_PROGRESS
Worker reports real, bounded status updates (no invented percentages).
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "stage": "RECEIVING | VALIDATING | EXECUTING_OCR | FINALIZING",
  "timestamp": 1729272007000
}
```

### 2.8 TASK_RESULT
Worker returns task execution outcome metadata.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "success": true,
  "outputSha256": "4b227777d4dd1fc61c6f884f48641d02b4d121d3fd328cb08b5531fcacdabf8a",
  "outputSizeBytes": 1420,
  "processingDurationMs": 842,
  "executorVersion": "MLKit-Text-16.0.1",
  "scriptUsed": "LATIN",
  "errorCode": null,
  "errorMessage": null
}
```
*The extracted text is transmitted as an accompanying verified payload, never embedded inside logcat.*

### 2.9 RESULT_ACK
Coordinator confirms durable Room database commit, or safe rejection for late/duplicate results.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "accepted": true,
  "rejectionCode": null
}
```

### 2.10 TASK_CANCEL
Coordinator requests cancellation of an active task.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid",
  "reason": "user_cancelled | session_stopping"
}
```

### 2.11 CANCEL_ACK
Worker confirms cancellation and confirms resources were reclaimed.
```json
{
  "taskId": "task-uuid",
  "attemptId": "attempt-uuid"
}
```

### 2.12 HEARTBEAT
Minimal liveness probe sent only when a task is actively running and no transport activity has occurred for 30s.
```json
{
  "timestamp": 1729272030000
}
```

### 2.13 ERROR
Non-sensitive error notification.
```json
{
  "code": "malformed_message",
  "description": "JSON decoding failed on envelope payload"
}
```

### 2.14 SESSION_STOP
Graceful session termination notification.
```json
{
  "reason": "user_stopped"
}
```

---

## 3. Error Code Catalog

| Error Code | Classification | Meaning / Action |
|:---|:---|:---|
| `protocol_incompatible` | Terminal | Peer protocol version differs from coordinator. Disconnect peer. |
| `unsupported_task_type` | Terminal | Worker does not support requested task type. Do not dispatch this task type to worker. |
| `payload_too_large` | Terminal | Input exceeds worker's advertised or global limit (15 MiB). Requeue or fail task. |
| `payload_hash_mismatch` | Retryable | Received file SHA-256 does not match declared hash. Discard temp file, retry attempt. |
| `input_invalid` | Terminal | Input file is corrupted or not a valid image format. Do not retry. |
| `image_too_large` | Terminal | Decoded dimensions exceed 40 Megapixels. Do not retry without downscaling. |
| `storage_low` | Retryable | Worker device storage is below safety threshold (<50 MB). Back off worker. |
| `worker_busy` | Retryable | Worker in-flight limit reached. Requeue task for later dispatch. |
| `worker_paused` | Retryable | Worker user temporarily paused tasks. Avoid worker until unpaused. |
| `ocr_failed` | Retryable | ML Kit execution threw an exception. Retry on another worker (up to attempt cap). |
| `ocr_script_unsupported`| Terminal | Image contains scripts unsupported by worker's bundled model. |
| `canceled` | Terminal | Task was cancelled by coordinator or user. Purge resources. |
| `lease_expired` | Retryable | Worker failed to acknowledge or return result within lease deadline. Requeue. |
| `session_mismatch` | Terminal | Peer message references an expired or unknown session ID. Discard. |
| `unknown_task` | Terminal | Message references a task ID not present in active queue. |
| `unknown_attempt` | Terminal | Message references an old or superseded attempt ID. |
| `duplicate_result` | Terminal | A valid result for this task ID was already committed. Safely drop late result. |
| `late_result` | Terminal | Result arrived after task was marked failed or cancelled. Safely discard. |
| `malformed_message` | Terminal | Envelope or payload failed strict schema deserialization. Drop message. |
| `rate_limited` | Retryable | Peer sent messages in excess of rate limit. Throttle communications. |
| `internal_error` | Retryable | Unhandled local exception. Log safe error code and clean up. |
