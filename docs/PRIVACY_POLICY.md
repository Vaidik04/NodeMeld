# SwarmOS Privacy Policy

**Effective Date**: October 2026

SwarmOS is an open-source, on-device cooperative machine learning application designed to prioritize user privacy and offline agency.

### 1. No Cloud Storage or Remote Servers
SwarmOS has no backend, no cloud database, no user accounts, and no advertising or behavioral tracking SDKs. It does not send any telemetry, analytics, or error logs to the internet or any third party.

### 2. Local Peer-to-Peer Data Transfer
SwarmOS enables multiple nearby Android devices to distribute document image analysis tasks over local wireless connections (Wi-Fi Direct and Bluetooth) using Google Nearby Connections.
- **User Consent**: Transfers occur only after explicit user pairing and mutual authentication digit confirmation.
- **Scope**: Only user-selected document images are transferred to approved peer devices.
- **Ephemeral Storage**: Transferred files on worker devices are stored in private app storage and purged upon task completion, cancellation, or session termination.

### 3. Device Identifiers & Permissions
- SwarmOS uses session-scoped ephemeral peer IDs that change every session. It never queries or transmits hardware identifiers such as IMEI, phone number, MAC address, or Advertising ID.
- Nearby device permissions are used strictly for local device discovery and transfer.

### 4. Data Control
You retain full control over all processed data. All OCR results are saved locally in private device storage and can be searched, exported (as TXT or CSV), or permanently deleted at any time from the app settings.
