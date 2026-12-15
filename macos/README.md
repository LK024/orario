# Orario per macOS

App nativa SwiftUI (macOS 26+) che legge lo stesso foglio Google della PWA e dell'app Android.

- **Griglia settimanale** come la pagina desktop della PWA: orari agli angoli, intervallo e pranzo,
  lezione in corso evidenziata col colore d'accento di sistema, tema chiaro e scuro automatici.
- **Live Activity** (macOS 27.3+): la lezione in corso nella barra dei menu o nella Dynamic Island, dalla prima
  all'ultima lezione. L'app resta attiva anche chiudendo la finestra, per cambiare classe a ogni ora.
- **Icona nella barra dei menu**: la riserva, su macOS 26 o quando per oggi non c'è una Live Activity.
- **Supplenze**: clic destro su un'ora → segna supplenza, libera solo quel giorno, ripristina.
  Sono sincronizzate con la scheda "Supplenze" del foglio (vedi [apps-script](../apps-script/README.md)).
- Si apre subito con i dati salvati e si aggiorna in background: all'apertura, al risveglio del Mac
  e ogni 6 ore. ⌘R aggiorna a mano.

## Struttura

- `OrarioCore/`: pacchetto Swift con modello, lettura del CSV, orari, supplenze e client dello
  script, con i test (`swift test`). Stessa logica dell'app Android.
- `Orario/`: l'app SwiftUI. `LiveLessons.swift` programma e aggiorna le Live Activity.
- `OrarioLive/`: l'estensione che disegna la Live Activity.
- `Shared/`: il tipo della Live Activity, usato da app ed estensione.

## Live Activity

Il sistema accetta una nuova Live Activity solo se l'app ha la finestra aperta, altrimenti risponde
"Target is not foreground". Per questo, quando la finestra c'è, Orario programma i prossimi 5 giorni di scuola
(il massimo per app); da lì in poi aggiornarle e toglierle funziona anche in background.

- Partono all'ora della prima lezione anche con l'app chiusa, ma senza l'app non cambiano classe.
- All'avvio il riquadro si apre da solo: l'avviso è obbligatorio per quelle programmate. Il suono è `Silenzio.caf`.
- L'app deve stare in `/Applications` o `~/Applications`: da una cartella temporanea il sistema le rifiuta.

## Sincronizzazione supplenze

Indirizzo e chiave dello script vanno in `Orario/Secrets.plist`, escluso da git:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>SyncURL</key>
    <string>https://script.google.com/macros/s/…/exec</string>
    <key>SyncToken</key>
    <string>la stessa chiave della proprietà TOKEN dello script</string>
</dict>
</plist>
```

Senza il file l'app funziona lo stesso, ma le supplenze restano su questo Mac.

## Compilare

Apri `Orario.xcodeproj` con Xcode e premi Run. Da terminale:

```bash
xcodebuild -project Orario.xcodeproj -scheme Orario -configuration Release -derivedDataPath build/DerivedData build
```

L'app è firmata "per l'esecuzione locale": va bene per uso personale, non per la distribuzione.
