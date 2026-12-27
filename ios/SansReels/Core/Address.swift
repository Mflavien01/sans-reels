import Foundation

/// Où mène un lien : dans l'app, dans Safari, ou nulle part.
enum Address: Equatable {
    case allow, external, block

    static func decide(_ url: URL) -> Address {
        switch url.scheme?.lowercased() {
        case "https", "http": break
        case "about", "blob": return .allow
        case "mailto", "tel": return .external
        default: return .block // instagram://, vnd.youtube:// : ouvriraient la vraie app.
        }
        let host = (url.host ?? "").lowercased()
        let path = url.path

        if host == "applink.instagram.com" { return .block }
        if host == "l.instagram.com" { return .external }
        if host.isPart(of: "instagram.com") { return .allow }
        if host.isPart(of: "youtube.com") { return path == "/redirect" ? .external : .allow }
        if host == "youtu.be" { return .allow }
        if host.isPart(of: "tiktok.com") { return path.hasPrefix("/link/") ? .external : .allow }
        if host.isPart(of: "onelink.me") { return .block } // « Ouvrir dans l'app » de TikTok.

        // Connexion et consentement seulement : le reste de Facebook et de Google s'ouvre dans Safari.
        if host.isPart(of: "facebook.com") {
            let login = #"^/(v[\d.]+/)?(login|dialog|oauth|checkpoint|two_step_verification|recover|privacy/consent)(/|\.php|$)"#
            return path.range(of: login, options: .regularExpression) != nil ? .allow : .external
        }
        if host.range(of: #"^(accounts|consent)\.google\.[a-z]{2,3}(\.[a-z]{2})?$"#, options: .regularExpression) != nil { return .allow }
        return .external
    }
}

private extension String {
    func isPart(of domain: String) -> Bool { self == domain || hasSuffix("." + domain) }
}
