# Mercato

Assistente intelligente per la spesa in italiano (Kotlin + Jetpack Compose, Material 3, Room, CameraX, WorkManager, Haze, Gemini 2.5 Flash).

## Build (debug) from a fresh clone

Requirements: JDK 17 or 21, Android SDK 36. Then run:

```bash
./gradlew assembleDebug
```

The build sets up two local files for you. Both stay out of git (see `.gitignore`):

1. **`app/google-services.json`** — the canonical place for this file. It holds Firebase API keys, so it is never committed. Put a copy in the project root *or* in `app/`: the `syncGoogleServicesJson` task copies the root file into `app/` automatically. In CI, set the `GOOGLE_SERVICES_JSON` secret (file path or content); the build writes it for you. Download the file from the Firebase console (Project settings > Your apps > `com.aistudio.spesabudget.vbnmzx`).
2. **`debug.keystore`** in the project root — the standard Android debug signing key. The `ensureDebugKeystore` task creates it on first build with the normal debug passwords (`android` / alias `androiddebugkey`). Delete it any time; the next build recreates it. Never commit it, and never use it for a public release.

If you prefer to create the debug key by hand:

```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Release builds are unchanged: they need `my-upload-key.jks` plus the `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (CI sets them from the cached `debug.keystore`). See `.github/workflows/android-release.yml`.

## Configurazione API Key

La chiave API di Gemini (`GEMINI_API_KEY`) viene iniettata in `BuildConfig.GEMINI_API_KEY` tramite Secrets Gradle Plugin (`.env` / Secrets panel di AI Studio; vedi `.env.example`).

> **Nota sulla sicurezza**: Qualsiasi chiave API inclusa in `BuildConfig` all'interno dell'APK resta estraibile tramite decompilazione dell'APK stesso. Come mitigazione minima, applica una restrizione Android (package name + SHA-1 del certificato di firma) nella Google Cloud Console. Per un rilascio pubblico in produzione che richieda sicurezza reale della chiave, sposta le chiamate a Gemini dietro un proxy backend autenticato.
