import OrarioCore
import SwiftUI
import WidgetKit

@main
struct OrarioLiveBundle: WidgetBundle {
    var body: some Widget { LessonLiveActivity() }
}

/// La lezione in corso nella barra dei menu (o nella Dynamic Island), con la giornata al clic.
struct LessonLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: LessonActivity.self) { context in
            DayDetail(state: context.state, isStale: context.isStale)
                .padding()
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.bottom) {
                    DayDetail(state: context.state, isStale: context.isStale)
                }
            } compactLeading: {
                HStack(spacing: 4) {
                    Image(systemName: "studentdesk")
                    // fixedSize: lo spazio dato dal sistema è arrotondato e può mancare una frazione di punto,
                    // che bastava a far diventare "5E" tre puntini
                    Text(context.state.lesson.title)
                        .fontWeight(.semibold)
                        .lineLimit(1)
                        .fixedSize()
                }
            } compactTrailing: {
                CompactTime(state: context.state, isStale: context.isStale)
            } minimal: {
                Image(systemName: "studentdesk")
                    .accessibilityLabel(context.state.lesson.title)
            }
        }
    }
}

/// Minuti che mancano alla fine della lezione, oppure a che ora inizia la prossima.
private struct CompactTime: View {
    let state: LiveState
    let isStale: Bool

    var body: some View {
        if isStale {
            // L'app è chiusa e il cambio d'ora non è arrivato: meglio niente di un conto fermo a zero
            Text("–")
        } else if state.inClass {
            // Lo aggiorna il sistema, una volta al minuto. Il formato arrotonda per difetto: con 59 secondi in più
            // conta i minuti iniziati e nell'ultimo scrive "1 min". In questa larghezza "minuti" diventa "min"
            Text(.currentDate, format: .offset(to: state.until.addingTimeInterval(59), allowedFields: [.minute],
                                               maxFieldCount: 1, sign: .never))
                .textVariant(.sizeDependent)
                .monospacedDigit()
                .lineLimit(1)
                .frame(maxWidth: 48)
        } else {
            Text("alle \(formatMinutes(state.untilMinute))")
                .monospacedDigit()
                .lineLimit(1)
                .fixedSize()
        }
    }
}

/// Il riquadro: lezione in corso con l'avanzamento, e sotto il resto della giornata.
private struct DayDetail: View {
    let state: LiveState
    let isStale: Bool

    /// Quante lezioni stanno sotto a quella in corso: l'altezza massima è 160 punti.
    private static let maxRows = 5

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Text(state.lesson.title).font(.headline)
                if let room = state.lesson.room {
                    Text(room).foregroundStyle(.secondary)
                }
                if let teacher = state.lesson.teacher {
                    HStack(spacing: 3) {
                        Image(systemName: "person")
                        Text(teacher).lineLimit(1)
                    }
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .layoutPriority(-1)
                }
                Spacer()
                Text("\(state.inClass ? "fino alle" : "alle") \(formatMinutes(state.untilMinute))")
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            }
            if isStale {
                Text("Apri Orario per aggiornare")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else if state.inClass {
                ProgressView(timerInterval: state.from...state.until, countsDown: false) {
                    EmptyView()
                } currentValueLabel: {
                    EmptyView()
                }
            }
            if !state.later.isEmpty {
                Grid(alignment: .leading, horizontalSpacing: 10, verticalSpacing: 4) {
                    ForEach(state.later.prefix(Self.maxRows), id: \.start) { row in
                        GridRow {
                            Text(formatMinutes(row.start))
                                .monospacedDigit()
                                .foregroundStyle(.secondary)
                                .gridColumnAlignment(.trailing)
                            Text(row.title).fontWeight(.semibold)
                            Text(row.room ?? "").foregroundStyle(.secondary)
                        }
                    }
                }
                .font(.caption)
            }
        }
    }
}
