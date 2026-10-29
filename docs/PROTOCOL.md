# SwarmOS Wire Protocol Specification

**Protocol Version**: 1  
**Serialization**: JSON via kotlinx.serialization  
**Transport**: Google Nearby Connections (byte payloads ≤ 16 KiB; file payloads for images)

---

## Envelope Format

Every control message is wrapped in a typed, versioned `Envelope`:

```json
{
  "type": "HELLO",
  "messageId": "<uuid>",
  "protocolVersion": 1,
  "sessionId": "<session-uuid>",
  "senderPeerId": "<session-scoped-peer-uuid>",
  "sentAt": 1729270000000,
  "payloadJson": "{...}"
}
```

**Hard limits**:
- Serialized envelope: **≤ 16 KiB** (enforced at both serialization and deserialization)
- `payloadJson`: must be valid JSON matching the declared message type
- Envelope + payload must fit within Nearby Connections byte payload limit (32 KiB)

---

## Message Types and Payloads

### HELLO
Sent immediately after a connection is established (both directions).

```json
{ "alias": "Pixel 7", "appVersion": "1.0.0", "appVersionCode": 1, "role": "COORDINATOR" }
```

> [!IMPORTANT]
> Workers send HELLO with `sessionId = "PENDING_SESSION_HANDSHAKE"` before they learn the session ID. The coordinator accepts HELLO messages regardless of the session ID field and responds with session-scoped messages. All subsequent messages from the worker use the session ID learned from the first `TASK_OFFER`.

### CAPABILITIES
Sent by workers after HELLO to advertise their execution capabilities.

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

### TASK_OFFER
Coordinator offers a task to a worker.

```json
{
  "taskId": "<uuid>",
  "attemptId": "<uuid>",
  "taskType": "TASK_TYPE_OCR_MLKIT",
  "inputSizeBytes": 1048576,
  "inputSha256": "<64-hex-chars>",
  "declaredWidthHint": 1920,
  "declaredHeightHint": 1080,
  "declaredMimeHint": "image/jpeg",
  "leaseDeadlineMs": 1729270015000
}
```

### TASK_ACCEPT
Worker accepts the offer and awaits the file payload.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>" }
```

### TASK_REJECT
Worker declines the offer.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>", "reasonCode": "worker_busy" }
```

### File Payload Transfer
After receiving `TASK_ACCEPT`, the coordinator sends the image using a **Nearby file payload**. The worker validates the received file's SHA-256 against `inputSha256` in the offer before execution.

### TASK_START
Worker signals execution has begun.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>", "startedAt": 1729270001000 }
```

### TASK_PROGRESS
Worker sends periodic stage updates.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>", "stage": "EXECUTING_OCR", "timestamp": 1729270003000 }
```

### TASK_RESULT
Worker returns the OCR result inline (text results are small).
```json
{
  "taskId": "<uuid>",
  "attemptId": "<uuid>",
  "success": true,
  "outputSha256": "<64-hex-chars>",
  "outputSizeBytes": 512,
  "processingDurationMs": 1234,
  "executorVersion": "MLKit-Text-16.0.1",
  "scriptUsed": "LATIN",
  "text": "Invoice #12345\nTotal: $500.00"
}
```

> [!NOTE]
> The coordinator verifies `SHA-256(text.toByteArray(UTF-8)) == outputSha256` before accepting. Hash mismatch triggers a retryable failure.

### RESULT_ACK
Coordinator acknowledges result acceptance or rejection.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>", "accepted": true, "rejectionCode": null }
```

### TASK_CANCEL
Coordinator requests cancellation of an in-flight task.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>", "reason": "canceled" }
```

### CANCEL_ACK
Worker confirms cancellation receipt.
```json
{ "taskId": "<uuid>", "attemptId": "<uuid>" }
```

### SESSION_STOP
Coordinator signals session termination to all workers.
```json
{ "reason": "user_stopped" }
```

### HEARTBEAT (optional)
```json
{ "timestamp": 1729270010000 }
```

### ERROR
```json
{ "code": "protocol_incompatible", "description": "..." }
```

---

## Task State Machine

```
CREATED → QUEUED → OFFERED → ACCEPTED → RUNNING → SUCCEEDED
                ↓         ↓          ↓          ↓
               REJECTED  (timeout) (timeout)  FAILED
                ↓
              QUEUED (retry, if attempts remain)
                ↓ (attempts exhausted)
              FAILED
              
Any non-terminal → CANCEL_REQUESTED → CANCELED
```

**Lease semantics**:
- `OFFERED` lease: 15 seconds (offer timeout)
- `ACCEPTED` lease: 20 seconds (accept-to-start timeout)
- `RUNNING` lease: 120 seconds (renewed on each TASK_PROGRESS)
- Lease expiry triggers `handleFailureOrTimeout(isRetryable=true)` → requeue if attempts remain

**At-least-once guarantee**: A worker may complete a task after the coordinator's lease expires. The coordinator checks for duplicate results via the `UNIQUE(taskId)` Room constraint and sends `RESULT_ACK(accepted=false, rejectionCode="duplicate_result")` for late arrivals.

---

## Error Codes

| Code | Retryable | Description |
|---|---|---|
| `protocol_incompatible` | No | Version mismatch |
| `unsupported_task_type` | No | Worker lacks executor |
| `payload_too_large` | No | Image exceeds limit |
| `payload_hash_mismatch` | Yes | Transfer corruption |
| `input_invalid` | No | File not found/unreadable |
| `input_corrupt` | No | Cannot decode image |
| `image_too_large` | No | Exceeds 40MP/15MiB |
| `worker_busy` | Yes | In-flight capacity full |
| `worker_paused` | Yes | Worker opted out |
| `ocr_failed` | Yes | ML Kit runtime error |
| `ocr_script_unsupported` | No | Script not bundled |
| `canceled` | No | User cancellation |
| `lease_expired` | Yes | Task lease timed out |
| `session_mismatch` | No | Wrong session ID |
| `duplicate_result` | No | Already accepted |
| `late_result` | No | Task already terminal |
| `malformed_message` | No | Cannot deserialize |
| `internal_error` | Yes | Unexpected exception |
