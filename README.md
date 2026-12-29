# Isai ML

Liquid-glass spatial music streaming app for Android, private companion Admin OS, Firebase Spark security rules, and Vercel-ready deep-link website (`music.loganathanm.in`).

Built by **Lokesh M** (`@loki.uiux`) & **Loganathan** · **Innovation Hacks** (`innovationhacks.in`).

## Repository Structure

| Folder | Description |
| --- | --- |
| `MOBILE_APP/PulseML_Android/` | **Isai ML** native Kotlin Multiplatform + Jetpack Compose Android app (`v1.12`, Build `#48`, package `com.innovationhacks.pulseml`). |
| `ADMIN_APP/PulseML_Admin/` | **Isai ML Admin** private command app (`v1.0.0`, package `com.innovationhacks.pulseml.admin`) — strict 2-UID lock, Biometric + PIN vault, Cloudinary uploads, live Updates / Doodles / Remote Flags / 5-Slot API Failover Pool / Wrapped Overrides. |
| `WEBSITE/` | Standalone Vercel-ready showcase & Android App Links handler (`music.loganathanm.in`) with `vercel.json` and `.well-known/assetlinks.json`. |
| `FIREBASE/` | Production `firestore.rules` (strict 2-UID `superadmin` lock), `firestore.indexes.json`, and `FREE_SETUP_GUIDE.md`. |
| `IMAGES/` | Transparent `Isai ML` wordmarks and app icons. |
| `VIDEOS/` | Reel caption & hashtag kit (`INSTAGRAM_CAPTIONS.txt`). |

> **Security Note:** Signing keystores (`*.jks`), `keystore.properties`, `local.properties`, compiled APKs (`*.apk`), and private server keys are intentionally excluded via `.gitignore`. Upload signed APKs (`IsaiML.apk` & `IsaiML_Admin.apk`) through **GitHub Releases**.

## Quick Setup

1. Follow [`FIREBASE/FREE_SETUP_GUIDE.md`](FIREBASE/FREE_SETUP_GUIDE.md) to publish `firestore.rules` to Firebase project `music-app-3acbb` and configure EmailJS Service ID live inside **Isai ML Admin**.
2. Deploy `WEBSITE/` to Vercel and attach `music.loganathanm.in` (so `/song/<id>` and `/invite/<code>` links open directly inside **Isai ML**).
3. To build locally, copy `MOBILE_APP/PulseML_Android/keystore.properties.example` to `keystore.properties`, supply your keystore & `local.properties` (`sdk.dir=...`), and run:
   ```powershell
   # User App
   cd MOBILE_APP/PulseML_Android
   .\gradlew.bat :app:assembleProdRelease '-Pbitchord.bundleWear=false' --no-daemon

   # Admin App
   cd ../../ADMIN_APP/PulseML_Admin
   .\gradlew.bat :app:assembleRelease --no-daemon
   ```

## License & Attribution

`MOBILE_APP/PulseML_Android/` is derived from open-source **BitChord** under **GPL-3.0** (`MOBILE_APP/PulseML_Android/LICENSE`). All corresponding modified source code is maintained here in compliance with GPL-3.0.
