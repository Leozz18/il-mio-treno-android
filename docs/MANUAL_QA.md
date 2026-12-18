# Scenari manuali da verificare sul telefono

Dispositivo consigliato: CMF Phone 2 Pro / Nothing OS (o altro Android 12+).

## Prima installazione

1. Installa `app-debug.apk` o `app-release.apk`.
2. Apri l’app → splash breve → tab Treno.
3. Impostazioni: verifica stato `POST_NOTIFICATIONS`; se negato, l’app resta usabile ma senza avvisi push.
4. Segui la guida batteria (esenzione ottimizzazione) su Nothing OS.

## Flussi principali

| # | Scenario | Atteso |
|---|----------|--------|
| 1 | Cerca un numero treno del giorno | Compare dettaglio, binario grande, lista fermate |
| 2 | Più corse stesso numero | Lista disambiguazione, scelta corsa |
| 3 | ★ Abituale + riapri app | Chip persistenti |
| 4 | Tab Partenze → stazione → tap treno | Apre dettaglio treno |
| 5 | Salgo a / Scendo a → Modalità viaggio | Chiede notifiche se serve; notifica ongoing |
| 6 | Vai su altra app / blocca schermo 10+ min | Notifica aggiornata (prossima, binario, ritardo, progress) |
| 7 | Rientro in app | Stesso treno, viaggio attivo, salita/discesa, tab — senza flash di loading inutile |
| 8 | Perdi rete e torna | Polling in pausa/ripresa; nessun crash |
| 9 | Force-stop / process death con viaggio attivo | Al riavvio ripristina sessione e riparte il service |
| 10 | Cambio binario effettivo | Avviso + vibrazione `[200,100,200]` |
| 11 | Mancano 2 fermate alla discesa | Toast/notifica + vibrazione `[150,80,150]` |
| 12 | Prossima = discesa, schermo bloccato | Full-screen o heads-up + vibrazione forte; tap dismiss |
| 13 | Ferma viaggio (UI o azione notifica) | Service stop, notifica chiusa, nessun processo orfano |

## Note Nothing OS / CMF

- Impostazioni → Batteria → non ottimizzare / Avvio automatico per “Il mio treno”.
- Consenti notifiche e (se richiesto) intent a tutto schermo.
