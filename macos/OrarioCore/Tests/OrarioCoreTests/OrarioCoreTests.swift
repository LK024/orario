import Foundation
import Testing
@testable import OrarioCore

// Copia del CSV pubblicato dal foglio reale (vecchio ordine delle colonne)
private let sheetCSV = """
Giorno,1ª ora,2ª ora,3ª ora,4ª ora,5ª ora,6ª ora,7ª ora,8ª ora,9ª ora,,,
Lunedì,3B | Lab 2,5D | Lab Rob | Bonelli,,1E | Lab Ele,3E | N2.03,,,,,,,
Martedì,3D | Lab 4 | Bonavoglia,3B | Lab Rob,,,3E | Lab 2,5E | Lab 2,,,,,,
Mercoledì,,,5E | 2.05,1E | Lab 2 | Saporito,3E | Lab 4 | Saporito,3D | N2.02,,,,,,
Giovedì,,1E | Lab 1 | Saporito,,5D | 2.03,,,,,,,,
Venerdì,,,,,5D | 2.03,3D | Lab Ele,5E | Lab 3 | Bonelli,,1E | Lab 2,,,
,,,,,,,,,,,,
Giorno,Ore totali,Durata pranzo,Ora pranzo,Durata 1ª ora,Durata 2ª ora,Durata 3ª ora,Durata 4ª ora,Durata 5ª ora,Durata 6ª ora,Durata 7ª ora,Durata 8ª ora,Durata 9ª ora
Lunedì,6,0,0,60,60,60,50,50,50,,,
Martedì,6,0,0,60,60,60,50,50,50,,,
Mercoledì,6,0,0,60,60,60,50,50,50,,,
Giovedì,6,0,0,60,60,60,50,50,50,,,
Venerdì,9,35,6,60,50,50,50,50,50,50,50,50
""".replacingOccurrences(of: "\n", with: "\r\n")

@Test func parsesLessonsAndConfigs() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    #expect(schedule.days.map(\.name) == ["Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì"])
    #expect(schedule.days[0].lessons[1] == Lesson(title: "5D", room: "Lab Rob", teacher: "Bonelli"))
    #expect(schedule.days[0].lessons[2] == nil)
    #expect(schedule.days[0].weekday == 1)
    #expect(schedule.days[4].config.totalHours == 9)
    #expect(schedule.days[4].lessons[8] == Lesson(title: "1E", room: "Lab 2"))
}

@Test func timelineMatchesTheOtherApps() throws {
    let friday = try ScheduleParser.parse(sheetCSV).days[4]
    let labels = friday.timeline().map { slot -> String in
        let label: String
        switch slot.kind {
        case .lesson(let hour, _): label = "\(hour + 1)"
        case .pause(let kind): label = kind.label
        }
        return "\(label) \(formatMinutes(slot.start))-\(formatMinutes(slot.end))"
    }
    #expect(labels == [
        "1 8:20-9:20", "2 9:20-10:10", "3 10:10-11:00", "Intervallo 11:00-11:20",
        "4 11:20-12:10", "5 12:10-13:00", "6 13:00-13:50", "Pranzo 13:50-14:25",
        "7 14:25-15:15", "8 15:15-16:05", "9 16:05-16:55",
    ])
}

@Test func findsColumnsByNameInAnyOrder() throws {
    let csv = """
    Giorno,1ª ora,2ª ora
    Lunedì,3B,5D
    Giorno,Ore totali,Inizio,Durata intervallo,Intervallo dopo ora,Durata pranzo,Ora pranzo,Durata 1ª ora,Durata 2ª ora
    Lunedì,2,8.10.00,10,1,30,1,55,45
    """
    let config = try ScheduleParser.parse(csv).days[0].config
    #expect(config == DayConfig(totalHours: 2, durations: [55, 45], lunchDuration: 30, lunchAfter: 1,
                                start: 8 * 60 + 10, breakDuration: 10, breakAfter: 1))
}

@Test func handlesQuotedCells() {
    let rows = ScheduleParser.parseCSV("a,\"b, c\",\"d \"\"e\"\"\"\nf,\"g\nh\"")
    #expect(rows == [["a", "b, c", "d \"e\""], ["f", "g\nh"]])
}

