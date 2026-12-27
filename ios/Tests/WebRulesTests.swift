#if canImport(WebKit)
import WebKit
import XCTest

/// Le script dans un vrai WKWebView, en monde isolé et sous une politique de sécurité stricte, comme dans l'app.
@MainActor
final class WebRulesTests: XCTestCase, WKScriptMessageHandlerWithReply {
    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) async -> (Any?, String?) {
        (["reels": false, "forYou": false, "explore": false, "shorts": false], nil)
    }

    func testHomeFeedIsHidden() async throws {
        let ios = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
        let source = try String(contentsOf: ios.appendingPathComponent("SansReels/Web/sansreels.js"), encoding: .utf8)
        let view = WKWebView(frame: CGRect(x: 0, y: 0, width: 393, height: 700))
        let content = view.configuration.userContentController
        content.addUserScript(WKUserScript(source: source, injectionTime: .atDocumentStart, forMainFrameOnly: true, in: .defaultClient))
        content.addScriptMessageHandler(self, contentWorld: .defaultClient, name: "sansReels")
        view.loadHTMLString("""
            <html><head><meta http-equiv="Content-Security-Policy" content="style-src 'self'"></head><body><main>
            <article id="post"><time>1 h</time></article></main><div><a id="tab" href="/reels/">Réels</a></div></body></html>
            """, baseURL: URL(string: "https://www.instagram.com/"))

        var state = ""
        for _ in 0..<50 where state != "hidden none" {
            try await Task.sleep(for: .milliseconds(200))
            state = try await view.evaluateJavaScript("""
                [['post', 'visibility'], ['tab', 'display']].map(([id, key]) => {
                  const e = document.getElementById(id); return e ? getComputedStyle(e)[key] : '?' }).join(' ')
                """) as? String ?? ""
        }
        XCTAssertEqual(state, "hidden none")
        let seen = try await view.evaluateJavaScript("typeof window.__sansReels") as? String
        XCTAssertEqual(seen, "undefined", "la page ne doit pas voir le script")
    }
}
#endif
