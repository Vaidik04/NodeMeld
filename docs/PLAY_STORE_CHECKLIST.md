# SwarmOS Google Play Store Submission Checklist

This document separates **Verified Policy Facts** from **Open Owner Decisions** and actions needed prior to Play Store release.

---

## 1. Verified Policy Facts (Android 14/15/16 Guidelines)

1. **Target API Level**:
   - Google Play policy requires apps to target API level 34+ (Android 14) or 35+ (Android 15) for new apps and updates.
   - SwarmOS targets `targetSdk = 35` and compiles against `compileSdk = 35`.
2. **Permissions Minimization**:
   - `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` are declared with `android:usesPermissionFlags="neverForLocation"` because SwarmOS does not derive user location from Bluetooth beacons.
   - `NEARBY_WIFI_DEVICES` is declared with `android:usesPermissionFlags="neverForLocation"`.
   - `ACCESS_FINE_LOCATION` is included with `android:maxSdkVersion="31"` for backwards compatibility on Android 8.0–11.
   - `READ_MEDIA_IMAGES` is avoided in favor of the modern system **Photo Picker** (`ActivityResultContracts.PickMultipleVisualMedia`), which requires zero storage permissions.
   - `MANAGE_EXTERNAL_STORAGE`, contacts, SMS, phone state, microphone are NOT declared.
3. **Foreground Service Declarations**:
   - SwarmOS V1 is kept strictly foreground-interactive. When the user stops the session or exits the app, active connections are cleanly severed.
   - If a background foreground service is added in future revisions, it requires the `dataSync` or `connectedDevice` foreground service type and must comply with user-visible task justification.
4. **Data Safety Section**:
   - **Data Collection**: None. No analytics, tracking SDKs, ad networks, or crash reporters.
   - **Data Transfer**: Explicitly state that document images and OCR text are transferred peer-to-peer to user-approved nearby devices over local Wi-Fi/Bluetooth, with zero cloud hops or server storage.
   - **Ephemeral & Local**: Data remains strictly on-device in app-private storage.
5. **Closed Testing Requirements**:
   - For personal developer accounts created after November 13, 2023, Google Play requires testing with at least 20 testers opted in for at least 14 days before applying for production access.

---

## 2. Open Owner Decisions
- [ ] **Application ID Confirmation**: Default provisional ID is `org.swarmos`. Owner must confirm package name uniqueness.
- [ ] **Privacy Policy Hosting**: Host the draft privacy policy (`docs/PRIVACY_POLICY.md`) at a public HTTPS URL and link in Play Console.
- [ ] **Store Graphics & Screenshots**: High-res app icon (512x512 PNG), Feature Graphic (1024x500 PNG), and real screenshots from at least two phone form factors.
- [ ] **Support Contact Email**: Provide a working developer contact email address.
