# SwarmOS Privacy and Data Flow

**Last Reviewed**: 2026-10-30  
**Status**: Current for v1 implementation

> [!CAUTION]
> This document must be kept in sync with the actual application manifest, dependencies, and SDK behavior. Do not make privacy claims that exceed what is implemented.

---

## Data Flow Table

| Data Category | Source | Stored Locally | Transferred To | Retention | Delete Path | SDK Telemetry Note |
|---|---|---|---|---|---|---|
| User alias | User input (Settings) | DataStore Preferences | Advertised as Nearby endpoint name | Until changed | Settings > Clear All Data | None |
| Session metadata | App-generated | Room `sessions` table | Session ID shared with connected peers | Until Clear All | Settings > Clear All Data | None |
| Peer identifiers | Session-scoped ephemeral UUIDs | Room `peers` table | Exchanged in HELLO/CAPABILITIES envelopes | Until Clear All | Settings > Clear All Data | None |
| Worker capabilities | Probed at runtime | Room `capability_snapshot` (via peer entity) | Sent to coordinator in CAPABILITIES message | Until Clear All | Settings > Clear All Data | None |
| Selected images | User-selected via Photo Picker / SAF | App-private `/files/swarm_tasks/` | Sent via Nearby file payload to the **accepted worker only**, with user's explicit task dispatch | Until user deletes or Clear All | Results > Delete / Clear All | Nearby SDK may collect file-transfer performance metrics |
| OCR result text | Worker ML Kit execution | Room `results` table + coordinator RAM | Returned to coordinator via TASK_RESULT envelope (inline text, ≤16 KiB envelope limit) | Until user deletes result | Results > Delete individual / Clear All | None — text never sent to SwarmOS servers |
| Session events | App-generated | Room `session_events` table (redacted — no OCR text) | Not transferred | Until Clear All | Settings > Clear All Data | None |
| Benchmark records | App-measured | Room `benchmarks` table | User-initiated export only (CSV/JSON) | Until Clear All | Settings > Clear All Data | None |
| Attempt records | App-generated | Room `attempts` table | Not transferred | Until Clear All | Settings > Clear All Data | None |
| Temp files | Nearby file payload landing | App-private cache `/cache/swarm_tmp/` | Not transferred | Purged on startup and session stop | Automatic | None |
| Battery/thermal hints | Android OS APIs | Not persisted | Sent in CAPABILITIES if supported | Not persisted | N/A | None |
| Device hardware IDs | — | **Not collected** | **Not transferred** | — | — | Nearby SDK may collect device info per Google policy |
| Exact location | — | **Not collected** | **Not transferred** | — | — | Location permission used for Nearby on API ≤31 only |

---

## Nearby Connections SDK Notice

The Google Nearby Connections SDK documentation states that usage/performance metrics and device information may be collected to improve the SDK. This is controlled through the user's Google account usage/diagnostics settings.

**SwarmOS truthfully states**:
- The *SwarmOS application itself* does not send task content, OCR results, or selected images to SwarmOS-operated cloud infrastructure.
- The *Google Nearby SDK* embedded in the app may collect device/performance diagnostics per Google's own policy.
- Users can control Google diagnostics collection through their Google account settings.

**SwarmOS must not claim "zero telemetry" or "no data leaves the device"** while relying on any third-party SDK.

---

## Offline-First Conditions

The following must be verified before claiming offline operation:

| Requirement | Status |
|---|---|
| ML Kit OCR model bundled (not Play-Services delivered) | ✅ Verified — bundled `libmlkit_google_ocr_pipeline.so` |
| No mandatory SwarmOS backend | ✅ — No SwarmOS server in the app |
| Nearby Connections works without internet | ✅ — Uses local radios only |
| Google Play Services required (for Nearby SDK) | ⚠️ Play Services must be installed on device |
| Room database local | ✅ — SQLite, app-private |
| Photo Picker / SAF | ✅ — Reads user-selected files only |

---

## Embeddings and Model Updates (Future/P2)

If optional embedding or federated learning features are added:

- Embeddings may reveal information about source document content even without the original text.
- Model updates in federated learning may leak training data via gradient inversion attacks (with sufficient compute).
- These features must carry explicit user-visible disclaimers and be disabled by default.
