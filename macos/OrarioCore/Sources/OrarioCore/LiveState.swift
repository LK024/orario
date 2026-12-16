import Foundation

/// Cosa mostra la Live Activity in un certo momento della giornata: la lezione in corso oppure, in
/// un'ora libera o all'intervallo, la prossima.
public struct LiveState: Codable, Hashable, Sendable {
    public struct Row: Codable, Hashable, Sendable {
        public enum Kind: String, Codable, Sendable {
            case lesson, free, recess, lunch
        }

        /// Inizio e fine in minuti dalla mezzanotte.
        public let start: Int
        // `end` e `kind` sono opzionali per leggere anche le Live Activity programmate dalle versioni precedenti
        public let end: Int?
        public let title: String
        public let room: String?
        public let kind: Kind?
    }

    /// Vero durante la lezione; falso se `lesson` deve ancora iniziare.
    public let inClass: Bool
    public let lesson: Lesson
    /// Inizio e fine della lezione in corso, oppure dell'attesa fino alla prossima.
    public let from: Date
    public let until: Date
    /// `until` in minuti dalla mezzanotte.
    public let untilMinute: Int
    /// Il resto della giornata in ordine, fino all'ultima lezione. Durante una lezione parte da quello che viene
    /// dopo; in un'ora libera o in pausa parte da quella, quindi comprende anche `lesson`.
    public let later: [Row]

    /// L'ora libera o la pausa in corso: la prima riga, se non si sta facendo lezione.
    public var currentRow: Row? {
        guard !inClass, let first = later.first, let kind = first.kind, kind != .lesson else { return nil }
        return first
    }
}

extension LiveState.Row {
    init(_ slot: Slot) {
        switch slot.kind {
        case .lesson(_, let lesson?):
            self.init(start: slot.start, end: slot.end, title: lesson.title, room: lesson.room, kind: .lesson)
        case .lesson(_, nil):
            self.init(start: slot.start, end: slot.end, title: "Libera", room: nil, kind: .free)
        case .pause(let kind):
            self.init(start: slot.start, end: slot.end, title: kind.label, room: nil, kind: kind == .recess ? .recess : .lunch)
        }
    }
}

extension LocalDate {
    /// L'istante di `minute` (minuti dalla mezzanotte) in questa data.
    public func at(minute: Int) -> Date {
        Calendar.current.date(bySettingHour: minute / 60, minute: minute % 60, second: 0, of: date) ?? date
    }
}

extension Schedule {
    /// Cosa mostrare in `date` al minuto `minute`; nil dopo l'ultima lezione e nei giorni senza lezioni o in pausa.
    public func liveState(on date: LocalDate, at minute: Int, overrides: [OverrideKey: Override], pauses: PauseCalendar) -> LiveState? {
        guard !pauses.isPaused(date), let day = effectiveDay(on: date, overrides: overrides) else { return nil }
        let lessons = day.lessonSlots().compactMap { slot in slot.lesson.map { (lesson: $0, start: slot.start, end: slot.end) } }
        guard let index = lessons.firstIndex(where: { $0.end > minute }) else { return nil }
        let current = lessons[index]
        let inClass = current.start <= minute
        let from = inClass ? current.start : (index > 0 ? lessons[index - 1].end : minute)
        let until = inClass ? current.end : current.start
        // Le ore libere prima della prima lezione e dopo l'ultima non contano
        let span = lessons[0].start..<lessons[lessons.count - 1].end
        let rows = day.timeline().filter { slot in
            slot.start >= span.lowerBound && slot.end <= span.upperBound && (inClass ? slot.start >= current.end : slot.end > minute)
        }
        return LiveState(
            inClass: inClass,
            lesson: current.lesson,
            from: date.at(minute: from),
            until: date.at(minute: until),
            untilMinute: until,
            later: rows.map(LiveState.Row.init)
        )
    }

    /// I prossimi `count` giorni con lezioni a partire da `today`, che conta finché l'ultima non è finita.
    /// Guarda abbastanza avanti da superare le vacanze di Natale.
    public func liveDays(from today: LocalDate, minute: Int, count: Int, overrides: [OverrideKey: Override], pauses: PauseCalendar) -> [(date: LocalDate, span: Range<Int>)] {
        var days: [(date: LocalDate, span: Range<Int>)] = []
        for offset in 0..<30 where days.count < count {
            let date = today.adding(days: offset)
            guard let span = liveSpan(on: date, overrides: overrides, pauses: pauses) else { continue }
            if offset == 0, span.upperBound <= minute { continue }
            days.append((date, span))
        }
        return days
    }
}
