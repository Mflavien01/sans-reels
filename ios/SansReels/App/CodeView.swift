import SwiftUI

/// Poser le code ou le donner.
struct CodeView: View {
    enum Purpose: String, Identifiable {
        case create, unlock
        var id: String { rawValue }
    }

    let purpose: Purpose
    @Environment(Model.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var code = ""
    @State private var first: String?
    @State private var message = ""
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                Image(systemName: "lock.fill")
                    .font(.title)
                    .frame(width: 76, height: 76)
                    .overlay(Circle().strokeBorder(LinearGradient.story, lineWidth: 3))
                Text(title).font(.title3.bold())
                SecureField("Code", text: $code)
                    .keyboardType(.numberPad)
                    .textContentType(.oneTimeCode) // évite la proposition d'enregistrer le code dans Mots de passe
                    .multilineTextAlignment(.center)
                    .font(.title2)
                    .padding(14)
                    .background(Color(.secondarySystemBackground), in: .rect(cornerRadius: 12))
                    .focused($focused)
                Text(message.isEmpty ? hint : message)
                    .font(.footnote)
                    .foregroundStyle(message.isEmpty ? AnyShapeStyle(.secondary) : AnyShapeStyle(.red))
                    .multilineTextAlignment(.center)
                Button(action: submit) { Text("Continuer").bold().frame(maxWidth: .infinity).padding(.vertical, 6) }
                    .buttonStyle(.borderedProminent)
                    .disabled(!Lock.isValid(code))
                Spacer()
            }
            .padding(24)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Annuler") { dismiss() } } }
            .onAppear { focused = true }
        }
        .tint(.brand)
    }

    private var title: String {
        if purpose == .unlock { return "Code de ton proche" }
        return first == nil ? "Choisis un code" : "Retape le code"
    }

    private var hint: String {
        purpose == .create ? "Au moins \(Lock.minimumLength) chiffres. Garde-le pour toi, et note-le : il ne peut pas être retrouvé." : ""
    }

    private func submit() {
        let entered = code
        code = ""
        message = ""
        if purpose == .create {
            guard let first else { self.first = entered; return }
            if first == entered, model.setCode(entered) { return dismiss() }
            self.first = nil
            message = "Les deux codes sont différents. Recommence."
            return
        }
        switch model.unlock(entered) {
        case .right: dismiss()
        case .wrong(let left): message = "Code faux. Encore \(left) essai\(left > 1 ? "s" : "") avant l'attente."
        case .wait(let seconds): message = "Trop d'essais. Réessaie dans \(duration(Double(seconds)))."
        }
    }
}
