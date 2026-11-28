# SwarmOS
### Cooperative Intelligence on Nearby Phones

SwarmOS is an open-source, on-device native Android application that allows a small group of nearby Android phones to cooperate on real machine-learning workloads (bundled document-image OCR) over local wireless connections (Wi-Fi Direct and Bluetooth) with **zero WAN internet**, **zero cloud servers**, and **no accounts or tracking SDKs**.

---

## 1. Core Principles & Honesty Contract

- **Truthful Hardware & Real Code**: No simulated peers, no fake percentages, no canned OCR results, and no placeholder buttons. Every state transition is backed by real device events and persistent Room database transactions.
- **Air-Gapped & Ephemeral**: Document transfers occur strictly peer-to-peer using Google Nearby Connections (`P2P_CLUSTER`). Ephemeral session IDs protect device identities (no IMEI, MAC, or Advertising IDs accessed). Temporary images on worker devices are automatically purged upon task completion.
- **Mutual Authentication**: Both coordinator and worker users must visually verify and manually accept identical numeric authentication digits displayed on both screens before any data exchange begins.
- **Bundled ML Kit**: Bundled on-device Latin and Devanagari text recognition models run completely offline without post-installation downloads.

---

## 2. Architecture & Logical Layers

```
Presentation (Jetpack Compose Material 3)
   │
Coordinator / Worker Engines
   │
Task State Machine & Deterministic Scheduler
   │
Transport Pipeline (Google Nearby Connections P2P_CLUSTER)
   │
ML Kit Bundled OCR Executor & Image Validator
   │
Persistence & Storage (Room DB + App-Private Files + DataStore)
```

1. **Presentation**: 100% Jetpack Compose with Material 3, Dark/Light modes, edge-to-edge layouts, and accessible touch targets.
2. **Domain State Machine**: Pure, deterministic state machine enforcing valid transitions (`CREATED` → `QUEUED` → `OFFERED` → `ACCEPTED` → `RUNNING` → `SUCCEEDED`).
3. **Scheduler**: Deterministic capability-matching policy with least in-flight allocation and round-robin tie-breaking.
4. **Transport**: Google Nearby Connections wrapped behind a single-writer serialized event channel (`Channel<TransportEvent>`).
5. **Security & Limits**: 16 KiB metadata cap, 15 MiB image size cap, 40 Megapixel decode guard, 2,560px edge downscaling, and SHA-256 integrity checks.

---

## 3. Technology Stack

- **OS & SDK**: Android 8.0+ (minSdk 26, targetSdk 35, compileSdk 35).
- **Language**: Kotlin 2.0 with Kotlin Compose compiler.
- **Persistence**: Room Database with atomic transactions; DataStore Preferences.
- **ML Engine**: Bundled Google ML Kit Text Recognition (`com.google.mlkit:text-recognition:16.0.1`).
- **Transport**: Google Play Services Nearby Connections (`com.google.android.gms:play-services-nearby:19.3.0`).
- **Serialization**: Kotlinx Serialization JSON.
- **Build System**: Gradle 8.9 with checked-in wrapper and Version Catalog (`gradle/libs.versions.toml`).

---

## 4. Setup & Build Instructions

### Prerequisites
- JDK 17 (Java 17 LTS).
- Android SDK with platforms 34/35 and build-tools 34/35.
- Two physical Android phones (Android 8.0+) with Wi-Fi and Bluetooth enabled.

### Building Debug APK
```bash
./gradlew assembleDebug
```
The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### Running Unit Tests
```bash
./gradlew test
```

### Running Signed Release Build
Consult [`docs/SIGNED_RELEASE_GUIDE.md`](docs/SIGNED_RELEASE_GUIDE.md) for generating keystores and building release App Bundles (`./gradlew bundleRelease`).

---

## 5. Physical Two-Phone Verification Runbook

1. Install `app-debug.apk` on **Phone A** and **Phone B**.
2. Turn ON Bluetooth and Wi-Fi on both devices (WAN/Cellular internet can be OFF).
3. **Phone A**: Tap **Create Swarm** → Tap **Start Swarm Advertising**.
4. **Phone B**: Tap **Join Nearby Swarm** → Tap **Connect** when Phone A appears.
5. **Mutual Auth Digits**: Both devices display a 4-to-6 digit numeric pairing code. Visually confirm they match and tap **Accept & Connect** on both screens.
6. **Dispatch Batch**: On Phone A, tap **Add Tasks**, select 1–4 document images using the system Photo Picker, and tap **Dispatch Batch to Swarm**.
7. Observe real progress stages as images transfer and execute on Phone B via bundled ML Kit OCR.
8. View the extracted text in the **Results** screen on Phone A, search, or export as CSV.

---

## 6. Documentation

- [System Architecture](docs/ARCHITECTURE.md)
- [Architecture Decision Records](docs/ADR/ADR-001-primary-transport.md)
- [Threat Model & Security Controls](docs/THREAT_MODEL.md)
- [Wire Protocol Specification](docs/PROTOCOL.md)
- [Physical Device Tests](docs/PHYSICAL_DEVICE_TESTS.md)
- [Workflow DAG Engine](docs/WORKFLOW_DAG.md)
- [Digital Twin Simulator](docs/SIMULATOR.md)
- [Benchmark Methodology](docs/BENCHMARK_METHODOLOGY.md)
- [Google Play Store Checklist](docs/PLAY_STORE_CHECKLIST.md)
- [Signed Release Guide](docs/SIGNED_RELEASE_GUIDE.md)
- [Build & Verification Status](docs/BUILD_STATUS.md)
- [Privacy Policy](docs/PRIVACY_POLICY.md)
