import OrarioCore
import ServiceManagement
import SwiftUI

enum SettingsKey {
    static let showInMenuBar = "showInMenuBar"
    /// Scritto dall'app: vero dalla prima all'ultima lezione di oggi, fuori dalla pausa.
    static let schoolTime = "menuBarSchoolTime"
}

/// Impostazioni dell'app (⌘,).
struct SettingsView: View {
    @Environment(AppModel.self) private var model
    @AppStorage(SettingsKey.showInMenuBar) private var showInMenuBar = true
    @State private var launchAtLogin = SMAppService.mainApp.status == .enabled
    @State private var pauseFrom = Date()
    @State private var pauseTo = Date()
    @State private var pauseName = ""
    /// La pausa scelta nell'elenco: i campi sotto la modificano invece di aggiungerne una nuova.
    @State private var editing: Pause?
    @State private var yearFirst = Date()
    @State private var yearLast = Date()

    var body: some View {
        // Due schede come nelle Impostazioni delle app di sistema: con anno scolastico ed elenco delle
        // pause una pagina sola diventava più alta dello schermo
        TabView {
            Tab("Generali", systemImage: "gearshape") {
                Form {
                    Section {
                        Toggle("Mostra nella barra dei menu", isOn: $showInMenuBar)
                            .onChange(of: showInMenuBar) { model.menuBarOptionChanged() }
                        Text(showInMenuBar
                             ? "Dalla prima all'ultima lezione di oggi la lezione in corso resta in alto a destra. Chiudendo la finestra l'app rimane attiva."
                             : "Chiudendo la finestra l'app si chiude del tutto.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        if showInMenuBar, #available(macOS 27.3, *) {
                            Text("È una Live Activity: a finestra aperta si programma per i prossimi 5 giorni di scuola. Se per oggi non c'è, compare l'icona.")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    Section {
                        Toggle("Apri all'accesso", isOn: $launchAtLogin)
                            .onChange(of: launchAtLogin) { _, enabled in
                                try? enabled ? SMAppService.mainApp.register() : SMAppService.mainApp.unregister()
                                launchAtLogin = SMAppService.mainApp.status == .enabled
                            }
                        Text("Così dopo un riavvio le lezioni tornano da sole nella barra dei menu.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .formStyle(.grouped)
                .frame(width: 460)
                .fixedSize()
            }
            Tab("Pause", systemImage: "calendar") {
                // Altezza fissa: con tante pause la scheda scorre invece di uscire dallo schermo
                Form { pauseSection }
                    .formStyle(.grouped)
                    .frame(width: 460, height: 560)
            }
        }
        // Una pausa messa dal telefono si vede appena si aprono le impostazioni
        .onAppear {
            model.syncPauseNow()
            showSchoolYear()
        }
        // Se arriva dal telefono mentre le impostazioni sono aperte
        .onChange(of: model.pauses.schoolYear) { showSchoolYear() }
    }

    /// Pause e anno scolastico, gli stessi del telefono: passano dal foglio, quindi valgono ovunque.
    private var pauseSection: some View {
        Group {
            Section("Anno scolastico") {
                DatePicker("Inizio lezioni", selection: $yearFirst, displayedComponents: .date)
                    .onChange(of: yearFirst) { _, first in yearLast = max(yearLast, first) }
                DatePicker("Fine lezioni", selection: $yearLast, in: yearFirst..., displayedComponents: .date)
                HStack {
                    if model.pauses.schoolYear != nil {
                        Button("Togli", role: .destructive) { model.setSchoolYear(nil) }
                    }
                    Spacer()
                    Button("Salva") {
                        model.setSchoolYear(SchoolYear(first: LocalDate(yearFirst), last: LocalDate(yearLast)))
                    }
                    .disabled(model.pauses.schoolYear == SchoolYear(first: LocalDate(yearFirst), last: LocalDate(yearLast)))
                }
                Text("Prima dell'inizio e dopo la fine delle lezioni è tutto in pausa: si vede \"Vacanze\".")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Section("Pause") {
                // Come sul telefono: si sceglie una pausa e si corregge o si elimina con i campi sotto
                ForEach(model.pauses.upcoming(from: model.today)) { pause in
                    Button {
                        startEditing(pause)
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(pause.name ?? PauseCalendar.paused)
                                Text(periodText(from: pause.from, to: pause.to))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            if editing == pause {
                                Image(systemName: "pencil").foregroundStyle(Color.accentColor)
                            }
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .help("Modifica la pausa")
                }
                TextField("Nome", text: $pauseName, prompt: Text("Facoltativo, es. Natale"))
                DatePicker("Dal", selection: $pauseFrom, displayedComponents: .date)
                    .onChange(of: pauseFrom) { _, from in pauseTo = max(pauseTo, from) }
                DatePicker("Al", selection: $pauseTo, in: pauseFrom..., displayedComponents: .date)
                HStack {
                    if let editing {
                        Button("Elimina", role: .destructive) {
                            model.removePause(editing)
                            resetPauseForm()
                        }
                        Spacer()
                        Button("Annulla") { resetPauseForm() }
                        Button("Salva modifiche") {
                            model.replacePause(editing, with: Pause(from: LocalDate(pauseFrom), to: LocalDate(pauseTo), name: pauseName))
                            resetPauseForm()
                        }
                    } else {
                        Spacer()
                        Button("Aggiungi pausa") {
                            model.addPause(Pause(from: LocalDate(pauseFrom), to: LocalDate(pauseTo), name: pauseName))
                            resetPauseForm()
                        }
                    }
                }
                Text("In pausa nella barra dei menu non compare niente, il telefono non manda promemoria né il Live Update e l'orario si vede attenuato.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func startEditing(_ pause: Pause) {
        editing = pause
        pauseName = pause.name ?? ""
        pauseFrom = pause.from.date
        pauseTo = pause.to.date
    }

    private func resetPauseForm() {
        editing = nil
        pauseName = ""
        pauseFrom = Date()
        pauseTo = Date()
    }

    /// I selettori dell'anno scolastico partono dalle date salvate (o da oggi se non ce ne sono).
    private func showSchoolYear() {
        yearFirst = model.pauses.schoolYear?.first.date ?? Date()
        yearLast = model.pauses.schoolYear?.last.date ?? Date()
    }
}
