# NodeMeld

Offline peer-to-peer task execution and document OCR across nearby Android devices.

NodeMeld lets a small group of Android phones on the same Wi-Fi network or within Bluetooth/Wi-Fi Direct range share image-processing and OCR workloads without an internet connection or cloud backend. One phone acts as the coordinator and distributes tasks to nearby worker phones using leased, retry-safe jobs.

---

## How It Works

```
Jetpack Compose UI + ViewModels
        │
Coordinator / Worker Engines
        │
Task State Machine & Cost-Aware Scheduler
        │
Adaptive Transport (Nearby Connections P2P / E2EE NSD TCP)
        │
Bundled ML Kit OCR + Image / Text Executors
        │
Room Database + DataStore + App-Private Storage
```

- **Peer Discovery & Pairing**: Uses Google Nearby Connections (`P2P_CLUSTER`) by default, with an optional end-to-end encrypted (`ECDH P-256 + AES-256-GCM`) local Wi-Fi socket transport via NSD. Both devices must confirm matching pairing digits before transferring payloads.
- **On-Device Execution**: Runs bundled Google ML Kit Latin and Devanagari text recognition alongside local EXIF/bitmap normalization, text cleanup, and regex redaction—no post-install model downloads required.
- **Fault Tolerance**: Tasks move through a strict state machine with lease timeouts, SHA-256 input/output verification, duplicate-result rejection, and thermal/battery throttling via `PowerManager` and `BatteryManager`.
- **DAG Pipelines & Labs**: Includes a visual DAG workflow composer (validated with Kahn's topological sort), a discrete-event Digital Twin simulator, a FedAvg lab, and LaTeX benchmark export.

---

## Tech Stack

- **Android**: minSdk 26, targetSdk 35, Kotlin 2.0, Jetpack Compose (Material 3)
- **Persistence**: Room (schema v3 with migrations) and Preferences DataStore
- **ML**: Bundled ML Kit Text Recognition (`16.0.1`)
- **Networking**: Google Play Services Nearby Connections (`19.3.0`) + Android `NsdManager`
- **Build**: Gradle 8.9 wrapper, Version Catalog (`gradle/libs.versions.toml`), R8 minification on release

---

## Building & Running

Requires JDK 17 and Android SDK 35.

```bash
# Debug APK
./gradlew assembleDebug

# Unit tests
./gradlew testDebugUnitTest

# Lint check
./gradlew lintDebug

# Minified release APK (requires keystore.properties; see docs/SIGNED_RELEASE_GUIDE.md)
./gradlew assembleRelease
```

---

## Two-Device Quick Start

1. Install `app-debug.apk` on two Android phones and enable Wi-Fi and Bluetooth (mobile data/internet can be off).
2. On **Phone A**, open **Create Swarm** and start advertising.
3. On **Phone B**, open **Join Nearby Swarm** and tap **Connect** when Phone A is discovered.
4. Confirm the numeric pairing code matches on both screens and accept on each device.
5. On **Phone A**, tap **Add Tasks**, pick 1–4 document images, and dispatch the batch.
6. View, search, or export extracted text from the **Results** tab.

---

## Documentation

- [System Architecture](docs/ARCHITECTURE.md)
- [Architecture Decision Records](docs/ADR/ADR-001-primary-transport.md)
- [Wire Protocol](docs/PROTOCOL.md)
- [Threat Model](docs/THREAT_MODEL.md)
- [Workflow DAG Engine](docs/WORKFLOW_DAG.md)
- [Digital Twin Simulator](docs/SIMULATOR.md)
- [Benchmark Methodology](docs/BENCHMARK_METHODOLOGY.md)
- [Physical Device Tests](docs/PHYSICAL_DEVICE_TESTS.md)
- [Signed Release Guide](docs/SIGNED_RELEASE_GUIDE.md)
- [Google Play Checklist](docs/PLAY_STORE_CHECKLIST.md)
- [Build & Verification Status](docs/BUILD_STATUS.md)
- [Privacy Policy](docs/PRIVACY_POLICY.md)