@Test func overridesApplyOnlyToTheirDate() throws {
    let thursday = try ScheduleParser.parse(sheetCSV).days[3]
    let date = LocalDate(year: 2026, month: 10, day: 22)
    let overrides = [
        OverrideKey(date: date, hour: 2): Override(date: date, hour: 2, lesson: Lesson(title: "2A")),
        OverrideKey(date: date, hour: 1): Override(date: date, hour: 1, lesson: nil),
    ]
    let effective = thursday.forDate(date, overrides: overrides)
    #expect(effective.lessons[2] == Lesson(title: "2A"))
    #expect(effective.lessons[1] == nil)
    #expect(thursday.forDate(date.adding(days: 7), overrides: overrides) == thursday)
}

@Test func pendingChangesWinOverTheSheet() {
    let date = LocalDate(year: 2026, month: 10, day: 22)
    let merged = mergeWithPending(
        remote: [Override(date: date, hour: 1, lesson: Lesson(title: "3B")), Override(date: date, hour: 3, lesson: Lesson(title: "5D"))],
        pending: [PendingChange(date: date, hour: 1, lesson: Lesson(title: "2A")), PendingChange(date: date, hour: 3, delete: true)]
    )
    #expect(merged[OverrideKey(date: date, hour: 1)]?.lesson == Lesson(title: "2A"))
    #expect(merged[OverrideKey(date: date, hour: 3)] == nil)
}

@Test func remoteRowsUseOneBasedHours() {
    let row = SubstitutionsAPI.Remote(date: "2026-10-22", hour: 2, title: "3B", room: "1.05", teacher: nil)
    #expect(SubstitutionsAPI.toOverride(row) == Override(date: LocalDate(year: 2026, month: 10, day: 22), hour: 1, lesson: Lesson(title: "3B", room: "1.05")))
}

@Test func weekStartsOnMondayAndWeekendShowsNextWeek() {
    #expect(LocalDate(year: 2026, month: 10, day: 22).weekday == 4)
    #expect(LocalDate(year: 2026, month: 10, day: 22).displayedWeekStart == LocalDate(year: 2026, month: 10, day: 19))
    #expect(LocalDate(year: 2026, month: 10, day: 24).displayedWeekStart == LocalDate(year: 2026, month: 10, day: 26))
}

// MARK: - Giornata in corso e pausa

private let tuesday = LocalDate(year: 2026, month: 11, day: 24)

@Test func liveSpanGoesFromFirstToLastLesson() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    // Martedì: 3D alle 8:20, ultima 5E fino alle 14:10
    #expect(schedule.liveSpan(on: tuesday, overrides: [:], pauses: PauseCalendar()) == (8 * 60 + 20)..<(14 * 60 + 10))
    // Giovedì la 1ª è libera: si parte dalla 2ª
    #expect(schedule.liveSpan(on: tuesday.adding(days: 2), overrides: [:], pauses: PauseCalendar())?.lowerBound == 9 * 60 + 20)
    // Sabato niente
    #expect(schedule.liveSpan(on: tuesday.adding(days: 4), overrides: [:], pauses: PauseCalendar()) == nil)
}

@Test func liveSpanFollowsSubstitutionsAndPause() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    let freedFirst = Override(date: tuesday, hour: 0, lesson: nil)
    #expect(schedule.liveSpan(on: tuesday, overrides: [freedFirst.key: freedFirst], pauses: PauseCalendar())?.lowerBound == 9 * 60 + 20)
    let pauses = PauseCalendar(pauses: [Pause(from: tuesday.adding(days: -1), to: tuesday)])
    #expect(schedule.liveSpan(on: tuesday, overrides: [:], pauses: pauses) == nil)
    #expect(schedule.liveSpan(on: tuesday.adding(days: 1), overrides: [:], pauses: pauses) != nil)
}

@Test func nextChangeIsTheNextBoundary() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    #expect(schedule.nextChange(on: tuesday, after: 7 * 60, overrides: [:]) == 8 * 60 + 20)
    #expect(schedule.nextChange(on: tuesday, after: 11 * 60 + 20, overrides: [:]) == 11 * 60 + 40)
    #expect(schedule.nextChange(on: tuesday, after: 14 * 60 + 10, overrides: [:]) == nil)
    #expect(schedule.nextChange(on: tuesday.adding(days: 4), after: 0, overrides: [:]) == nil)
}

