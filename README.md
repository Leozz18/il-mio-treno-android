# Il mio treno (Android nativo)

Port Android nativo (Kotlin + Jetpack Compose) della PWA [il-mio-treno](https://github.com/Leozz18/il-mio-treno).

## Setup

Requisiti: JDK 17+, Android SDK 35, Android Studio Hedgehog+ o solo Gradle.

```bash
./gradlew :app:assembleDebug          # APK debug
./gradlew :app:assembleRelease        # APK release (R8 + shrink)
./gradlew :app:testDebugUnitTest      # test JVM
```

APK generati in:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

### Keystore release

```bash
keytool -genkeypair -v -keystore release.keystore -alias ilmiotreno \
  -keyalg RSA -keysize 2048 -validity 10000
```

Crea `keystore.properties` (già in `.gitignore`):

```properties
storeFile=release.keystore
storePassword=...
keyAlias=ilmiotreno
keyPassword=...
```

Senza keystore, la release viene firmata con la key debug (utile per test laterali).

## Architettura

- **UI**: Compose Material 3, MVVM/UDF, `collectAsStateWithLifecycle`
- **DI**: Koin
- **Rete**: un OkHttp client (HTTP/2, cache disco, timeout) + kotlinx.serialization  
  → chiamata diretta a Viaggiatreno, fallback su `https://il-mio-treno.vercel.app/api/treno`
- **Logica**: port 1:1 di `js/logica.js` in `TrainLogic` (test JVM in parità con `tests/logica.test.mjs`)
- **Stato**: `StateFlow` nei repository + DataStore (sopravvive a process death)
- **Background**: `TripMonitorService` foreground `specialUse` + notifica ongoing
- **Live Updates**: `TripNotificationRenderer` — su API 36+ tenta `Notification.ProgressStyle` (reflection), altrimenti `NotificationCompat` + progress bar

### Perché `specialUse` e non `dataSync`

Su Android 15+ `dataSync` ha un tetto di ~6 h / 24 h. L’app è distribuita come APK (non Play Store): `specialUse` evita interruzioni del monitoraggio viaggio. Dichiarato nel manifest con `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.

### Perché niente Rust

La logica pura è ~260 righe. Kotlin evita JNI/UniFFI, riduce APK e semplifica debug/test. Nessun vantaggio misurabile per UniFFI qui.

## Feature

- Ricerca treno, binario grande, ritardo, fermate (programmati / previsti / effettivi)
- Polling adattivo (~30 s vicino agli eventi, intervalli più larghi altrimenti, backoff+jitter sugli errori)
- Modalità viaggio + notifica persistente con progresso salita→discesa
- Avvisi: cambio binario, mancano 2 fermate, arrivo (full-screen intent dove consentito)
- Treni/stazione abituali persistenti, tabellone partenze
- GPS opzionale solo foreground
- Guida esenzione batteria (Nothing OS / CMF Phone 2 Pro) in Impostazioni

## Test e QA

Vedi `docs/STEP0_ANALISI.md`, `docs/MANUAL_QA.md`, `docs/BENCHMARK.md`.

```bash
./gradlew :app:testDebugUnitTest
# Macrobenchmark (device/emulatore connesso):
./gradlew :benchmark:connectedBenchmarkAndroidTest
```

Debug: LeakCanary + StrictMode (thread + VM) in `IlMioTrenoApp`.
