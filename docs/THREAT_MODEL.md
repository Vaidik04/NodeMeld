# SwarmOS Threat Model & Security Controls

## Threat Assumptions
Nearby peer devices must be treated as untrusted, potentially misconfigured, buggy, or malicious. An attacker may attempt:
1. **Arbitrary File Write / Path Traversal**: Supplying malicious filenames (e.g., `../../etc/hosts` or system paths) in task payloads.
2. **Resource Exhaustion (Denial of Service)**: Flooding coordinator or workers with gigantic images (gigapixel bombs, decompressed zip bombs), giant JSON envelopes, or excessive connection requests.
3. **Unauthorized Code Execution**: Injecting shell commands, APKs, or dynamic script bytecode masquerading as OCR tasks.
4. **Data Snooping & Silent Recruitment**: Attempting to pair invisibly without user presence, or intercepting payloads over the air.
5. **State Corruption & Replay**: Sending duplicate or out-of-order task results, falsifying attempt IDs, or replaying task completions from prior sessions.
6. **Information Leakage via Logs / Diagnostics**: Extracted confidential document text leaking into logcat or diagnostic reports.

## Mitigations & Security Controls

### 1. Zero Trust Filesystem Access
- **No Peer-Chosen Filenames**: Peer-supplied filenames, paths, and MIME types are completely ignored.
- **Local Ephemeral File Generation**: All received payloads are saved to app-private cache directory with cryptographically random UUID names (`task_in_{uuid}.tmp`).
- **Atomic Renaming**: Content is only moved to verified storage after hash verification and size validation.

### 2. Strict Input & Memory Caps
- **Metadata Message Hard Cap**: 16 KiB maximum for any control JSON envelope. Messages exceeding 16 KiB are dropped at transport boundary.
- **Image Byte Size Cap**: 15 MiB maximum raw file size.
- **Pixel Limit**: 40 Megapixels maximum decoded. Decoding uses `BitmapFactory.Options.inJustDecodeBounds` first to inspect dimensions.
- **Processing Copy Downscaling**: If longest edge exceeds 2,560 pixels, it is downscaled proportionally before OCR memory allocation.
- **Queue Bounds**: Max 100 images per batch, max 200 queued tasks, max 2 in-flight tasks per worker.

### 3. Mutual Explicit Authentication & Consent
- **No Invisible Pairing**: Advertising and discovery only activate upon deliberate user button press.
- **Mutual Auth-Digit Confirmation**: Google Nearby Connections displays 4-to-6 authentication digits derived from UKEY2 diffie-hellman key exchange. Both coordinator and worker users must visually confirm and tap "Accept". Auto-accept is forbidden.
- **Ephemeral Session Scoping**: Peer IDs are randomly generated per session. Hardware identifiers (IMEI, MAC, serial number, advertising ID) are never transmitted or accessed.

### 4. Cryptographic Integrity & Whitelist Execution
- **SHA-256 Checksums**: Both input images and returned OCR text are verified against declared SHA-256 hashes.
- **Strict Task Whitelist**: Only registered task types (`TASK_TYPE_OCR_MLKIT`) are accepted. Unknown task types trigger immediate `unsupported_task_type` rejection. Dynamic execution of code, bytecode, or arbitrary models is prohibited.

### 5. Data Privacy & Log Redaction
- **No Document Text in Logs**: Logging is restricted to structured event codes, state transitions, task IDs, and byte sizes. OCR text is strictly forbidden in logs.
- **Ephemeral Temp File Cleanup**: Temporary image copies are purged on completion, cancellation, failure, and at app startup recovery.
