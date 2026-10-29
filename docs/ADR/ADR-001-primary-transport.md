# ADR-001: Primary Peer-to-Peer Transport — Google Nearby Connections

**Date**: 2026-10-30  
**Status**: Accepted  
**Deciders**: SwarmOS project team

## Context

SwarmOS requires offline, direct peer-to-peer communication between nearby Android phones without a cloud intermediary. Several transport options were evaluated:

- Google Nearby Connections (Bluetooth + BLE + Wi-Fi, abstracted)
- Wi-Fi Aware (hardware/firmware dependent)
- Wi-Fi Direct (lower-level, complex lifecycle)
- NSD/mDNS (requires shared Wi-Fi AP)

## Decision

Use **Google Nearby Connections** (`play-services-nearby:19.3.0`) as the initial and primary transport, wrapped behind the `NearbyTransport` interface so the rest of the application has no direct dependency on the Google SDK.

Strategy: `Strategy.P2P_CLUSTER` — supports multiple bidirectional connections without a designated group owner.

## Rationale

1. Abstracts Bluetooth/BLE/Wi-Fi selection; Nearby Connections picks the best available radio automatically.
2. Provides encrypted communication per official documentation.
3. UKEY2-based authentication digits give the user a verifiable pairing confirmation step.
4. File and byte payload support covers both small control messages (≤16 KiB envelopes) and large image transfers.
5. Documented connection lifecycle and permission matrix.

## Consequences

- App requires `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` (API 31+) and `NEARBY_WIFI_DEVICES` (API 33+) permissions.
- Nearby Connections SDK may collect device/performance diagnostics per Google's usage policy. Privacy policy must disclose this. SwarmOS cannot claim "zero telemetry" while using this SDK.
- Byte payload limit is 32 KiB per official docs; file payloads are used for images.
- Experimental alternate transport adapters (Wi-Fi Aware, Wi-Fi Direct) are deferred to P2 research modules behind feature flags.

## Alternatives Considered

- **Wi-Fi Aware**: Optional hardware feature, not universally supported; deferred to P2.
- **Wi-Fi Direct**: More complex group-owner lifecycle; deferred to P2.
- **Custom BLE GATT**: Insufficient throughput for image transfer; excluded.