@Test func pauseLabelsAndRemoteFormat() throws {
    let christmas = Pause(from: LocalDate(year: 2026, month: 12, day: 23), to: LocalDate(year: 2027, month: 1, day: 6), name: "Natale")
    let bridge = Pause(from: LocalDate(year: 2027, month: 4, day: 26), to: LocalDate(year: 2027, month: 4, day: 26), name: " ")
    let year = SchoolYear(first: LocalDate(year: 2026, month: 9, day: 14), last: LocalDate(year: 2027, month: 6, day: 9))
    let calendar = PauseCalendar(pauses: [christmas, bridge], schoolYear: year)
    #expect(calendar.label(on: LocalDate(year: 2026, month: 12, day: 31)) == "Natale")
    #expect(calendar.label(on: LocalDate(year: 2027, month: 4, day: 26)) == "In pausa")
    #expect(calendar.label(on: LocalDate(year: 2027, month: 7, day: 1)) == "Vacanze")
    #expect(calendar.label(on: LocalDate(year: 2026, month: 9, day: 14)) == nil)
    #expect(calendar.upcoming(from: LocalDate(year: 2027, month: 1, day: 7)) == [bridge])

    #expect(try RemotePauses.parse(Data(#"{"substitutions":[],"pause":null}"#.utf8)) == .unsupported)
    #expect(try RemotePauses.parse(Data(#"{"pauses":[],"schoolYear":null}"#.utf8)) == .known(PauseCalendar()))
    let text = #"{"pauses":[{"from":"2026-12-23","to":"2027-01-06","name":"Natale"},{"from":"2027-04-26","to":"2027-04-26","name":null}],"schoolYear":{"start":"2026-09-14","end":"2027-06-09"}}"#
    #expect(try RemotePauses.parse(Data(text.utf8)) == .known(calendar))
}

// MARK: - Foglio d'esempio del README

/// docs/foglio-esempio.csv è l'esempio linkato nel README: deve restare leggibile dalle app.
@Test func exampleSheetParses() throws {
    let url = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent()
        .appendingPathComponent("../../../../docs/foglio-esempio.csv")
        .standardized
    let schedule = try ScheduleParser.parse(String(contentsOf: url, encoding: .utf8))
    #expect(schedule.days.map(\.name) == ["Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì"])
    #expect(schedule.days[0].lessons[3] == Lesson(title: "3C", room: "Lab 1", teacher: "Rossi"))
    #expect(schedule.days[0].lessons[2] == nil)
    let friday = schedule.days[4]
    #expect(friday.config.totalHours == 8)
    #expect(friday.config.start == 8 * 60)
    #expect(friday.config.lunchAfter == 6 && friday.config.lunchDuration == 40)
    // 8:00 + ore, intervallo di 15 minuti dopo la 3ª e pranzo di 40 dopo la 6ª: si finisce alle 15:45
    #expect(friday.timeline().last?.end == 15 * 60 + 45)
}

// MARK: - Live Activity

@Test func liveStateShowsCurrentLessonThenTheNextOne() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    func state(_ minute: Int) -> LiveState? { schedule.liveState(on: tuesday, at: minute, overrides: [:], pauses: PauseCalendar()) }

    let first = try #require(state(8 * 60 + 20))
    #expect(first.inClass)
    #expect(first.lesson.title == "3D")
    #expect(first.untilMinute == 9 * 60 + 20)
    #expect(first.until.timeIntervalSince(first.from) == 60 * 60)
    #expect(first.later.allSatisfy { $0.start >= first.untilMinute })

    // Prima che inizi la giornata si aspetta la prima lezione
    let early = try #require(state(8 * 60))
    #expect(!early.inClass)
    #expect(early.lesson.title == "3D")
    #expect(early.untilMinute == 8 * 60 + 20)

    // L'ultima non ha niente dopo, e a fine giornata non resta nulla
    #expect(state(14 * 60 + 9)?.later == [])
    #expect(state(14 * 60 + 10) == nil)
}

