import Charts
import SwiftUI

struct HomeView: View {
    @Environment(Model.self) private var model
    @State private var showSettings = false

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    status
                    ForEach(Site.allCases) { site in card(site) }
                    week
                }
                .padding(16)
            }
            .navigationTitle("Sans Réels")
            .toolbar {
                Button { showSettings = true } label: { Image(systemName: "gearshape") }
                    .accessibilityLabel("Réglages")
            }
        }
        .sheet(isPresented: $showSettings) { SettingsView() }
        .fullScreenCover(item: $model.site) { BrowserView(site: $0) }
    }

    private var status: some View {
        HStack(spacing: 16) {
            Image(systemName: model.isAsleep ? "moon.fill" : model.state.lock.isSet ? "lock.fill" : "lock.open")
                .font(.title2)
                .frame(width: 60, height: 60)
                .overlay(Circle().strokeBorder(LinearGradient.story, lineWidth: 3))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.headline)
                Text(detail).font(.subheadline).foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
        .accessibilityElement(children: .combine)
    }

    private var title: String {
        let pause = model.state.lock.pauseLeft(now: model.now)
        if pause > 0 { return "En pause encore \(duration(Double(pause)))" }
        if model.isAsleep { return "Mode sommeil" }
        return model.state.lock.isSet ? "Verrouillé par un proche" : "Pas encore verrouillé"
    }

    private var detail: String {
        if model.isAsleep { return "Tout rouvre à \(SettingsView.hour(model.state.sleep.end))." }
        if model.state.reels.minutes == 0 { return "Les réels sont fermés." }
        let left = model.state.reels.left(day: model.day)
        return left > 0 ? "Encore \(duration(left)) de réels aujourd'hui" : "Réels terminés pour aujourd'hui"
    }

    private func card(_ site: Site) -> some View {
        Button { model.site = site } label: {
            HStack(spacing: 14) {
                Image(systemName: site.symbol)
                    .font(.system(size: 30))
                    .foregroundStyle(site == .instagram ? AnyShapeStyle(LinearGradient.story) : AnyShapeStyle(.red))
                    .frame(width: 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text(site.name).font(.headline)
                    Text("\(duration(model.state.stats.seconds(site, day: model.day))) aujourd'hui")
                        .font(.subheadline).foregroundStyle(.secondary).monospacedDigit()
                }
                Spacer()
                Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(.tertiary)
            }
            .padding(16)
            .background(Color(.secondarySystemBackground), in: .rect(cornerRadius: 16))
        }
        .buttonStyle(.plain)
        .disabled(model.isAsleep)
        .opacity(model.isAsleep ? 0.45 : 1)
    }

    private var week: some View {
        let days = (0..<7).reversed().map { back in
            (date: Calendar.current.date(byAdding: .day, value: -back, to: model.date) ?? model.date,
             minutes: model.state.stats.total(day: model.day - back) / 60)
        }
        return VStack(alignment: .leading, spacing: 12) {
            Text("Sept derniers jours").font(.headline)
            Chart(days, id: \.date) { day in
                BarMark(x: .value("Jour", day.date, unit: .day), y: .value("Minutes", day.minutes), width: .ratio(0.55))
                    .foregroundStyle(Color.brand)
                    .cornerRadius(4)
            }
            .chartXAxis {
                AxisMarks(values: .stride(by: .day)) { _ in AxisValueLabel(format: .dateTime.weekday(.narrow), centered: true) }
            }
            .chartYAxis {
                AxisMarks(values: .automatic(desiredCount: 3)) { value in
                    AxisGridLine()
                    AxisValueLabel { if let minutes = value.as(Double.self) { Text("\(Int(minutes)) min") } }
                }
            }
            .frame(height: 140)
        }
        .padding(16)
        .background(Color(.secondarySystemBackground), in: .rect(cornerRadius: 16))
    }
}
