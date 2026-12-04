import Foundation

/// Una pausa dal `from` al `to` compresi, con un nome facoltativo come "Natale".
public struct Pause: Codable, Hashable, Sendable, Identifiable {
    public let from: LocalDate
    public let to: LocalDate
    public let name: String?

    public init(from: LocalDate, to: LocalDate, name: String? = nil) {
        self.from = from
        self.to = to
        let trimmed = name?.trimmingCharacters(in: .whitespacesAndNewlines)
        self.name = trimmed?.isEmpty == false ? trimmed : nil
    }

    public var id: String { "\(from)-\(to)-\(name ?? "")" }

    public func contains(_ date: LocalDate) -> Bool { date >= from && date <= to }
}

/// Primo e ultimo giorno di lezione: fuori da queste date è tutto "Vacanze".
public struct SchoolYear: Codable, Hashable, Sendable {
    public let first: LocalDate
    public let last: LocalDate

    public init(first: LocalDate, last: LocalDate) {
        self.first = first
        self.last = last
    }
}

/// Le pause e l'anno scolastico, come nella scheda "Pausa" del foglio: niente promemoria, Live Update
/// né icona nella barra dei menu, e l'orario attenuato su tutte le app.
public struct PauseCalendar: Codable, Hashable, Sendable {
    public var pauses: [Pause]
    public var schoolYear: SchoolYear?

    public static let paused = "In pausa"
    public static let holidays = "Vacanze"

    public init(pauses: [Pause] = [], schoolYear: SchoolYear? = nil) {
        self.pauses = pauses
        self.schoolYear = schoolYear
    }

    /// Cosa scrivere in `date` se non è un giorno di lezione: il nome della pausa, "In pausa" o "Vacanze".
    public func label(on date: LocalDate) -> String? {
        if let pause = pauses.first(where: { $0.contains(date) }) { return pause.name ?? Self.paused }
        guard let schoolYear else { return nil }
        return date < schoolYear.first || date > schoolYear.last ? Self.holidays : nil
    }

    public func isPaused(_ date: LocalDate) -> Bool { label(on: date) != nil }

    /// Le pause non ancora finite, in ordine.
    public func upcoming(from today: LocalDate) -> [Pause] {
        pauses.filter { $0.to >= today }.sorted { $0.from < $1.from }
    }
}

extension Schedule {
    /// La giornata di `date` con supplenze e ore libere applicate, se è un giorno di scuola.
    func effectiveDay(on date: LocalDate, overrides: [OverrideKey: Override]) -> Day? {
        days.first { $0.weekday == date.weekday }?.forDate(date, overrides: overrides)
    }

    /// Dall'inizio della prima lezione alla fine dell'ultima di `date`, in minuti: come il Live Update
    /// di Android. Nil nei giorni senza lezioni o in pausa.
    public func liveSpan(on date: LocalDate, overrides: [OverrideKey: Override], pauses: PauseCalendar) -> Range<Int>? {
        if pauses.isPaused(date) { return nil }
        guard let lessons = effectiveDay(on: date, overrides: overrides)?.lessonSlots().filter({ $0.lesson != nil }),
              let first = lessons.first, let last = lessons.last else { return nil }
        return first.start..<last.end
    }

    /// Il prossimo minuto di `date` dopo `minute` in cui cambia qualcosa (inizio o fine di un'ora o di
    /// una pausa); nil se fino a mezzanotte non cambia più niente.
    public func nextChange(on date: LocalDate, after minute: Int, overrides: [OverrideKey: Override]) -> Int? {
        guard let day = effectiveDay(on: date, overrides: overrides) else { return nil }
        return day.timeline().flatMap { [$0.start, $0.end] }.filter { $0 > minute }.min()
    }
}

/// Pause e anno scolastico nel foglio, come li restituisce lo script.
public enum RemotePauses: Equatable, Sendable {
    /// Script non ancora aggiornato: la risposta non parla di pause, quindi resta tutto com'è.
    case unsupported
    case known(PauseCalendar)

    /// Legge "pauses" (`[{from, to, name}]`) e "schoolYear" (`{start, end}` o null) in formato ISO.
    public static func parse(_ data: Data) throws -> RemotePauses {
        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { return .unsupported }
        if let error = object["error"] as? String { throw SubstitutionsAPI.APIError.script(error) }
        guard let list = object["pauses"] as? [Any] else { return .unsupported }
        func date(_ value: Any?) -> LocalDate? { (value as? String).flatMap(LocalDate.init(iso:)) }
        let pauses = list.compactMap { item -> Pause? in
            guard let pause = item as? [String: Any], let from = date(pause["from"]), let to = date(pause["to"]) else { return nil }
            return Pause(from: from, to: to, name: pause["name"] as? String)
        }
        let year = (object["schoolYear"] as? [String: Any]).flatMap { year -> SchoolYear? in
            guard let start = date(year["start"]), let end = date(year["end"]) else { return nil }
            return SchoolYear(first: start, last: end)
        }
        return .known(PauseCalendar(pauses: pauses, schoolYear: year))
    }
}
