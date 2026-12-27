import Foundation

enum Site: String, CaseIterable, Identifiable {
    case instagram, youtube, tiktok
    var id: String { rawValue }
}

/// Temps de réels par jour.
struct DailyReels: Codable, Equatable {
    static let choices = [0, 5, 15, 30, 60]

    private(set) var minutes = 15
    private(set) var day = 0
    private(set) var used = 0.0

    func left(day today: Int) -> Double {
        let total = Double(minutes * 60)
        return today > day ? total : max(0, total - used)
    }

    /// Le compteur ne repart que si le jour avance : reculer la date ne rend pas de temps.
    mutating func watch(_ seconds: Double, day today: Int) {
        if today > day { (day, used) = (today, 0) }
        used += seconds
    }

    /// Choisir un temps répare aussi un compteur resté sur un jour futur.
    mutating func choose(minutes: Int, day today: Int) {
        self.minutes = minutes
        day = min(day, today)
    }
}

/// Temps passé par site, sur sept jours.
struct Stats: Codable, Equatable {
    private(set) var days: [Int: [String: Double]] = [:]

    mutating func add(_ seconds: Double, to site: Site, day: Int) {
        days[day, default: [:]][site.rawValue, default: 0] += seconds
        days = days.filter { (day - 6...day).contains($0.key) }
    }

    func seconds(_ site: Site, day: Int) -> Double { days[day]?[site.rawValue] ?? 0 }
    func total(day: Int) -> Double { Site.allCases.reduce(0) { $0 + seconds($1, day: day) } }
}

/// Plage de nuit pendant laquelle les sites sont fermés. Heures en minutes depuis minuit.
struct Sleep: Codable, Equatable {
    var isOn = false
    var start = 23 * 60
    var end = 7 * 60

    func contains(minute: Int) -> Bool {
        guard isOn, start != end else { return false }
        return start < end ? (start..<end).contains(minute) : minute >= start || minute < end
    }
}

/// Tout ce que l'app garde sur le téléphone.
/// Un champ ajouté plus tard doit être optionnel : sinon la lecture échoue après une mise à jour et le code est perdu.
struct AppState: Codable, Equatable {
    var lock = Lock()
    var reels = DailyReels()
    var stats = Stats()
    var sleep = Sleep()
    var hideForYou = true
    var hideExplore = true
    var hideShorts = true
    var hideTikTok: Bool?

    /// Ce que `sansreels.js` a le droit de montrer.
    func rules(now: Int, day: Int) -> [String: Bool] {
        let free = lock.pauseLeft(now: now) > 0
        return [
            "reels": free || reels.left(day: day) > 0,
            "forYou": free || !hideForYou,
            "explore": free || !hideExplore,
            "shorts": free || !hideShorts,
            "tiktok": free || hideTikTok == false,
        ]
    }

    func isAsleep(now: Int, minute: Int) -> Bool {
        lock.pauseLeft(now: now) == 0 && sleep.contains(minute: minute)
    }

    /// `watching` : un réel décompté est à l'écran.
    mutating func spend(_ seconds: Double, on site: Site, watching: Bool, now: Int, day: Int) {
        stats.add(seconds, to: site, day: day)
        if watching, lock.pauseLeft(now: now) == 0 { reels.watch(seconds, day: day) }
    }
}
