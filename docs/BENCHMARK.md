# Prestazioni e benchmark

## Build

| Variante | Dimensione tipica | Note |
|----------|-------------------|------|
| debug | ~19 MB | LeakCanary, non minificato |
| release | 2 843 283 B → 2 461 231 B | subset Inter latino+cifre (`pyftsubset`); font 876 576 B → 141 984 B |

## Cosa è già in progetto

- **Baseline Profiles** (plugin + modulo `:benchmark`)
- **R8 / minify / shrinkResources** su release
- **SplashScreen API**
- **LeakCanary** (debug) + **StrictMode** thread/VM in `IlMioTrenoApp`
- Macrobenchmark stub: `StartupBenchmark`, `ScrollBenchmark`

## Come misurare su device

```bash
./gradlew :app:assembleBenchmark
./gradlew :benchmark:connectedBenchmarkAndroidTest
```

### Relazione risultati (template)

Compila dopo aver eseguito i test sul telefono:

| Metrica | Target | Misurato | Note |
|---------|--------|----------|------|
| Cold start (timeToInitialDisplay) | < 800 ms | _da misurare_ | Macrobenchmark Startup |
| Scroll fermate (frame duration p95) | < 16 ms @60 Hz | _da misurare_ | ScrollBenchmark |
| Memoria dopo 10 min viaggio | stabile, no leak | LeakCanary | |
| Batteria 30 min viaggio (schermo off) | impatto contenuto | Battery Historian / Stats | polling adattivo, no wakelock |

Finché i Macrobenchmark non sono stati eseguiti su hardware, i valori restano “da misurare”.

Fase UI 3: Haze 1.5.4 sulle barre. Telefono non collegato in questa sessione, quindi scroll/startup con vetro non sono stati misurati; l’interruttore resta acceso di default solo su API ≥ 33 non low-RAM. Se un Macrobenchmark successivo mostra perdita di frame, spegnere il default.
