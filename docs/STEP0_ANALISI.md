# Step 0 – Analisi del repository PWA "Il mio treno"

Sorgente analizzato: `https://github.com/Leozz18/il-mio-treno` (`api/treno.js`, `js/api.js`, `js/logica.js`, `js/gps.js`, `js/salvataggi.js`, `app.js`, `index.html`, `style.css`, `sw.js`, `tests/`).

## 1. Endpoint Viaggiatreno usati e forma delle risposte

Base diretta: `http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno`
Header obbligatori: `User-Agent` mobile Chrome + `Accept: application/json,text/plain,*/*` (senza UA o su HTTPS da alcuni IP, Akamai può rispondere `Access Denied`).
Fallback proxy Vercel: `https://il-mio-treno.vercel.app/api/treno?action=...`

| Azione | Endpoint diretto Viaggiatreno | Forma risposta | Fallback Vercel |
|---|---|---|---|
| Ricerca treno | `GET cercaNumeroTrenoTrenoAutocomplete/{numero}` | Righe text/plain `label\|numero-codOrigine-timestamp` | `?action=cerca&numero={n}` -> `{ corse }` |
| Andamento | `GET andamentoTreno/{codOrigine}/{numero}/{timestamp}` | JSON oggetto treno con `fermate[]`, `fermateSoppresse[]`, `ritardo`, `arrivato`, `nonPartito`, `inStazione`, `stazioneUltimoRilevamento` | `?action=andamento&numero={n}&codOrigine={c}&timestamp={ts}` -> `{ treno }` |
| Autocomplete stazione | `GET autocompletaStazione/{nome}` | Righe text/plain `NOME\|S00000` | `?action=stazione&nome={nome}` -> `{ stazioni }` |
| Partenze | `GET partenze/{codStazione}/{dataUrlEncoded}` (`Europe/Rome`, es. `Thu Dec 10 2026 12:45:00 GMT+0100`) | JSON array di partenze | `?action=partenze&codice={c}` -> `{ partenze }` |
| Regione stazione | `GET regione/{codStazione}` | Testo intero `0..30` | `?action=regione&codice={c}` -> `{ regione }` |
| Dettaglio coordinate | `GET dettaglioStazione/{codStazione}/{codRegione}` | JSON `{ lat, lon, localita.nomeLungo }` | `?action=coordinate&codici=S1,S2` -> `{ coordinate }` |
| Elenco stazioni regione | `GET elencoStazioni/{codRegione}` (`0` = principali) | JSON array `{ codiceStazione, lat, lon, localita.nomeLungo, codReg }` | `?action=stazioni&regione={r}` -> `{ stazioni }` |

## 2. Modello dati e logica pura (`js/logica.js`)

- `titolo(s)`: capitalizzazione parole su spazi, `.` e `'`.
- `fermataSoppressa(f, soppresse)`: `f.soppressa == true`, `f.tipoFermata == "S"`, oppure presenza per `id`/`stazione` in `fermateSoppresse` (stringhe o oggetti).
- `fermataRilevata(f)`: `arrivoReale != null || partenzaReale != null`.
- `fermataPartita(f, ultima)`: `partenzaReale != null || (ultima && arrivoReale != null)`.
- `indiceProssima(fermate, meta)`: parte da `max(ultimoRilevato, indice stazioneUltimoRilevamento)` e salta fermate soppresse e già lasciate, gestendo buchi nei rilevamenti.
- `statoBinario(f)`: distingue `effettivo`, `programmato` (da confermare) e `assente` (`–`).
- `distanzaMetri(a, b)` (Haversine) e `fmtDistanza(m)` (<950m arrotondato ai 50m, min 50m; altrimenti km con virgola italiana).
- `dataViaggiatreno(now)`: `Europe/Rome` con ora legale/solare reale (`GMT+0100` / `GMT+0200`).
- `frazioneGpsSulTratto(pos, a, b, maxDistanzaMetri=2000)`: proiezione locale piatta sul segmento tra due stazioni.
- `avanzamentoContinuo(fermate, meta, now, gps)`: posizione continua in unità fermata con interpolazione temporale monotonica, tetto `prossima - 0.02` prima dell'arrivo reale e raffinamento opzionale GPS (`0.35 * tempo + 0.65 * gps`).

## 3. Logica di avvisi

- **Cambio binario**: scatta quando `binarioPrecedente != null`, `tipo == "effettivo"` e `numero != binarioPrecedente.numero`. Vibrazione `[200, 100, 200]`.
- **Mancano 2 fermate**: `mancanti = idxDiscesa - indiceProssima == 1` (con viaggio attivo e fermata discesa non soppressa). Oppure GPS `900m < dist <= 3000m`. Vibrazione `[150, 80, 150]`.
- **Prossima fermata è la tua**: `mancanti == 0` (oppure GPS `dist <= 900m` con `mancanti >= 0`). Full-screen intent / overlay + vibrazione forte `[400, 150, 400, 150, 600]`.

## 4. Schermate e identità visiva

Monocromatica ad alto contrasto (Light `#F4F4F5`/`#FFFFFF`/`#111111`, Dark `#0A0A0A`/`#171717`/`#F5F5F5`) con accenti solo semantici (`ok`: `#15803D`/`#4ADE80`, `warn`: `#B45309`/`#FBBF24`, `bad`: `#B91C1C`/`#F87171`).
Nell'app nativa:
- Tab **Treno**: ricerca numero, disambiguazione corse, chip abituali persistenti, dettaglio treno con binario gigante, selettori `Salgo a -> Scendo a`, pulsante GPS, `Modalità viaggio`, `★ Abituale`, timeline fermate continua con orari programmati/previsti/effettivi distinti.
- Tab **Partenze**: GPS stazione più vicina, ricerca con autocomplete, stella stazione abituale, tabellone partenze cliccabili.
- Schermata **Impostazioni / Batteria**: stato permessi `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, guida esenzione batteria per **Nothing OS / CMF Phone 2 Pro**, nota privacy.
- **ArrivalAlertActivity**: avviso a tutto schermo sopra lock screen.

## 5. Decisioni architetturali e ambiguità risolte

- **Foreground Service type**: `specialUse` (con `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`). `dataSync` ha un limite di 6 ore/24h su Android 15+; essendo distribuita come APK fuori dal Play Store, `specialUse` è la scelta più affidabile per monitoraggio viaggi senza interruzioni.
- **Rust / UniFFI**: NON utilizzato. La logica pura è ~260 righe di aritmetica/date/regex: Kotlin puro garantisce overhead di build zero, debug semplice, zero marshaling JNI e APK minimo.
- **GPS**: opzionale e solo foreground (nessun `ACCESS_BACKGROUND_LOCATION` richiesto di default); se negato o assente, tutti gli avvisi funzionano dai dati Viaggiatreno.
- **Persistenza**: Jetpack DataStore Preferences con payload JSON (`kotlinx.serialization`) — più leggero e veloce di Room per il volume dati gestito.
- **Android 16 Live Updates**: `TripNotificationRenderer` espone una sola astrazione; su API 36+ usa `Notification.ProgressStyle` + `setRequestPromotedOngoing(true)` + `setShortCriticalText` (via API reflection sicura con fallback), su API < 36 fallback con `NotificationCompat` standard + barra di progresso.
- **SDK locale**: rilevati `android-35` (ext 13) e `android-37.0`. Il progetto compila in modo stabile con `compileSdk = 35` / `targetSdk = 35` e AGP 8.7.3 (già in cache locale), garantendo compatibilità runtime anche su Android 16/17.