@Test func liveStateWaitsThroughFreeHours() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    let freed = Override(date: tuesday, hour: 1, lesson: nil)
    let state = try #require(schedule.liveState(on: tuesday, at: 9 * 60 + 30, overrides: [freed.key: freed], pauses: PauseCalendar()))
    #expect(!state.inClass)
    // L'attesa parte dalla fine della 1ª ora, non da adesso
    #expect(state.from == tuesday.at(minute: 9 * 60 + 20))
    #expect(state.until == tuesday.at(minute: state.untilMinute))
}

@Test func liveDaysSkipWeekendsPausesAndFinishedDays() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    let pauses = PauseCalendar(pauses: [Pause(from: tuesday.adding(days: 1), to: tuesday.adding(days: 1))])
    func offsets(minute: Int) -> [LocalDate] {
        schedule.liveDays(from: tuesday, minute: minute, count: 3, overrides: [:], pauses: pauses).map(\.date)
    }
    // Mercoledì in pausa: martedì, giovedì e venerdì
    #expect(offsets(minute: 10 * 60) == [0, 2, 3].map { tuesday.adding(days: $0) })
    // Finite le lezioni di oggi si salta anche il fine settimana
    #expect(offsets(minute: 14 * 60 + 10) == [2, 3, 6].map { tuesday.adding(days: $0) })
}

@Test func liveStateListsBreaksAndFreeHoursInOrder() throws {
    let schedule = try ScheduleParser.parse(sheetCSV)
    func state(_ offset: Int, _ hour: Int, _ minute: Int) throws -> LiveState {
        try #require(schedule.liveState(on: tuesday.adding(days: offset), at: hour * 60 + minute, overrides: [:], pauses: PauseCalendar()))
    }

    // Mercoledì in 5E: l'elenco parte da quello che viene dopo
    let wednesday = try state(1, 11, 0)
    #expect(wednesday.later.map(\.title) == ["Intervallo", "1E", "3E", "3D"])
    #expect(wednesday.later[0] == .init(start: 11 * 60 + 20, end: 11 * 60 + 40, title: "Intervallo", room: nil, kind: .recess))
    #expect(wednesday.currentRow == nil)

    // Durante l'intervallo, come su Android: in alto la prossima lezione, l'elenco parte dalla pausa in corso
    let recess = try state(1, 11, 30)
    #expect(recess.lesson.title == "1E")
    #expect(recess.currentRow?.kind == .recess)
    #expect(recess.later.map(\.title) == ["Intervallo", "1E", "3E", "3D"])

    // Venerdì: pranzo e 8ª ora libera; le prime quattro ore libere no
    #expect(try state(3, 12, 30).later.map(\.title) == ["3D", "Pranzo", "5E", "Libera", "1E"])
    let lunch = try state(3, 14, 0)
    #expect(lunch.lesson.title == "5E")
    #expect(lunch.currentRow?.kind == .lunch)
    #expect(lunch.later.map(\.title) == ["Pranzo", "5E", "Libera", "1E"])

    // Martedì la 3ª e la 4ª sono libere, con l'intervallo in mezzo: le righe passate spariscono una alla volta
    #expect(try state(0, 10, 30).later.map(\.title) == ["Libera", "Intervallo", "Libera", "3E", "5E"])
    #expect(try state(0, 11, 30).later.map(\.title) == ["Intervallo", "Libera", "3E", "5E"])
    #expect(try state(0, 11, 50).later.map(\.title) == ["Libera", "3E", "5E"])
    #expect(try state(0, 11, 50).currentRow?.start == 11 * 60 + 40)

    // Prima della prima lezione non c'è niente in corso
    #expect(try state(3, 11, 30).currentRow == nil)
}

/// Le Live Activity già programmate da una versione precedente devono restare leggibili, o non si potrebbero più aggiornare.
@Test func liveStateReadsTheOldFormat() throws {
    let old = #"{"inClass":false,"lesson":{"title":"5E"},"from":0,"until":3600,"untilMinute":680,"later":[{"start":700,"title":"1E","room":"Lab 2"}]}"#
    let state = try JSONDecoder().decode(LiveState.self, from: Data(old.utf8))
    #expect(state.later == [.init(start: 700, end: nil, title: "1E", room: "Lab 2", kind: nil)])
    #expect(state.currentRow == nil)
}
