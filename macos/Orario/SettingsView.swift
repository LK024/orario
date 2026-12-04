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
    @State private var yearFirst = Date()
    @State private var yearLast = Date()

    var body: some View {
        Form {
            Section {
                Toggle("Mostra nella barra dei menu", isOn: $showInMenuBar)
                Text(showInMenuBar
                     ? "Dalla prima all'ultima lezione di oggi la lezione in corso resta in alto a destra. Chiudendo la finestra l'app rimane attiva."
                     : "Chiudendo la finestra l'app si chiude del tutto.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Section {
                Toggle("Apri all'accesso", isOn: $launchAtLogin)
                    .onChange(of: launchAtLogin) { _, enabled in
                        try? enabled ? SMAppService.mainApp.register() : SMAppService.mainApp.unregister()
                        launchAtLogin = SMAppService.mainApp.status == .enabled
                    }
                Text("Così dopo un riavvio l'icona torna da sola all'inizio della giornata.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            pauseSection
        }
        .formStyle(.grouped)
        .frame(width: 420)
        .fixedSize()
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
                ForEach(model.pauses.upcoming(from: model.today)) { pause in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(pause.name ?? PauseCalendar.paused)
                            Text(periodText(from: pause.from, to: pause.to))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button {
                            model.removePause(pause)
                        } label: {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                        }
                        .buttonStyle(.borderless)
                        .help("Togli la pausa")
                    }
                }
                TextField("Nome", text: $pauseName, prompt: Text("Facoltativo, es. Natale"))
                DatePicker("Dal", selection: $pauseFrom, displayedComponents: .date)
                    .onChange(of: pauseFrom) { _, from in pauseTo = max(pauseTo, from) }
                DatePicker("Al", selection: $pauseTo, in: pauseFrom..., displayedComponents: .date)
                HStack {
                    Spacer()
                    Button("Aggiungi pausa") {
                        model.addPause(Pause(from: LocalDate(pauseFrom), to: LocalDate(pauseTo), name: pauseName))
                        pauseName = ""
                    }
                }
                Text("In pausa l'icona non compare, il telefono non manda promemoria né il Live Update e l'orario si vede attenuato.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    /// I selettori dell'anno scolastico partono dalle date salvate (o da oggi se non ce ne sono).
    private func showSchoolYear() {
        yearFirst = model.pauses.schoolYear?.first.date ?? Date()
        yearLast = model.pauses.schoolYear?.last.date ?? Date()
    }
}
