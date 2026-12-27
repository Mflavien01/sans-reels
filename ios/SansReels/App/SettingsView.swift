import SwiftUI

struct SettingsView: View {
    @Environment(Model.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var sheet: CodeView.Purpose?
    @State private var confirmRemoval = false

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            Form {
                if !model.canEdit {
                    Section {
                        Button("Déverrouiller avec le code", systemImage: "lock.open") { sheet = .unlock }
                    } footer: {
                        Text("Les réglages sont verrouillés par ton proche.")
                    }
                }
                Group {
                    Section {
                        Picker("Réels par jour", selection: minutes) {
                            ForEach(DailyReels.choices, id: \.self) { Text($0 == 0 ? "Aucun" : "\($0) min").tag($0) }
                        }
                        Toggle("Masquer « Pour vous »", isOn: $model.state.hideForYou)
                        Toggle("Masquer Explorer", isOn: $model.state.hideExplore)
                    } header: {
                        Text("Instagram")
                    } footer: {
                        Text("Le fil des suivis, les stories et les messages restent ouverts. Un réel reçu en message s'ouvre seul, sans le suivant.")
                    }
                    Section("YouTube") {
                        Toggle("Bloquer les Shorts", isOn: $model.state.hideShorts)
                    }
                    Section("TikTok") {
                        Toggle("Masquer « Pour toi » et Explorer", isOn: Binding(
                            get: { model.state.hideTikTok != false }, set: { model.state.hideTikTok = $0 }))
                    }
                    Section {
                        Toggle("Mode sommeil", isOn: $model.state.sleep.isOn)
                        if model.state.sleep.isOn {
                            DatePicker("Coucher", selection: time($model.state.sleep.start), displayedComponents: .hourAndMinute)
                            DatePicker("Réveil", selection: time($model.state.sleep.end), displayedComponents: .hourAndMinute)
                        }
                    } footer: {
                        Text("Instagram, YouTube et TikTok sont fermés entre ces deux heures.")
                    }
                }
                .disabled(!model.canEdit)

                code
                Section {
                    NavigationLink("Bloquer les vraies apps") { ScreenTimeGuide() }
                } footer: {
                    Text("Sans cette étape, il suffit d'ouvrir l'app Instagram pour retrouver les réels.")
                }
            }
            .navigationTitle("Réglages")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { Button("OK") { model.save(); dismiss() } }
        }
        .sheet(item: $sheet) { CodeView(purpose: $0) }
    }

    @ViewBuilder private var code: some View {
        let lock = model.state.lock
        if !lock.isSet {
            Section {
                Button("Faire poser le code", systemImage: "lock") { sheet = .create }
            } header: {
                Text("Code d'un proche")
            } footer: {
                Text("Passe le téléphone à ton proche : il choisit un code et ne te le donne pas.")
            }
        } else if model.unlocked {
            Section("Code d'un proche") {
                if lock.pauseLeft(now: model.now) > 0 {
                    Button("Arrêter la pause") { model.state.lock.endPause(); model.save() }
                } else {
                    Button("Tout ouvrir 15 min") { pause(15) }
                    Button("Tout ouvrir 1 h") { pause(60) }
                }
                Button("Retirer le code", role: .destructive) { confirmRemoval = true }
                    .confirmationDialog("Retirer le code ?", isPresented: $confirmRemoval, titleVisibility: .visible) {
                        Button("Retirer", role: .destructive) { model.state.lock.remove(); model.save() }
                    }
            }
        } else {
            Section {
                if lock.emergencyIsOver(now: model.now) {
                    Button("Déverrouiller maintenant") { model.unlockAfterEmergency() }
                } else if let wait = lock.emergency {
                    LabeledContent("Déverrouillage dans", value: duration(Double(wait.remaining(now: model.now))))
                    Button("Annuler la demande") { model.state.lock.cancelEmergency(); model.save() }
                } else {
                    Button("Débloquer sans le code") { model.state.lock.askEmergency(now: model.now); model.save() }
                }
            } header: {
                Text("En cas de besoin")
            } footer: {
                Text("Sans le code, il faut attendre 24 h. Redémarrer le téléphone relance l'attente.")
            }
        }
    }

    private func pause(_ minutes: Int) {
        model.state.lock.startPause(seconds: minutes * 60, now: model.now)
        model.save()
    }

    private var minutes: Binding<Int> {
        Binding { model.state.reels.minutes } set: { model.state.reels.choose(minutes: $0, day: model.day) }
    }

    /// Minutes depuis minuit, vues comme une heure d'aujourd'hui.
    private func time(_ minute: Binding<Int>) -> Binding<Date> {
        Binding {
            Self.date(minute.wrappedValue)
        } set: {
            let parts = Calendar.current.dateComponents([.hour, .minute], from: $0)
            minute.wrappedValue = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
        }
    }

    private static func date(_ minute: Int) -> Date {
        Calendar.current.date(bySettingHour: minute / 60, minute: minute % 60, second: 0, of: Date()) ?? Date()
    }

    static func hour(_ minute: Int) -> String { date(minute).formatted(date: .omitted, time: .shortened) }
}

/// iOS n'autorise pas une app gratuite à en bloquer une autre : c'est Temps d'écran qui s'en charge.
struct ScreenTimeGuide: View {
    private let steps = [
        "Connecte-toi d'abord à tes comptes dans Sans Réels, et vérifie que tout s'ouvre.",
        "Supprime les vraies apps Instagram, TikTok et YouTube.",
        "Dans Réglages › Temps d'écran, ouvre les restrictions (contenu et confidentialité, ou « Apps et sites web » sur iOS 27) et interdis d'installer des apps.",
        "Interdis aussi la suppression d'apps, pour que Sans Réels reste en place.",
        "Passe le téléphone à ton proche : il verrouille les réglages Temps d'écran avec son code, et met son compte Apple pour le récupérer.",
    ]

    var body: some View {
        List {
            Section {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    Label { Text(step) } icon: { Text("\(index + 1)").bold().foregroundStyle(Color.brand) }
                }
            } footer: {
                Text("N'utilise pas les limites de temps : elles bloquent aussi le site, donc Instagram dans Sans Réels. Pour installer une autre app, il faudra le code. Safari reste un contournement possible.")
            }
        }
        .navigationTitle("Bloquer les vraies apps")
        .navigationBarTitleDisplayMode(.inline)
    }
}
