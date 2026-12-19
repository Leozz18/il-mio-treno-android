# Il mio treno — Android

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF.svg)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg)](https://developer.android.com/jetpack/compose)

**App Android nativa open source** per seguire il tuo treno in tempo reale: binario, ritardo, fermate e avvisi di viaggio — con notifica persistente anche quando cambi app o blocchi lo schermo.

È la versione nativa della PWA [**il-mio-treno**](https://github.com/Leozz18/il-mio-treno) ([il-mio-treno.vercel.app](https://il-mio-treno.vercel.app)).

| | PWA (web) | Questa app (APK) |
|---|-----------|------------------|
| Installazione | Browser / “Aggiungi a schermata Home” | APK sideload |
| Background | Limiti del browser | Foreground Service + notifica ongoing |
| Dati orari | Viaggiatreno via proxy | Viaggiatreno diretto + stesso proxy di fallback |

---

## Cosa fa l’app

- **Cerca il treno** per numero (corsa del giorno), con **binario in grande**, ritardo e **elenco fermate** (orari programmati / previsti / effettivi distinti).
- **Aggiornamento automatico** (~30 s in viaggio, intervalli adattivi altrimenti).
- **Avviso + vibrazione** se il binario effettivo cambia.
- **Modalità viaggio**: scegli salita e discesa → avviso quando **mancano 2 fermate** → avviso forte quando **la prossima è la tua**.
- **Notifica persistente** con barra di progresso tra salita e discesa (Live Updates su Android 16+ dove disponibile).
- **Treni abituali** e **tabellone partenze** per stazione (salvati sul telefono).
- **GPS opzionale** (solo in foreground) per stazione vicina e raffinamento avvisi.
- Guida **esenzione batteria** per Nothing OS / CMF Phone 2 Pro in Impostazioni.

---

## Installazione APK (utenti)

### Da file (consigliato)

1. Scarica l’ultima release da [Releases](https://github.com/Leozz18/il-mio-treno-android/releases) (quando pubblicata) oppure compila tu (sotto).
2. Sul telefono: **Impostazioni → Installazione app sconosciute** → abilita per File / Chrome / ecc.
3. Apri l’APK e installa.
4. All’avvio: concedi **notifiche** e segui la guida batteria in **Impostazioni** nell’app.

### Con USB (adb)

```powershell
adb install -r app-release.apk
```

---

## Sviluppo — requisiti

| Strumento | Versione |
|-----------|----------|
| JDK | 17+ |
| Android SDK | API 35 (`compileSdk` / `targetSdk`) |
| Gradle | 8.11 (wrapper incluso) |

Opzionale: Android Studio Hedgehog o più recente.

### Windows — prima build

1. Clona il repo:

```powershell
git clone https://github.com/Leozz18/il-mio-treno-android.git
cd il-mio-treno-android
```

2. Crea `local.properties` (non committato):

```properties
sdk.dir=C\:\\Users\\TUO_UTENTE\\AppData\\Local\\Android\\Sdk
```

3. Compila e testa:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

APK debug: `app\build\outputs\apk\debug\app-debug.apk`  
APK release (R8, ~2 MB): `.\gradlew.bat :app:assembleRelease`

### Keystore per release firmata

```bash
keytool -genkeypair -v -keystore release.keystore -alias ilmiotreno \
  -keyalg RSA -keysize 2048 -validity 10000
```

File `keystore.properties` (in `.gitignore`):

```properties
storeFile=release.keystore
storePassword=...
keyAlias=ilmiotreno
keyPassword=...
```

---

## Architettura (sintesi)

- **UI**: Jetpack Compose Material 3, MVVM/UDF, Koin
- **Rete**: OkHttp + kotlinx.serialization → [Viaggiatreno](http://www.viaggiatreno.it/) diretto, fallback [`il-mio-treno.vercel.app`](https://il-mio-treno.vercel.app/api/treno)
- **Logica**: port **1:1** di `js/logica.js` in `TrainLogic` (35 test JVM)
- **Stato**: `StateFlow` + **DataStore** (sopravvive a process death)
- **Background**: `TripMonitorService` (FGS `specialUse`), `TripNotificationRenderer`

Dettaglio completo: **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**  
Analisi API e parità PWA: **[docs/STEP0_ANALISI.md](docs/STEP0_ANALISI.md)**

---

## Design system

Stile minimale: card con raggio **18 dp**, tipografia **Inter** subset latino+cifre (licenza OFL in `docs/licenses/Inter-OFL.txt`), cifre tabellari (`tnum`) su orari, ritardi e binario. Il file `res/font/inter_variable.ttf` è ridotto con `pyftsubset` (assi variabili e `tnum` conservati).

### Token

| Token | Ruolo |
|-------|--------|
| `SemanticColors.ok / warn / bad` | Stati fissi, indipendenti dal tema |
| `SemanticColors.accent` / `onAccent` | Progresso viaggio, chip, pulsante principale, accento notifica |
| `muted`, `line`, `card` | Gerarchia e superfici |
| `LocalEffectsEnabled` | Vetro sulle barre, se il dispositivo lo consente |

### Preset

- **Classico**: monocromatico originale
- **Colore dinamico**: Material You, solo Android 12+
- **Verde ferrovia**, **Blu notte**, **Ambra**, **Grafite**
- Modalità **chiaro / scuro / automatico** e **Nero AMOLED**
- Scelta salvata in DataStore (`AppearanceStore`), sezione **Aspetto** in Impostazioni

### Vetro

Effetto sperimentale solo su **TopAppBar** e **NavigationBar**, con [Haze](https://github.com/chrisbanes/haze) **1.5.4** (`hazeSource` + `hazeEffect`). Haze 2.x e il modulo `haze-glass` richiedono Compose più recente di questo progetto, quindi non sono usati.

Regole:

- Card binario e dati critici restano su superfici piene
- Tinta `HazeTint` con il colore di sfondo al **65%**, così il testo delle barre resta ≥ 4.5:1 anche nel caso peggiore (chiaro 7.1:1, scuro 5.8:1, AMOLED 6.4:1)
- Fallback a superficie semitrasparente sotto API 33, con risparmio energetico e con “rimuovi animazioni”; entrambi gli stati sono osservati a runtime
- Interruttore **Effetti grafici** in Impostazioni: acceso di default solo se API ≥ 33 e il device non è low-RAM
- Non applicare il vetro a card, timeline o targa binario
- Le barre di sistema seguono il tema effettivo dell’app (`ThemeMode` + AMOLED), non solo il tema di sistema

---

## Permessi Android (perché servono)

| Permesso | Motivo |
|----------|--------|
| `INTERNET` | Orari da Viaggiatreno |
| `ACCESS_NETWORK_STATE` | Pausa polling offline |
| `POST_NOTIFICATIONS` | Viaggio in corso e avvisi |
| `VIBRATE` | Cambio binario / discesa |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` | Monitoraggio viaggio in background |
| `USE_FULL_SCREEN_INTENT` | Avviso arrivo su lock screen (dove consentito) |
| `ACCESS_FINE_LOCATION` | GPS opzionale in foreground (stazione vicina, avvisi) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Schermata guidata per OEM aggressivi (Nothing/CMF) |

**Non** usiamo `ACCESS_BACKGROUND_LOCATION` di default: il GPS raffina gli avvisi quando l’app è usata o il service è attivo con notifica.

---

## Dati e disclaimer

I dati di circolazione provengono dalle **API pubbliche Viaggiatreno** (Trenitalia/RFI).  
**Il mio treno** non è affiliato a Trenitalia, RFI o Ferrovie dello Stato.  
Orari e binari possono essere errati o in ritardo rispetto al sistema ufficiale: verifica sempre in stazione.

La posizione GPS **resta sul dispositivo**; non inviamo coordinate a server proprietari (solo chiamate orarie come la PWA).

---

## Test e qualità

```bash
./gradlew :app:testDebugUnitTest          # logica + API + poller
./gradlew :benchmark:connectedBenchmarkAndroidTest   # serve device
```

- Checklist sul telefono: [docs/MANUAL_QA.md](docs/MANUAL_QA.md)
- Prestazioni / benchmark: [docs/BENCHMARK.md](docs/BENCHMARK.md)
- Debug: LeakCanary + StrictMode

---

## Roadmap / limiti noti

- [ ] Release GitHub con APK firmato in CI
- [ ] Macrobenchmark numerici su device reale (template in `benchmark/`)
- [ ] UI test Compose estesi
- [ ] Icona launcher dedicata (attualmente drawable treno)
- Traduzione UI: solo **italiano** (come la PWA)

---

## Contribuire

Leggi [CONTRIBUTING.md](CONTRIBUTING.md). Pull request benvenute.

---

## Licenza

[MIT](LICENSE) — Copyright (c) 2026 Il mio treno contributors.