# Contribuire a Il mio treno (Android)

Grazie per voler collaborare. Questo progetto è **open source** (licenza MIT).

## Prima di aprire una PR

1. Apri una [issue](../../issues) per bug o feature non banali.
2. Fork + branch da `main` (`feat/...`, `fix/...`, `docs/...`).
3. Mantieni la **parità di comportamento** con la PWA dove possibile:  
   [Leozz18/il-mio-treno](https://github.com/Leozz18/il-mio-treno) — in particolare `js/logica.js`.
4. Aggiungi o aggiorna i **test JVM** se tocchi la logica (`TrainLogic`, `AlertEvaluator`, `AdaptivePoller`, parsing API).
5. Esegui:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

## Stile

- Kotlin idiomatico, niente lavoro pesante sul main thread.
- UI in italiano (come la PWA).
- Nessun secret nel repo (`keystore.properties`, `*.jks`, API key).
- Non aggiungere dipendenze senza motivarle nel PR.

## Cosa non fare

- Non richiedere `ACCESS_BACKGROUND_LOCATION` di default.
- Non rimuovere il fallback sul proxy Vercel senza alternativa.
- Non sostituire `specialUse` con `dataSync` senza discutere i limiti Android 15+.

## Documentazione utile

| File | Contenuto |
|------|-----------|
| [README.md](README.md) | Panoramica, build, installazione |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Architettura e flussi |
| [docs/STEP0_ANALISI.md](docs/STEP0_ANALISI.md) | API Viaggiatreno e logica PWA |
| [docs/MANUAL_QA.md](docs/MANUAL_QA.md) | Checklist sul telefono |
| [docs/BENCHMARK.md](docs/BENCHMARK.md) | Prestazioni |

## Codice di condotta

Sii rispettoso. Issue e PR devono restare utili e civilizzate; niente spam né contenuti offensivi.
