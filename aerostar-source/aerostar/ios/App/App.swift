import SwiftUI
import WebKit
@main struct AerostarOps: App { var body: some Scene { WindowGroup { Web() } } }
struct Web: UIViewRepresentable {
  func makeUIView(context: Context) -> WKWebView {
    let v = WKWebView()
    let u = Bundle.main.url(forResource: "index", withExtension: "html")!
    v.loadFileURL(u, allowingReadAccessTo: u.deletingLastPathComponent())
    return v
  }
  func updateUIView(_ v: WKWebView, context: Context) {}
}
