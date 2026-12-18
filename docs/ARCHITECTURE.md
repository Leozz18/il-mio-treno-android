# Architettura — Il mio treno (Android)

App Android nativa open source: orari e avvisi di viaggio basati sulle API pubbliche **Viaggiatreno** (Trenitalia/RFI). Sister project della PWA [il-mio-treno](https://github.com/Leozz18/il-mio-treno).

## Panoramica a strati

```
┌─────────────────────────────────────────────────────────┐
│  UI (Jetpack Compose)                                   │
│  MainActivity → AppRoot → Train / Departures / Settings │
│  ViewModels (UDF + StateFlow)                           │
└───────────────────────────┬─────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────┐
│  Domain                                                 │
│  TrainLogic (port 1:1 di js/logica.js)                  │
│  AlertEvaluator (cambio binario, 2 fermate, arrivo)     │
│  Models (kotlinx.serialization)                         │
└───────────────────────────┬─────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────┐
│  Data                                                   │
│  ViaggiatrenoApi (diretto → fallback Vercel)            │
│  TrainRepository / TripRepository / Preferences         │
│  DataStore (JSON) — sopravvive a process death          │
│  AndroidLocationRepository (GPS solo foreground)        │
└───────────────────────────┬─────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────┐
│  Background                                             │
│  TripMonitorService (FGS specialUse)                    │
│  TripNotificationRenderer (Live Updates / Compat)       │
│  AlertNotifier + canali + vibrazioni                    │
└─────────────────────────────────────────────────────────┘
```

**DI:** Koin (`di/AppModule.kt`).  
**Networking:** un solo `OkHttpClient` condiviso.

## Flusso “Modalità viaggio”

1. L’utente sceglie salita/discesa e avvia il viaggio.
2. Se serve, la UI chiede `POST_NOTIFICATIONS`.
3. `TripRepository.startTrip` persiste la sessione su DataStore e avvia `TripMonitorService`.
4. Il service:
   - mostra notifica **ongoing** (progresso salita→discesa, prossima fermata, binario, ritardo);
   - fa polling adattivo dell’andamento;
   - valuta gli avvisi con `AlertEvaluator`;
   - si ferma da solo a fine viaggio / stop utente (niente processi orfani).
5. Al rientro in app, lo stato viene dallo stesso repository: niente “reset” della UI.

## Polling adattivo

| Situazione | Intervallo tipico |
|------------|-------------------|
| ≤ 2 fermate alla discesa | ~30 s |
| 3–5 fermate | ~60 s |
| > 5 fermate | ~120 s |
| Errori di rete/API | backoff esponenziale + jitter (max ~5 min) |
| Offline | attesa lunga; ripresa via `ConnectivityManager.NetworkCallback` |

Niente wakelock inutili.

## Notifiche

| Canale | Uso |
|--------|-----|
| Viaggio in corso | Ongoing silenziosa + progress |
| Avvisi cambio binario | Alta priorità, vibrazione `[200,100,200]` |
| Avviso 2 fermate | Alta priorità, `[150,80,150]` |
| Avviso arrivo | Alta priorità / full-screen intent, `[400,150,400,150,600]` |

Su **API 36+** la ongoing tenta `Notification.ProgressStyle` (Live Updates) via reflection; sotto, `NotificationCompat` + barra di progresso.

## Privacy

- Nessun account, nessuna analytics di terze parti nel codice attuale.
- Posizione GPS resta sul dispositivo (serve solo a raffinare avanzamento / stazione vicina).
- I dati di circolazione arrivano da Viaggiatreno (diretto o proxy open source su Vercel).

## Struttura cartelle

```
app/src/main/java/it/ilmiotreno/app/
  domain/logic|model     # pura, testabile JVM
  data/network|prefs|repository
  service/               # FGS + AdaptivePoller
  notifications/
  ui/                    # Compose
  di/
benchmark/               # Macrobenchmark
docs/                    # analisi, QA, architettura
```

## Decisioni importanti

Dettaglio completo in [STEP0_ANALISI.md](STEP0_ANALISI.md). In sintesi:

- **FGS `specialUse`**: evita il tetto di durata di `dataSync` su Android 15+; APK fuori Play Store.
- **Niente Rust/UniFFI**: logica piccola, Kotlin basta.
- **compileSdk / targetSdk 35** con Live Updates via reflection per restare compatibili.
