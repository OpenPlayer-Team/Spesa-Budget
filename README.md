# Mercato

Assistente intelligente per la spesa in italiano (Kotlin + Jetpack Compose, Material 3, Room, CameraX, WorkManager, Haze, Gemini 2.5 Flash).

## Configurazione API Key

La chiave API di Gemini (`GEMINI_API_KEY`) viene iniettata in `BuildConfig.GEMINI_API_KEY` tramite Secrets Gradle Plugin (`.env` / Secrets panel di AI Studio; vedi `.env.example`).

> **Nota sulla sicurezza**: Qualsiasi chiave API inclusa in `BuildConfig` all'interno dell'APK resta estraibile tramite decompilazione dell'APK stesso. Come mitigazione minima, applica una restrizione Android (package name + SHA-1 del certificato di firma) nella Google Cloud Console. Per un rilascio pubblico in produzione che richieda sicurezza reale della chiave, sposta le chiamate a Gemini dietro un proxy backend autenticato.
