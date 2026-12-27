import SwiftUI
import WebKit

/// Le site en plein écran, sous une fine barre : fermer, revenir, temps de réels, recharger.
struct BrowserView: View {
    let site: Site
    @Environment(Model.self) private var model
    @State private var browser: Browser?

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 22) {
                Button { model.site = nil } label: { Image(systemName: "xmark") }.accessibilityLabel("Fermer")
                Button { browser?.view.goBack() } label: { Image(systemName: "chevron.left") }.accessibilityLabel("Page précédente")
                Spacer()
                if site == .instagram { Text(reels).font(.footnote).foregroundStyle(.secondary).monospacedDigit() }
                Spacer()
                Button { browser?.reload() } label: { Image(systemName: "arrow.clockwise") }.accessibilityLabel("Recharger")
            }
            .font(.body.weight(.medium))
            .foregroundStyle(.primary)
            .padding(.horizontal, 16)
            .frame(height: 40)

            if let browser {
                if browser.failed {
                    ContentUnavailableView {
                        Label("Pas de connexion", systemImage: "wifi.slash")
                    } actions: {
                        Button("Réessayer") { browser.reload() }
                    }
                } else {
                    WebView(view: browser.view)
                }
            } else {
                Spacer()
            }
        }
        .background(Color(.systemBackground))
        .onAppear { if browser == nil { browser = Browser(site: site, model: model) } }
        .onDisappear { browser?.close() }
    }

    private var reels: String {
        if model.state.lock.pauseLeft(now: model.now) > 0 { return "En pause" }
        let left = model.state.reels.left(day: model.day)
        return left > 0 ? "Réels : \(duration(left))" : "Réels fermés"
    }
}

private struct WebView: UIViewRepresentable {
    let view: WKWebView
    func makeUIView(context: Context) -> WKWebView { view }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

@MainActor @Observable
final class Browser: NSObject {
    @ObservationIgnored let view: WKWebView
    private(set) var failed = false
    @ObservationIgnored private let model: Model
    @ObservationIgnored private let site: Site
    private static let handler = "sansReels"

    init(site: Site, model: Model) {
        self.site = site
        self.model = model
        let configuration = WKWebViewConfiguration()
        configuration.allowsInlineMediaPlayback = true
        // Sans « Version/… Safari/… », Instagram croit être dans une app et bride la page.
        configuration.applicationNameForUserAgent = "Version/18.0 Mobile/15E148 Safari/604.1"
        view = WKWebView(frame: .zero, configuration: configuration)
        view.customUserAgent = site.userAgent
        super.init()

        // Monde isolé : la page ne voit ni le script, ni la liaison avec l'app.
        let content = view.configuration.userContentController
        guard let file = Bundle.main.url(forResource: "sansreels", withExtension: "js"),
              let script = try? String(contentsOf: file, encoding: .utf8)
        else { fatalError("sansreels.js manque dans l'app") }
        content.addUserScript(WKUserScript(source: script, injectionTime: .atDocumentStart, forMainFrameOnly: true, in: .defaultClient))
        content.addScriptMessageHandler(self, contentWorld: .defaultClient, name: Self.handler)

        view.navigationDelegate = self
        view.uiDelegate = self
        view.allowsBackForwardNavigationGestures = true
        view.isOpaque = false
        view.backgroundColor = .systemBackground
        view.load(URLRequest(url: site.home))
    }

    func reload() {
        failed = false
        if view.url == nil { view.load(URLRequest(url: site.home)) } else { view.reload() }
    }

    /// Coupe le son et libère la page.
    func close() {
        view.configuration.userContentController.removeAllScriptMessageHandlers()
        view.stopLoading()
        view.pauseAllMediaPlayback(completionHandler: nil)
        view.loadHTMLString("", baseURL: nil)
    }
}

extension Browser: WKScriptMessageHandlerWithReply {
    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) async -> (Any?, String?) {
        let watching = (message.body as? [String: Any])?["watching"] as? Bool ?? false
        return (model.report(watching: watching), nil)
    }
}

extension Browser: WKNavigationDelegate, WKUIDelegate {
    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction) async -> WKNavigationActionPolicy {
        // Les cadres internes (captcha, lecteur) suivent la page ; un nouvel onglet passe par createWebViewWith.
        guard let url = action.request.url, action.targetFrame?.isMainFrame == true else { return .allow }
        switch Address.decide(url) {
        case .allow: return .allow
        case .external: await UIApplication.shared.open(url); return .cancel
        case .block: return .cancel
        }
    }

    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for action: WKNavigationAction,
                 windowFeatures: WKWindowFeatures) -> WKWebView? {
        webView.load(action.request)
        return nil
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        // -999 : navigation remplacée par une autre ; 102 : refusée par nos soins.
        let code = (error as NSError).code
        failed = code != NSURLErrorCancelled && code != 102
    }

    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) { webView.reload() }
}
