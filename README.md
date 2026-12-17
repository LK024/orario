# Orario 📅

L'orario delle lezioni sempre a portata di mano: sul **telefono Android**, sull'**orologio Wear OS** e sul **Mac**.
Tre app native che leggono lo stesso foglio Google, mostrano la lezione in corso e quella dopo, e tengono
sincronizzate supplenze e pause su tutti i dispositivi.

Non vuoi installare nulla? C'è anche una [versione web](#-cè-anche-la-versione-web) che si apre dal browser, da computer o telefono.

*English version [below](#orario--english).*

## 📱 Android

<p align="center">
  <img src="docs/screenshots/android-giorno.png" alt="Android: vista del giorno" width="32%">
  &nbsp;
  <img src="docs/screenshots/android-settimana.png" alt="Android: recap settimanale" width="32%">
</p>
<p align="center">
  <img src="docs/screenshots/android-live-update.png" alt="Android: Live Update della giornata" width="50%">
</p>

- **Vista del giorno:** la lezione in corso è evidenziata con una barra di avanzamento e i minuti che mancano;
  aula e compresenza sono subito visibili. Si passa da un giorno all'altro con lo swipe.
- **Recap settimanale:** tutta la settimana in una griglia, con intervallo e pranzo; tocca una casella per aprire quel giorno.
- **Scorri le settimane:** uno swipe sulla riga dei giorni porta alla settimana prima o dopo, il tasto *Oggi*
  riporta a quella corrente. Comodo per vedere in anticipo le supplenze già programmate.
- **Supplenze e ore libere:** tieni premuto su un'ora per segnare una supplenza o liberarla solo per quel giorno.
  La lezione dell'orario normale resta visibile, barrata.
- **Live Update (Android 16+):** la lezione in corso nella barra di stato, come un'attività in corso, e aprendola
  l'elenco della giornata, che finisce con l'ora in cui esci. Compare con la prima lezione e sparisce dopo l'ultima.
- **Promemoria:** prima dell'inizio delle lezioni, dopo la pausa pranzo e promemoria personali sulle singole ore.
- **Pausa:** per ferie e festività niente promemoria né Live Update; la pausa vale anche sul Mac.
- **Tema:** chiaro, scuro o di sistema, con i colori di sistema (Material You) o un colore a scelta.
- **Consuma pochissimo:** nessun servizio sempre attivo. L'app si sveglia solo quando deve mostrare qualcosa e
  si aggiorna all'apertura e ogni 6 ore; funziona anche offline.

## ⌚ Wear OS

<table align="center">
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/wear-quadrante.png" alt="Wear OS: Live Update sul quadrante"><br><sub>Il Live Update del telefono sul quadrante</sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/wear-tile.png" alt="Wear OS: Tile della giornata"><br><sub>Il Tile della giornata</sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/wear-app.png" alt="Wear OS: app"><br><sub>L'app, con la pagina di oggi</sub></td>
  </tr>
</table>

- **Tile:** la giornata a colpo d'occhio, con la lezione in corso in grande e le prossime sotto. Nell'ultima ora
  prima di una lezione conta i minuti, e in fondo dice a che ora finisci (*Fine alle 13:20*).
- **App:** una pagina per giorno, con la lezione in corso e il tempo che manca alla fine.
- **Complicazione:** la lezione in corso o la prossima direttamente sul quadrante.
- **Live Update:** quello del telefono compare anche sull'orologio.

## 💻 macOS

<img src="docs/screenshots/mac-settimana.png" alt="macOS: la settimana in una griglia" width="100%">

- **Settimana in una griglia:** giorni in righe e ore in colonne, con intervallo e pranzo. Ora in corso evidenziata.
- **Scorri le settimane come in Calendario:** pulsanti ‹ *Oggi* › oppure ⌘←, ⌘→ e ⌘T.
- **Supplenze:** clic destro su un'ora per segnare una supplenza, liberarla solo quel giorno o ripristinarla.
- **Pausa:** si imposta anche dalle Impostazioni del Mac e arriva al telefono.
- **Leggera:** si sveglia solo ai cambi d'ora e si aggiorna all'apertura e ogni 6 ore.

### Live Activity

Da macOS 27.3 la lezione in corso sta nella barra dei menu, o nella Dynamic Island sui Mac che ce l'hanno: classe e
minuti che mancano alla fine. Cliccando si apre il riquadro con aula, avanzamento dell'ora e resto della giornata, pause e
ore libere comprese, e l'ora in cui esci; un clic sul riquadro apre l'app.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/mac-live-activity.png" alt="macOS: Live Activity nella barra dei menu"><br><sub>Nella barra dei menu</sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/mac-live-activity-aperta.png" alt="macOS: Live Activity aperta"><br><sub>Il riquadro che si apre al clic</sub></td>
    <td align="center" width="33%"><img src="docs/screenshots/mac-barra-dei-menu.png" alt="macOS: la giornata dall'icona nella barra dei menu"><br><sub>L'icona, quando la Live Activity non c'è</sub></td>
  </tr>
</table>

- **Compare da sola:** come il Live Update su Android, c'è solo dalla prima all'ultima lezione e mai nei giorni in pausa.
  Nelle ore libere e all'intervallo mostra la prossima lezione (*3E alle 12:30*).
- **Si programma aprendo la finestra**, per i prossimi 5 giorni di scuola. Poi basta che l'app resti aperta, anche senza
  finestra, per cambiare classe a ogni ora.
- **Icona di riserva:** su macOS 26, o se per oggi non c'è una Live Activity, resta l'icona nella barra dei menu. Cliccando
  si apre la giornata, compresenze incluse.
- **Si spegne** da *Impostazioni → Mostra nella barra dei menu*.

## ☁️ Come funziona

```
Foglio Google ──CSV──▶ orario          (Android, Wear OS, Mac, web)
      │
      └── Apps Script ──▶ supplenze e pausa, in lettura e scrittura (Android, Mac)
```

1. **L'orario** sta in un foglio Google pubblicato come CSV: classe, aula e docente in compresenza per ogni ora,
   più un blocco con durata delle ore, intervallo e pranzo di ogni giorno. Modifichi il foglio e le app si aggiornano.
2. **Supplenze e pausa** stanno in due schede dello stesso foglio, "Supplenze" e "Pausa", gestite da un piccolo
   Apps Script. Le supplenze restano come storico dell'anno e si possono scrivere anche a mano.
   Installazione in [`apps-script/README.md`](apps-script/README.md).
3. **Ogni app** salva una copia dei dati, quindi si apre subito e funziona anche senza rete. Le modifiche fatte
   offline partono appena torna la connessione.

### Il foglio d'esempio

Non serve costruire il foglio da zero: apri il **[foglio d'esempio](https://docs.google.com/spreadsheets/d/1EmF0QKCuLfUHSTLzW6YuoF_bq_Yp4RKOuCyup4nt59c/copy)** e Google ti propone di farne una
copia nel tuo Drive. Ha un orario inventato, le schede "Supplenze" e "Pausa" con una riga d'esempio e una scheda
"Istruzioni". Lo stesso orario è anche in [`docs/foglio-esempio.csv`](docs/foglio-esempio.csv).

La scheda "Orario" ha due blocchi, separati da almeno una riga vuota. Nel primo c'è una riga per giorno e una
colonna per ora:

| Giorno | 1ª ora | 2ª ora | 3ª ora | 4ª ora | 5ª ora |
|---|---|---|---|---|---|
| Lunedì | 1A \| Aula 12 | 1A \| Aula 12 | | 3C \| Lab 1 \| Rossi | 2B \| Aula 7 |
| Martedì | | 2B \| Aula 7 | 4A \| Lab 2 \| Bianchi | 4A \| Lab 2 \| Bianchi | 1A \| Palestra |

- **Ogni cella** è `Classe | Aula | Docente in compresenza`, separati da una barra verticale. Aula e docente sono
  facoltativi: `1A`, `1A | Aula 12` e `3C | Lab 1 | Rossi` vanno tutti bene.
- **Un'ora libera** è una cella vuota.

Nel secondo blocco c'è una riga per giorno con gli orari: `Ore totali`, `Inizio` (es. `8:00`), `Durata intervallo`
e `Intervallo dopo ora`, `Durata pranzo` e `Ora pranzo` (`0` se non c'è) e infine `Durata 1ª ora`, `Durata 2ª ora`
e così via, in minuti. Le colonne si riconoscono dal nome, quindi l'ordine non conta.

Per collegarlo alle app: *File → Condividi → Pubblica sul web*, formato CSV, e il link va in
`android/gradle.properties` e `macos/Orario/Config.swift`.

### Compilare le app

| App | Requisiti | Istruzioni |
|---|---|---|
| Android e Wear OS | Android 15+ (Wear OS 5+), Android Studio | [`android/README.md`](android/README.md) |
| macOS | macOS 26+, Xcode | [`macos/README.md`](macos/README.md) |

I link del foglio stanno in `android/gradle.properties` e `macos/Orario/Config.swift`. Indirizzo e chiave dello
script non sono nella repo: vanno in `android/local.properties` e `macos/Orario/Secrets.plist`.

---

## 🌐 C'è anche la versione web

Non vuoi installare nulla? L'orario si apre anche dal browser, da computer o telefono, e si può aggiungere alla
schermata Home come una app (PWA).

<img width="1182" height="2560" alt="Versione web su telefono" src="https://github.com/user-attachments/assets/448a2166-2713-46ec-8173-267425bd07ff" />
<img width="1920" height="1080" alt="Versione web su computer" src="https://github.com/user-attachments/assets/775485f9-cf0b-415c-9539-b428c9a3c973" />
<img width="2560" height="1663" alt="Versione web, stile macOS" src="https://raw.githubusercontent.com/LK024/orario/refs/heads/main/photo_2026-03-14%2009.56.47.jpeg" />

- **Due interfacce:** `index.html` per computer, con stile *Windows 11 Fluent* o *macOS* a scelta, e `android.html`
  per telefono in stile *Material You*. Dal telefono si viene portati da soli a quella giusta.
- **Tema dinamico:** scegli un colore e l'interfaccia ricalcola tutta la palette; modalità chiara, scura o automatica.
- **Lezione in corso evidenziata** in tempo reale.
- **Offline:** l'orario resta salvato nel browser (`localStorage`).
- **Vista giornaliera e recap settimanale** su telefono.
- **Nessun framework:** HTML, CSS e JavaScript puro.

### Configurare la versione web

1. **Prepara il foglio Google** partendo dal [foglio d'esempio](https://docs.google.com/spreadsheets/d/1EmF0QKCuLfUHSTLzW6YuoF_bq_Yp4RKOuCyup4nt59c/copy) (vedi [sopra](#il-foglio-desempio)).
2. **Pubblicalo in CSV:** *File → Condividi → Pubblica sul web*, intero documento, formato **Valori separati da virgole (.csv)**.
3. **Collega la pagina:** in `index.html` e `android.html` sostituisci la costante `SHEET_URL` con il link del CSV.
4. **Modifica rapida** (facoltativo): metti nel pulsante "Modifica" (o nel FAB su telefono) il link normale del foglio.
5. **Inizio e intervallo** (facoltativo): nel blocco degli orari puoi aggiungere le colonne `Inizio` (es. `8:20`),
   `Durata intervallo` (minuti) e `Intervallo dopo ora` (es. `3`). Si riconoscono dal nome, quindi l'ordine non conta;
   se mancano si usano 8:20, 20 minuti e la 3ª ora. Valgono anche per le app native.

## 📄 Licenza

Distribuito con licenza [MIT](LICENSE): puoi usare, modificare e ridistribuire il codice, mantenendo la nota di copyright. I file con una propria intestazione di licenza (per esempio quelli di Gradle) mantengono la loro.

---

# Orario 📅 (English)

Your class timetable on your **Android phone**, **Wear OS watch** and **Mac**: three native apps that read the
same Google Sheet, show the current and next lesson, and keep substitutions and pauses in sync across devices.
Don't want to install anything? There's also a [web version](#-theres-a-web-version-too) that runs in the browser.

## 📱 Android

- **Day view** with the current lesson highlighted, a progress bar and the minutes left; room and co-teacher at a glance.
- **Weekly recap** grid with breaks and lunch; tap a cell to open that day.
- **Browse weeks** by swiping the row of days; *Today* brings you back.
- **Substitutions and free hours** for a single day (long press on an hour), with the regular lesson struck through.
- **Live Update (Android 16+)**: the current lesson in the status bar and the day's list, from the first to the last lesson.
- **Reminders** before lessons start, after lunch, and custom ones on single hours.
- **Pause** for holidays: no reminders or Live Update, shared with the Mac.
- **Light, dark or system theme**, with Material You or a color of your choice.
- **Battery friendly**: no always-on service; it wakes up only when it has something to show, refreshes on launch and every 6 hours, and works offline.

## ⌚ Wear OS

- **Tile** with the day at a glance; counts down in the last hour before a lesson and tells you when the day ends.
- **App** with one page per day, **complication** for the watch face, and the phone's **Live Update** on the watch.

## 💻 macOS

- **Weekly grid** with breaks and lunch, current hour highlighted.
- **Browse weeks like Calendar**: ‹ *Today* › buttons or ⌘←, ⌘→, ⌘T.
- **Substitutions** from the right-click menu.
- **Live Activity** (macOS 27.3+) in the menu bar or the Dynamic Island: current lesson, minutes left and, with a click, the rest of the day, breaks and free hours included. It is there only from the first to the last lesson, and not on paused days.
- **Menu bar icon** with the day's list, co-teachers included, on macOS 26 or when there is no Live Activity for today.
- **Pause** can be set from the Mac too.

## ☁️ How it works

The timetable lives in a Google Sheet published as CSV. Substitutions and the pause live in two tabs of the same
sheet ("Supplenze" and "Pausa"), read and written by a small Apps Script (see [`apps-script/README.md`](apps-script/README.md)).
Every app keeps a local copy, so it opens instantly and works offline.

To get started, make a copy of the **[example sheet](https://docs.google.com/spreadsheets/d/1EmF0QKCuLfUHSTLzW6YuoF_bq_Yp4RKOuCyup4nt59c/copy)**: a made-up timetable with an "Istruzioni" tab that
explains how to fill it in. Each cell is `Class | Room | Co-teacher` (room and co-teacher are optional, an empty
cell is a free hour); a second block, after an empty row, holds start time, break, lunch and the length of each hour.
The same timetable is in [`docs/foglio-esempio.csv`](docs/foglio-esempio.csv).

Build instructions: [`android/README.md`](android/README.md) (Android 15+, Wear OS 5+) and [`macos/README.md`](macos/README.md) (macOS 26+).

## 🌐 There's a web version too

Don't want to install anything? The timetable also works in the browser on desktop and phone, and can be added to
the Home screen as a PWA: `index.html` for desktop (*Windows 11 Fluent* or *macOS* style) and `android.html` for
phones (*Material You*), with dynamic theming, live highlighting and offline support. To set it up, publish the
sheet as CSV (*File → Share → Publish to web*) and put the link in the `SHEET_URL` constant of both files.

## 📄 License

Released under the [MIT License](LICENSE): you can use, modify and redistribute the code, as long as you keep the copyright notice. Files with their own license header (such as the Gradle ones) keep it.
