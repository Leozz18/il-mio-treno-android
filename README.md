# Il mio treno — Android

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-purple.svg)](https://kotlinlang.org/)
[![Platform](https://img.shields.io/badge/Android-8%2B-green.svg)](https://developer.android.com/)

App Android **open source** per seguire i treni in Italia: binario, ritardo, fermate e avvisi di discesa — anche a schermo bloccato.

Sister project della PWA: [Leozz18/il-mio-treno](https://github.com/Leozz18/il-mio-treno) · demo web: [il-mio-treno.vercel.app](https://il-mio-treno.vercel.app)

> **Disclaimer:** progetto indipendente. Non è affiliato a Trenitalia, RFI o Viaggiatreno. Usa API pubbliche di circolazione.

---

## Cosa fa

- Ricerca treno per numero (corsa del giorno), **binario in cifre grandi**, ritardo, fermate con orari programmati / previsti / effettivi
- Aggiornamento automatico; avviso + vibrazione se cambia il binario
- **Modalità viaggio**: scegli dove scendi → avviso a 2 fermate → avviso forte (full-screen) quando la prossima è la tua
- Notifica **persistente** in background con progresso del viaggio, prossima fermata, binario e ritardo
- Treni e stazione abituali salvati sul telefono
- Tabellone partenze per stazione
- GPS opzionale (solo in foreground) per raffinare posizione / stazione vicina

## Installazione APK

1. Scarica l’APK dalla [pagina Releases](../../releases) (quando pubblicata) oppure compilalo (sotto).
2. Sul telefono abilita **Installa app sconosciute** per l’app da cui apri il file.
3. Apri l’APK e conferma.

Via USB (debug attivo):

```powershell
adb install -r app-release.apk
```

Dopo l’install: concedi **notifiche**; su Nothing OS / CMF segui Impostazioni → guida batteria nell’app.

## Build da sorgente (Windows)

Requisiti: **JDK 17+**, Android SDK **35**.

```powershell
git clone https://github.com/Leozz18/il-mio-treno-android.git
cd il-mio-treno-android
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :app:testDebugUnitTest
```

APK: `app/build/outputs/apk/release/app-release.apk` (~2 MB con R8).

### Keystore release (opzionale)

```bash
keytool -genkeypair -v -keystore release.keystore -alias ilmiotreno \
  -keyalg RSA -keysize 2048 -validity 10000
```

`keystore.properties` (non committare):

```properties
storeFile=release.keystore
storePassword=...
keyAlias=ilmiotreno
keyPassword=...
```

## Architettura (in breve)

| Pezzo | Scelta |
|-------|--------|
| UI | Jetpack Compose Material 3, MVVM/UDF |
| DI | Koin |
| Rete | OkHttp → Viaggiatreno diretto, fallback proxy Vercel |
| Logica | `TrainLogic` = port 1:1 di `js/logica.js` |
| Stato | StateFlow + DataStore (anche dopo process death) |
| Background | Foreground Service `specialUse` + notifica ongoing |
| Android 16+ | Live Updates / ProgressStyle (fallback Compat sotto) |

Documentazione completa:

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — flussi, polling, notifiche, privacy
- [docs/STEP0_ANALISI.md](docs/STEP0_ANALISI.md) — API Viaggiatreno e modello dati
- [docs/MANUAL_QA.md](docs/MANUAL_QA.md) — checklist sul telefono
- [docs/BENCHMARK.md](docs/BENCHMARK.md) — prestazioni

## Permessi

| Permesso | Perché |
|----------|--------|
| Internet / rete | Orari Viaggiatreno |
| Notifiche | Viaggio in corso + avvisi |
| Vibrazione | Pattern distinti per gli avvisi |
| Foreground service | Monitoraggio viaggio in background |
| Full-screen intent | Avviso arrivo a schermo bloccato |
| Posizione (opzionale) | Solo foreground; senza GPS gli avvisi funzionano comunque |
| Ignora ottimizzazione batteria | Richiesta guidata (OEM aggressivi tipo Nothing) |

## Open source

- Licenza: **[MIT](LICENSE)**
- Come contribuire: **[CONTRIBUTING.md](CONTRIBUTING.md)**
- Issue e PR benvenute (bug, UX, test, traduzioni)

```text
app/src/main/java/it/ilmiotreno/app/
  domain/     # logica pura + modelli
  data/       # API, DataStore, repository
  service/    # FGS + polling adattivo
  notifications/
  ui/         # Compose
```

## Roadmap / limiti noti

- [ ] Screenshot e release GitHub ufficiali
- [ ] UI test Compose sui flussi principali
- [ ] Numeri Macrobenchmark su device reali
- [ ] Eventuale allineamento continuo con la PWA

## Privacy

Nessun account. Niente analytics di terze parti nel codice attuale. La posizione resta sul dispositivo. I dati di circolazione arrivano da Viaggiatreno (o dal proxy open source della PWA).
