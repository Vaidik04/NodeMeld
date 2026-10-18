# SwarmOS Signed Release Build Guide

> [!WARNING]
> Never commit keystores, signing passwords, or keys to version control. The release signing configuration should always use environment variables or a local `keystore.properties` file ignored by Git.

---

## 1. Generating a Release Keystore
Run the following standard keytool command (available in JDK 17):
```bash
keytool -genkey -v -keystore swarmos-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias swarmos
```

---

## 2. Configure `keystore.properties` (Locally Only)
Create `keystore.properties` in your project root (ensure it is in `.gitignore`):
```properties
storeFile=/path/to/swarmos-release.jks
storePassword=YourStorePassword
keyAlias=swarmos
keyPassword=YourKeyPassword
```

---

## 3. Building the Release Android App Bundle (AAB)
To generate the release bundle for Google Play:
```bash
./gradlew bundleRelease
```
The resulting signed AAB will be output to:
`app/build/outputs/bundle/release/app-release.aab`

To build an unsigned/testing release APK:
```bash
./gradlew assembleRelease
```
Output APK:
`app/build/outputs/apk/release/app-release-unsigned.apk`
