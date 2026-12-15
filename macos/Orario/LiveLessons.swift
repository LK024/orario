import ActivityKit
import AppKit
import OrarioCore

/// Le Live Activity delle lezioni (da macOS 27.3). Il sistema le fa partire solo se richieste con la finestra
/// aperta, quindi quando c'è si programmano i prossimi giorni di scuola; da lì in poi bastano gli
/// aggiornamenti, che funzionano anche in background. Quando oggi non ce n'è una resta l'icona nella barra.
final class LiveLessons {
    /// Quello che serve per decidere cosa mostrare, preso dal modello al momento dell'aggiornamento.
    struct Plan {
        let enabled: Bool
        let schedule: Schedule?
        let overrides: [OverrideKey: Override]
        let pauses: PauseCalendar
        let now: Date
        let today: LocalDate
        let minute: Int
    }

    /// Il massimo che il sistema accetta per app, comprese quelle programmate.
    private static let maxActivities = 5
    /// Le programmate partono con qualche secondo di ritardo: intanto l'icona non deve comparire.
    private static let startGrace: TimeInterval = 30
    /// Ultimo giorno in cui la Live Activity è stata nascosta a mano: per quel giorno non torna, nemmeno come icona.
    private static let hiddenDayKey = "liveHiddenDay"

    /// Chiamata quando una Live Activity parte, finisce o viene nascosta.
    var onChange: () -> Void = {}

    private var observers: [String: Task<Void, Never>] = [:]
    /// Quelle chiuse dall'app: le altre che spariscono le ha nascoste l'utente.
    private var endedHere: Set<String> = []

    /// Vero se oggi ci pensa la Live Activity e l'icona nella barra dei menu non serve.
    func covers(_ today: LocalDate, now: Date) -> Bool {
        guard #available(macOS 27.3, *), ActivityAuthorizationInfo().areActivitiesEnabled else { return false }
        if UserDefaults.standard.string(forKey: Self.hiddenDayKey) == today.description { return true }
        return Activity<LessonActivity>.activities.contains { activity in
            guard activity.attributes.date == today else { return false }
            switch activity.activityState {
            case .active, .stale: return true
            case .pending:
                let late = now.timeIntervalSince(activity.attributes.start)
                return late >= 0 && late < Self.startGrace
            default: return false
            }
        }
    }

    func forgetHiddenDay() { UserDefaults.standard.removeObject(forKey: Self.hiddenDayKey) }

    /// Porta le Live Activity allo stato giusto: aggiorna quelle che ci sono, toglie quelle di troppo e, se la
    /// finestra è aperta, programma quelle che mancano.
    func sync(_ plan: Plan) async {
        guard #available(macOS 27.3, *), ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let days = plan.enabled
            ? plan.schedule?.liveDays(from: plan.today, minute: plan.minute, count: Self.maxActivities,
                                      overrides: plan.overrides, pauses: plan.pauses) ?? []
            : []
        let canRequest = NSApp.isActive || NSApp.windows.contains { $0.isVisible && $0.canBecomeMain }
        var covered: Set<LocalDate> = []

        for activity in Activity<LessonActivity>.activities {
            let date = activity.attributes.date
            let state = activity.activityState
            guard state == .pending || state == .active || state == .stale else { continue }
            guard !covered.contains(date), let day = days.first(where: { $0.date == date }),
                  let content = content(for: day, in: plan) else {
                await end(activity.id)
                continue
            }
            // La prima lezione si è spostata: l'orario di partenza non si cambia, si rifà appena possibile
            if state == .pending, activity.attributes.start != date.at(minute: day.span.lowerBound), canRequest {
                await end(activity.id)
                continue
            }
            covered.insert(date)
            observe(activity)
            if activity.content.state != content.state { await Self.update(activity.id, to: content) }
        }

        guard canRequest else { return }
        let hiddenDay = UserDefaults.standard.string(forKey: Self.hiddenDayKey)
        for day in days where !covered.contains(day.date) && day.date.description != hiddenDay {
            guard let content = content(for: day, in: plan) else { continue }
            let start = day.date.at(minute: day.span.lowerBound)
            let attributes = LessonActivity(date: day.date, start: start)
            do {
                let activity = if start > plan.now {
                    // L'avviso è obbligatorio per quelle programmate; il suono è muto, parte in classe
                    try Activity.request(
                        attributes: attributes, content: content, pushType: nil, style: .standard,
                        alertConfiguration: AlertConfiguration(
                            title: "Lezioni di oggi", body: "\(content.state.lesson.title) fino alle \(formatMinutes(content.state.untilMinute))",
                            sound: .named("Silenzio.caf")),
                        start: start)
                } else {
                    try Activity.request(attributes: attributes, content: content, pushType: nil)
                }
                observe(activity)
            } catch {
                // Limite raggiunto o app non in primo piano: ci riprova alla prossima apertura, intanto c'è l'icona
                NSLog("Live Activity del %@ non programmata: %@", day.date.description, String(describing: error))
                break
            }
        }
    }

    /// Il contenuto di adesso per oggi, quello della prima lezione per i giorni programmati.
    @available(macOS 27.3, *)
    private func content(for day: (date: LocalDate, span: Range<Int>), in plan: Plan) -> ActivityContent<LiveState>? {
        let minute = day.date == plan.today ? max(plan.minute, day.span.lowerBound) : day.span.lowerBound
        return plan.schedule?.liveState(on: day.date, at: minute, overrides: plan.overrides, pauses: plan.pauses)
            .map { ActivityContent(state: $0, staleDate: $0.until.addingTimeInterval(Self.startGrace)) }
    }

    @available(macOS 27.3, *)
    private func end(_ id: String) async {
        endedHere.insert(id)
        await Self.close(id)
    }

    // `Activity` non è Sendable: fuori dal MainActor si ritrova dall'identificativo invece di passarla

    @available(macOS 27.3, *)
    @concurrent private nonisolated static func update(_ id: String, to content: ActivityContent<LiveState>) async {
        await Activity<LessonActivity>.activities.first { $0.id == id }?.update(content)
    }

    @available(macOS 27.3, *)
    @concurrent private nonisolated static func close(_ id: String) async {
        await Activity<LessonActivity>.activities.first { $0.id == id }?.end(nil, dismissalPolicy: .immediate)
    }

    @available(macOS 27.3, *)
    private func observe(_ activity: Activity<LessonActivity>) {
        let id = activity.id
        guard observers[id] == nil else { return }
        let day = activity.attributes.date
        let updates = activity.activityStateUpdates
        observers[id] = Task { [weak self] in
            for await state in updates {
                guard let self else { return }
                if state == .dismissed, !endedHere.contains(id) {
                    UserDefaults.standard.set(day.description, forKey: Self.hiddenDayKey)
                }
                onChange()
            }
            self?.observers[id] = nil
        }
    }
}
