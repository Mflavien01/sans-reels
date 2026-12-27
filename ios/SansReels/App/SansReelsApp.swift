import SwiftUI

@main
struct SansReelsApp: App {
    @State private var model = Model()
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environment(model)
                .tint(.brand)
                .task {
                    #if DEBUG
                    // `simctl launch … -open instagram` : pour les captures automatiques.
                    model.site = UserDefaults.standard.string(forKey: "open").flatMap(Site.init)
                    #endif
                    while !Task.isCancelled {
                        model.refresh()
                        try? await Task.sleep(for: .seconds(1))
                    }
                }
        }
        .onChange(of: phase) { _, phase in
            if phase == .background { model.leaveApp() }
        }
    }
}

extension Color {
    static let brand = Color(red: 0x4A / 255, green: 0x5D / 255, blue: 0xF9 / 255)
}

extension LinearGradient {
    /// L'anneau des stories.
    static let story = LinearGradient(
        colors: [Color(red: 0.98, green: 0.49, blue: 0.12), Color(red: 0.84, green: 0.16, blue: 0.46), Color(red: 0.59, green: 0.18, blue: 0.75)],
        startPoint: .bottomLeading, endPoint: .topTrailing)
}

extension Site {
    var name: String {
        switch self {
        case .instagram: "Instagram"
        case .youtube: "YouTube"
        case .tiktok: "TikTok"
        }
    }
    var symbol: String {
        switch self {
        case .instagram: "camera.circle.fill"
        case .youtube: "play.rectangle.fill"
        case .tiktok: "music.note.tv.fill"
        }
    }
    var color: AnyShapeStyle {
        switch self {
        case .instagram: AnyShapeStyle(LinearGradient.story)
        case .youtube: AnyShapeStyle(.red)
        case .tiktok: AnyShapeStyle(.primary)
        }
    }
    var home: URL {
        switch self {
        case .instagram: URL(string: "https://www.instagram.com/")!
        case .youtube: URL(string: "https://m.youtube.com/")!
        case .tiktok: URL(string: "https://www.tiktok.com/messages")!
        }
    }
    /// TikTok n'a pas de messages dans sa version mobile : on lui demande celle d'un Mac.
    var userAgent: String? {
        self == .tiktok
            ? "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15"
            : nil
    }
}

/// « 45 s », « 12 min », « 1 h 05 ».
func duration(_ seconds: Double) -> String {
    let seconds = Int(seconds.rounded(.up))
    if seconds < 60 { return "\(seconds) s" }
    let minutes = (seconds + 59) / 60
    return minutes < 60 ? "\(minutes) min" : "\(minutes / 60) h " + String(format: "%02d", minutes % 60)
}
