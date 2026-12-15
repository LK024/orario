import ActivityKit
import Foundation
import OrarioCore

/// La Live Activity di una giornata di scuola: una per data, dalla prima all'ultima lezione.
@available(macOS 27.3, *)
nonisolated struct LessonActivity: ActivityAttributes {
    typealias ContentState = LiveState

    let date: LocalDate
    /// Quando compare: per quelle programmate non si può più cambiare, solo rifare.
    let start: Date
}
