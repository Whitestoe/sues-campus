import SwiftUI
import WebKit

struct LearningSyncView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var busy = false
    @State private var status = L10n.text("请先完成学习通登录")
    @State private var errorVisible = false

    var body: some View {
        NavigationStack {
            ZStack(alignment: .top) {
                LearningWebView()
                if busy {
                    HStack(spacing: 8) {
                        ProgressView()
                        Text(status).font(.caption)
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 9)
                    .background(.black.opacity(0.78), in: Capsule())
                    .padding(.top, 8)
                }
            }
            .navigationTitle("学习通同步")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
                ToolbarItem(placement: .bottomBar) {
                    Button {
                        Task { await sync() }
                    } label: {
                        Label(busy ? L10n.text("正在读取") : L10n.text("读取学习通信息"), systemImage: "arrow.down.doc.fill")
                    }
                    .disabled(busy)
                }
            }
            .alert("学习通同步失败", isPresented: $errorVisible) {
                Button("确定", role: .cancel) {}
            } message: {
                Text(status)
            }
        }
    }

    private func sync() async {
        busy = true
        status = L10n.text("正在验证学习通登录")
        defer { busy = false }
        do {
            let cookies = await ChaoxingClient.cookieHeader()
            guard cookies.contains("_uid=") || cookies.contains("UID=") else {
                throw ChaoxingError.signedOut
            }
            status = L10n.text("正在读取学习通事项")
            let tasks = try await store.syncLearning(cookieHeader: cookies)
            store.applyLearning(tasks)
            dismiss()
        } catch {
            status = error.localizedDescription
            errorVisible = true
        }
    }
}

private struct LearningWebView: UIViewRepresentable {
    func makeCoordinator() -> Coordinator {
        Coordinator()
    }

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .default()
        configuration.defaultWebpagePreferences.allowsContentJavaScript = true
        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        if let url = URL(string: "https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com") {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        func webView(
            _ webView: WKWebView,
            decidePolicyFor navigationAction: WKNavigationAction,
            decisionHandler: @escaping (WKNavigationActionPolicy) -> Void
        ) {
            if navigationAction.targetFrame?.isMainFrame == false {
                decisionHandler(.allow)
                return
            }
            let url = navigationAction.request.url
            let host = url?.host?.lowercased() ?? ""
            let allowed = url?.scheme == "https" &&
                (host == "chaoxing.com" || host.hasSuffix(".chaoxing.com"))
            decisionHandler(allowed ? .allow : .cancel)
        }
    }
}
