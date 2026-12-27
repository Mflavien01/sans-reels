import CommonCrypto
import Foundation
import Observation

/// Relie la logique de `Core` à l'heure du téléphone et à l'écran.
@MainActor @Observable
final class Model {
    var state: AppState
    /// Le site ouvert en plein écran.
    var site: Site?
    /// Vrai une fois le code donné, jusqu'à ce qu'on quitte l'app.
    private(set) var unlocked = false
    private(set) var now = 0
    private(set) var date = Date()

    @ObservationIgnored private var lastReport: Double?
    @ObservationIgnored private var lastSave = 0
    private static let key = "state"

    init() {
        let saved = UserDefaults.standard.data(forKey: Self.key)
        state = saved.flatMap { try? JSONDecoder().decode(AppState.self, from: $0) } ?? AppState()
        refresh()
    }

    var day: Int { Calendar.current.ordinality(of: .day, in: .era, for: date) ?? 0 }
    var isAsleep: Bool {
        let time = Calendar.current.dateComponents([.hour, .minute], from: date)
        return state.isAsleep(now: now, minute: (time.hour ?? 0) * 60 + (time.minute ?? 0))
    }
    var canEdit: Bool { !state.lock.isSet || unlocked }

    /// Chaque seconde.
    func refresh() {
        now = Int(Self.uptime())
        date = Date()
        state.lock.refresh(now: now)
        if isAsleep { site = nil }
        if now < lastSave || now - lastSave >= 5 { save() }
    }

    /// Appelé par la page ouverte toutes les demi-secondes ; rend ce qu'elle peut montrer.
    func report(watching: Bool) -> [String: Bool] {
        let time = Self.uptime()
        if let site, let lastReport {
            state.spend(min(max(0, time - lastReport), 2), on: site, watching: watching, now: now, day: day)
        }
        lastReport = time
        return state.rules(now: now, day: day)
    }

    func leaveApp() {
        unlocked = false
        lastReport = nil
        save()
    }

    func setCode(_ code: String) -> Bool {
        let salt = Data((0..<16).map { _ in UInt8.random(in: .min ... .max) })
        defer { save() }
        return state.lock.set(code, salt: salt, derive: Self.derive)
    }

    func unlock(_ code: String) -> Lock.Answer {
        let answer = state.lock.check(code, now: now, derive: Self.derive)
        if answer == .right { unlocked = true }
        save()
        return answer
    }

    func unlockAfterEmergency() {
        guard state.lock.emergencyIsOver(now: now) else { return }
        state.lock.cancelEmergency()
        unlocked = true
        save()
    }

    func save() {
        guard let data = try? JSONEncoder().encode(state) else { return }
        UserDefaults.standard.set(data, forKey: Self.key)
        lastSave = now
    }

    /// Secondes depuis le démarrage, sommeil inclus : changer l'heure du téléphone n'y fait rien.
    private static func uptime() -> Double { Double(clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)) / 1e9 }

    private static func derive(code: String, salt: Data) -> Data {
        var hash = [UInt8](repeating: 0, count: 32)
        let status = CCKeyDerivationPBKDF(
            CCPBKDFAlgorithm(kCCPBKDF2), code, code.utf8.count, [UInt8](salt), salt.count,
            CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), 50_000, &hash, hash.count)
        precondition(status == kCCSuccess)
        return Data(hash)
    }
}
