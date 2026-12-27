import Foundation

/// Attente mesurée sur une horloge que l'utilisateur ne peut pas avancer (secondes depuis le démarrage, sommeil inclus).
struct Wait: Codable, Equatable {
    var start: Int
    let length: Int

    func remaining(now: Int) -> Int {
        now < start ? length : max(0, length - (now - start))
    }
}

/// Le code posé par un proche. Il n'est jamais gardé en clair.
struct Lock: Codable, Equatable {
    struct Secret: Codable, Equatable {
        let salt: Data
        let hash: Data
    }

    enum Answer: Equatable {
        case right
        case wrong(triesLeft: Int)
        case wait(seconds: Int)
    }

    typealias Derive = (_ code: String, _ salt: Data) -> Data

    static let minimumLength = 6
    static let freeTries = 5
    static let day = 24 * 3600

    private(set) var secret: Secret?
    private(set) var failures = 0
    private(set) var retry: Wait?
    private(set) var emergency: Wait?
    private(set) var pause: Wait?

    var isSet: Bool { secret != nil }

    static func isValid(_ code: String) -> Bool {
        code.count >= minimumLength && code.allSatisfy { ("0"..."9").contains($0) }
    }

    /// Refuse de remplacer un code existant : il faut d'abord le retirer.
    mutating func set(_ code: String, salt: Data, derive: Derive) -> Bool {
        guard !isSet, Self.isValid(code) else { return false }
        self = Lock()
        secret = Secret(salt: salt, hash: derive(code, salt))
        return true
    }

    /// Cinq essais libres, puis 5 minutes d'attente, doublées à chaque erreur, 24 h au plus.
    mutating func check(_ code: String, now: Int, derive: Derive) -> Answer {
        guard let secret else { return .right }
        if let left = retry?.remaining(now: now), left > 0 { return .wait(seconds: left) }
        if derive(code, secret.salt) == secret.hash {
            failures = 0
            retry = nil
            return .right
        }
        failures += 1
        guard failures >= Self.freeTries else { return .wrong(triesLeft: Self.freeTries - failures) }
        let length = min(300 << min(failures - Self.freeTries, 12), Self.day)
        retry = Wait(start: now, length: length)
        return .wait(seconds: length)
    }

    mutating func remove() { self = Lock() }

    mutating func startPause(seconds: Int, now: Int) { pause = Wait(start: now, length: seconds) }
    mutating func endPause() { pause = nil }
    func pauseLeft(now: Int) -> Int { pause?.remaining(now: now) ?? 0 }

    /// Sortie de secours sans le code : 24 h d'attente.
    mutating func askEmergency(now: Int) {
        if isSet, emergency == nil { emergency = Wait(start: now, length: Self.day) }
    }
    mutating func cancelEmergency() { emergency = nil }
    func emergencyIsOver(now: Int) -> Bool { emergency.map { $0.remaining(now: now) == 0 } ?? false }

    /// L'horloge repart de zéro quand le téléphone redémarre : les attentes recommencent, la pause se termine.
    mutating func refresh(now: Int) {
        if let wait = retry, now < wait.start { retry?.start = now }
        if let wait = emergency, now < wait.start { emergency?.start = now }
        if let wait = pause, now < wait.start || wait.remaining(now: now) == 0 { pause = nil }
    }
}
