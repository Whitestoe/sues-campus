import Combine
import SwiftUI
import WebKit

struct AcademicSyncView: View {
    let autoStart: Bool
    init(autoStart: Bool = false) {
        self.autoStart = autoStart
    }
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @StateObject private var controller = AcademicWebController()
    @State private var showBrowser = false

    var body: some View {
        NavigationStack {
            ZStack(alignment: .top) {
                AcademicWebView(controller: controller)
                    .frame(maxWidth: showBrowser ? .infinity : 1,
                           maxHeight: showBrowser ? .infinity : 1,
                           alignment: .topLeading)
                    .opacity(showBrowser ? 1 : 0)
                    .allowsHitTesting(showBrowser)
                if controller.syncing || !controller.status.isEmpty {
                    HStack(spacing: 8) {
                        if controller.syncing {
                            ProgressView()
                        } else {
                            Image(systemName: "info.circle")
                        }
                        Text(controller.status)
                            .font(.caption)
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 9)
                    .background(.black.opacity(0.78), in: Capsule())
                    .padding(.top, 8)
                }
            }
            .navigationTitle("教务同步")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        showBrowser.toggle()
                        if showBrowser {
                            controller.status = L10n.text("请完成登录或验证后关闭网页")
                        } else {
                            controller.status = ""
                        }
                    } label: {
                        Label(showBrowser ? L10n.text("隐藏网页") : L10n.text("打开网页"),
                              systemImage: showBrowser ? "rectangle.slash" : "safari")
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") {
                        controller.cancelSync()
                        dismiss()
                    }
                }
                ToolbarItem(placement: .bottomBar) {
                    if controller.syncing {
                        Button(role: .cancel) {
                            controller.cancelSync()
                        } label: {
                            Label("取消同步", systemImage: "xmark.circle")
                        }
                    } else {
                        Button {
                            controller.startSync(userInitiated: true)
                        } label: {
                            Label("读取教务信息", systemImage: "arrow.down.doc.fill")
                        }
                    }
                }
            }
            .alert("同步失败", isPresented: $controller.showingError) {
                Button("确定", role: .cancel) {}
            } message: {
                Text(controller.status)
            }
        }
        .onAppear {
            controller.configure(
                username: store.savedAcademicUsername,
                password: store.savedAcademicPassword
            )
            if autoStart {
                controller.autoStartWhenReady()
            }
        }
        .onDisappear {
            controller.cancelSync()
        }
        .onReceive(controller.$result.compactMap { $0 }) { result in
            store.applyAcademic(result)
            dismiss()
        }
    }
}

private struct AcademicWebView: UIViewRepresentable {
    let controller: AcademicWebController

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .default()
        configuration.defaultWebpagePreferences.allowsContentJavaScript = true
        // 对齐 Android installViewportFix：教务页是桌面布局，不修正 viewport 会出现
        // 文字过小、横向溢出、登录按钮跑到屏幕外等“访问教务异常”。
        configuration.userContentController.addUserScript(
            WKUserScript(
                source: AcademicWebController.viewportFix,
                injectionTime: .atDocumentEnd,
                forMainFrameOnly: false
            )
        )
        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = controller
        webView.allowsBackForwardNavigationGestures = true
        let autoStarted = controller.attach(webView)
        if !autoStarted, let url = AcademicWebController.academicURL("/student/login") {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {}
}

@MainActor
private final class AcademicWebController: NSObject, ObservableObject, WKNavigationDelegate {
    @Published var syncing = false
    @Published var status = ""
    @Published var showingError = false
    @Published var result: AcademicSyncResult?

    private weak var webView: WKWebView?
    private var watchdog: DispatchWorkItem?
    private var phase: Phase = .login
    private var pollCount = 0
    private var parsedCourses: AcademicSyncResult?
    private var historyTerms: [AcademicTermSnapshot] = []
    private var historyExamIndex = 0
    /// 部分学期考试页读取失败时记录学期名，完成后提示“部分同步”，
    /// 与 Android `AcademicStore` 的部分成功日志同语义。
    private var skippedTerms: [String] = []
    private var username = ""
    private var password = ""
    /// 已自动填写过登录表单，等待教务跳转后继续同步。
    private var loginFilled = false
    /// 登录页 JS 尚未渲染出表单时的重试次数。
    private var loginProbeRetries = 0
    /// 每轮同步的代际号：取消或重新开始都会 +1，旧轮询回调据此直接丢弃。
    private var generation = 0
    /// 当前这一轮加载对应的代际；取消/失败/完成后旧导航的 didFinish 不能再推进状态机。
    private var navigationGeneration = 0
    /// 最近一次开始加载的 WKNavigation；用于丢弃被新导航取代后迟到的失败回调。
    private weak var activeNavigation: WKNavigation?
    /// 会话失效后的自动重登次数：整轮最多 1 次，避免反复重放密码触发锁定。
    private var reloginAttempts = 0
    private var autoStartRequested = false

    private enum Phase {
        case login
        case waitingCoursePage
        case pollingCourses
        case pollingHistory
        case waitingExamPage
        case pollingExams
        case pollingScores
        case waitingExamPageForHistory
        case pollingHistoryExams
    }

    @discardableResult
    func attach(_ webView: WKWebView) -> Bool {
        self.webView = webView
        if autoStartRequested {
            autoStartRequested = false
            startSync(userInitiated: true)
            return true
        }
        return false
    }

    /// 从成绩/考试页下拉刷新进入时，等 WebView 挂载且凭证配置完成后再自动开始整轮读取。
    func autoStartWhenReady() {
        guard webView != nil else {
            autoStartRequested = true
            return
        }
        startSync(userInitiated: true)
    }

    static func academicURL(_ path: String) -> URL? {
        URL(string: "https://jxfw.sues.edu.cn\(path)")
    }

    /// 与 Android `installViewportFix` 等价：强制 device-width + 禁止缩放，
    /// 并给宽表格补横向滚动，否则教务桌面版页面在 iPhone 上只能看到左上角。
    static let viewportFix = #"""
    (() => {
      const content = 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no';
      let meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement('meta');
        meta.name = 'viewport';
        document.head.appendChild(meta);
      }
      meta.setAttribute('content', content);
      if (!document.getElementById('__sues_academic_fit__')) {
        const style = document.createElement('style');
        style.id = '__sues_academic_fit__';
        style.textContent = [
          'html,body{min-width:0!important;max-width:100%!important;overflow-x:auto!important}',
          'table{max-width:100%!important}',
          'img{max-width:100%!important;height:auto!important}'
        ].join('');
        document.head.appendChild(style);
      }
    })();
    """#

    func cancelSync() {
        let wasSyncing = syncing
        generation += 1
        disarmWatchdog()
        if wasSyncing {
            syncing = false
            pollCount = 60 * 1024
            status = L10n.text("已取消同步")
        }
        webView?.stopLoading()
    }

    func configure(username: String, password: String) {
        self.username = username
        self.password = password
    }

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
            (host == "sues.edu.cn" || host.hasSuffix(".sues.edu.cn"))
        decisionHandler(allowed ? .allow : .cancel)
    }

    func startSync(userInitiated: Bool = false, restarting: Bool = false) {
        guard let webView else { return }
        // 已在同步中时忽略重复入口；仅“登录完成后自动续跑”允许显式重启当前轮。
        if syncing && !restarting { return }
        generation += 1
        navigationGeneration = generation
        if userInitiated { reloginAttempts = 0 }
        loginProbeRetries = 0
        // 重新同步必须清掉上一轮残留，否则半途失败会把旧学期/旧成绩混进这次结果。
        syncing = true
        skippedTerms = []
        parsedCourses = nil
        historyTerms = []
        historyExamIndex = 0
        pollCount = 0
        loginFilled = false
        // 整轮包含 5 个学期 × 3 类页面，180s 会误杀正常流程。
        armWatchdog(420)
        status = L10n.text("正在打开课程表页面")
        phase = .waitingCoursePage
        if let url = Self.academicURL("/student/for-std/course-table") {
            webView.load(URLRequest(url: url))
        }
    }

    /// 整轮同步的兜底超时：多学期串行 + 轮询在网络抖动/未连 VPN 时可能长时间无进展，
    /// Android 侧依靠轮询上限失败，这里用独立看门狗保证界面一定能退出 loading。
    private func armWatchdog(_ seconds: TimeInterval = 420) {
        watchdog?.cancel()
        let expectedGeneration = generation
        let item = DispatchWorkItem { [weak self] in
            guard let self, self.syncing, self.generation == expectedGeneration else { return }
            self.fail(L10n.text("同步超时，请确认已登录并连接 VPN 后重试"))
        }
        watchdog = item
        DispatchQueue.main.asyncAfter(deadline: .now() + seconds, execute: item)
    }

    private func disarmWatchdog() {
        watchdog?.cancel()
        watchdog = nil
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        guard navigationGeneration == generation else { return }
        // 同一轮同步里会连续加载登录页/课程页/成绩页；被新导航取代的旧 didFinish 不能推进状态机。
        if let navigation, let activeNavigation, navigation !== activeNavigation { return }
        let expectedGeneration = generation
        switch phase {
        case .login:
            guard !username.isEmpty && !password.isEmpty else { return }
            // 刚自动填写过登录表单：等跳转完成、页面上没有密码框，说明已登录成功，
            // 直接续跑同步，用户不需要再点一次「读取教务信息」。
            webView.evaluateJavaScript(Self.passwordFieldScript) { [weak self] value, _ in
                guard let self, self.generation == expectedGeneration else { return }
                let hasPasswordField = (value as? Bool) ?? (Self.unwrapJavaScript(value) == "true")
                if !hasPasswordField {
                    // 仍在登录页但表单还没渲染出来：稍等再探测，避免把“页面加载中”当成已登录。
                    let path = webView.url?.path ?? ""
                    if path.contains("/login"), self.loginProbeRetries < 3 {
                        self.loginProbeRetries += 1
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { [weak self] in
                            guard let self, self.generation == expectedGeneration else { return }
                            self.webView(webView, didFinish: nil)
                        }
                        return
                    }
                    // 登录页已跳走（已登录或刚登录成功），直接进入同步，避免用户再点一次。
                    self.loginProbeRetries = 0
                    self.loginFilled = false
                    if self.syncing {
                        self.startSync(restarting: true)
                    } else {
                        self.status = L10n.text("已登录教务系统，点「读取教务信息」开始同步")
                    }
                    return
                }
                self.loginProbeRetries = 0
                if self.loginFilled {
                    // 填完仍停在登录页：只尝试一次，避免反复提交造成账号被锁。
                    self.loginFilled = false
                    self.fail(L10n.text("自动登录失败，请点「打开网页」手动登录后重试"))
                    return
                }
                webView.evaluateJavaScript(
                    Self.loginScript(username: self.username, password: self.password)
                ) { [weak self] value, _ in
                    guard let self, self.generation == expectedGeneration else { return }
                    let result = Self.unwrapJavaScript(value)
                    if result == "FILLED" {
                        self.loginFilled = true
                        self.status = L10n.text("已自动填写账号，等待登录完成…")
                    } else if result == "NO_FORM" {
                        self.status = L10n.text("未找到登录表单，请点「打开网页」手动登录")
                    }
                }
            }
        case .waitingCoursePage:
            guard syncing else { return }
            phase = .pollingCourses
            pollCount = 0
            status = L10n.text("正在读取课程表")
            webView.evaluateJavaScript(Self.courseScript)
            pollVariable("__suesCourseData") { [weak self] value in
                self?.finishCourses(value, webView: webView)
            }
        case .waitingExamPage:
            guard syncing else { return }
            phase = .pollingExams
            pollCount = 0
            status = L10n.text("正在读取考试安排")
            webView.evaluateJavaScript(Self.examScript)
            pollVariable("__suesExamHtml") { [weak self] value in
                self?.finishExams(value, webView: webView)
            }
        case .waitingExamPageForHistory:
            guard syncing else { return }
            phase = .pollingHistoryExams
            pollCount = 0
            status = L10n.text("正在读取历史学期考试")
            webView.evaluateJavaScript(Self.examScript)
            pollVariable("__suesExamHtml") { [weak self] value in
                self?.finishHistoryExam(value, webView: webView)
            }
        default:
            break
        }
    }

    func webView(
        _ webView: WKWebView,
        didStartProvisionalNavigation navigation: WKNavigation!
    ) {
        activeNavigation = navigation
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        handleNavigationFailure(error, navigation: navigation)
    }

    func webView(
        _ webView: WKWebView,
        didFailProvisionalNavigation navigation: WKNavigation!,
        withError error: Error
    ) {
        handleNavigationFailure(error, navigation: navigation)
    }

    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        guard syncing else { return }
        fail(L10n.text("教务页面异常退出，请重试。"))
    }

    /// 页面加载失败（断网、VPN 掉线、DNS 失败）时必须结束同步，
    /// 否则多学期串行流程会永远停在 `syncing = true`，弹层无法关闭。
    private func handleNavigationFailure(_ error: Error, navigation: WKNavigation?) {
        guard syncing else { return }
        // 新导航开始后，旧导航迟到的失败回调不能再结束当前这一轮同步。
        if let navigation, let activeNavigation, navigation !== activeNavigation { return }
        let nsError = error as NSError
        // 被新导航取代的加载会报 -999，属于正常流程，不算失败。
        if nsError.domain == NSURLErrorDomain, nsError.code == NSURLErrorCancelled {
            return
        }
        // 历史学期考试页失败时跳过该学期，而不是让整轮同步作废（Android 同语义）。
        if phase == .waitingExamPageForHistory, historyExamIndex < historyTerms.count {
            let termName = historyTerms[historyExamIndex].name
            skippedTerms.append(termName)
            status = L10n.format("跳过 %@ 的考试页", termName)
            historyExamIndex += 1
            loadNextHistoryExam()
            return
        }
        // 与 Android `CampusNetworkProbe` 同语义：先探一次 jxfw 是否可达，
        // 不可达时提示连校园网/VPN，而不是把原始 NSURLError 抛给用户。
        let detail = error.localizedDescription
        let requestGeneration = generation
        Task { [weak self] in
            let reachable = await AcademicNetworkProbe.isAvailable()
            await MainActor.run {
                // 探测期间可能已取消并开始新一轮同步；旧探测不能结束新任务。
                guard let self, self.syncing, self.generation == requestGeneration else { return }
                if reachable {
                    self.fail(L10n.format("页面加载失败：%@", detail))
                } else {
                    self.fail(L10n.text("无法访问教务系统：请连接校园网或 VPN 后重试"))
                }
            }
        }
    }

    private func pollVariable(
        _ name: String,
        attempts: Int = 60,
        completion: @escaping (String) -> Void
    ) {
        guard let webView, syncing else { return }
        pollVariable(
            name,
            attempts: attempts,
            generation: generation,
            webView: webView,
            completion: completion
        )
    }

    /// 递归轮询必须一直沿用发起时的 generation，不能在每次递归时重新读取当前值，
    /// 否则旧轮次的定时回调会“继承”新一轮的代数并干扰新页面。
    private func pollVariable(
        _ name: String,
        attempts: Int,
        generation expectedGeneration: Int,
        webView: WKWebView,
        completion: @escaping (String) -> Void
    ) {
        guard syncing, generation == expectedGeneration else { return }
        pollCount += 1
        webView.evaluateJavaScript("window['\(name)'] || ''") { [weak self] value, _ in
            guard let self, self.syncing, self.generation == expectedGeneration else { return }
            let text = Self.unwrapJavaScript(value)
            if !text.isEmpty {
                completion(text)
            } else if self.pollCount < attempts {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { [weak self] in
                    guard let self, self.syncing, self.generation == expectedGeneration else {
                        return
                    }
                    self.pollVariable(
                        name,
                        attempts: attempts,
                        generation: expectedGeneration,
                        webView: webView,
                        completion: completion
                    )
                }
            } else {
                self.fail(L10n.text("教务页面未返回数据，请确认已登录并连接 VPN"))
            }
        }
    }

    private func finishCourses(_ encoded: String, webView: WKWebView) {
        guard syncing else { return }
        if encoded == "NEED_LOGIN" {
            // 会话过期：有已保存账号就自动重登一次，登完由 didFinish(.login) 续跑同步；
            // 没保存账号则明确提示去网页登录，避免“输出未返回数据”误导。
            guard !username.isEmpty, !password.isEmpty else {
                fail(L10n.text("教务登录已失效，请点「打开网页」手动登录后重试"))
                return
            }
            guard reloginAttempts < 1 else {
                fail(L10n.text("教务登录状态异常，请点「打开网页」手动登录后重试"))
                return
            }
            reloginAttempts += 1
            syncing = true
            phase = .login
            loginFilled = false
            status = L10n.text("教务登录已失效，正在重新登录")
            let expectedGeneration = generation
            webView.evaluateJavaScript(
                Self.loginScript(username: username, password: password)
            ) { [weak self] value, _ in
                guard let self, self.generation == expectedGeneration else { return }
                if Self.unwrapJavaScript(value) == "FILLED" {
                    self.loginFilled = true
                    self.status = L10n.text("已自动填写账号，等待登录完成…")
                } else {
                    self.fail(L10n.text("教务登录已失效，请点「打开网页」手动登录后重试"))
                }
            }
            return
        }
        guard encoded != "ERROR",
              let parsed = try? AcademicParser.parseCourses(base64: encoded) else {
            fail(L10n.text("课程表数据无法识别"))
            return
        }
        parsedCourses = parsed
        if !parsed.semesterIds.isEmpty, !parsed.semesterId.isEmpty {
            phase = .pollingHistory
            pollCount = 0
            status = L10n.text("正在读取历史学期课表")
            webView.evaluateJavaScript(
                Self.historyScript(
                    semesterIds: parsed.semesterIds,
                    currentTermId: parsed.semesterId
                )
            )
            pollVariable("__suesHistory", attempts: 240) { [weak self] value in
                self?.finishHistory(value, webView: webView)
            }
        } else {
            beginExams(webView)
        }
    }

    private func finishHistory(_ encoded: String, webView: WKWebView) {
        if encoded != "ERROR",
           let terms = try? AcademicParser.parseHistory(base64: encoded) {
            historyTerms = terms
        }
        beginExams(webView)
    }

    private func beginExams(_ webView: WKWebView) {
        phase = .waitingExamPage
        status = L10n.text("课程表已读取，正在打开考试页面")
        if let url = Self.academicURL("/student/for-std/exam-arrange") {
            webView.load(URLRequest(url: url))
        }
    }

    private func finishExams(_ encoded: String, webView: WKWebView) {
        guard syncing else { return }
        guard var result = parsedCourses else {
            fail(L10n.text("课程数据缺失，请重试"))
            return
        }
        // 考试页只是整轮的一部分：解码/解析失败时保留已读到的课程与历史，
        // 不能因为一个页面把整轮结果作废。
        if encoded != "ERROR",
           let data = Data(base64Encoded: encoded),
           let html = String(data: data, encoding: .utf8),
           let exams = try? AcademicParser.parseExams(html: html),
           !exams.isEmpty {
            result.exams = exams
        } else {
            status = L10n.text("考试页无法解析，保留原有考试")
        }
        parsedCourses = result
        if !result.studentInternalId.isEmpty && !result.semesterIds.isEmpty {
            status = L10n.text("正在读取本学期成绩")
            phase = .pollingScores
            pollCount = 0
            webView.evaluateJavaScript(
                Self.profileScript(
                    studentId: result.studentInternalId,
                    semesterIds: result.semesterIds
                )
            )
            pollVariable("__suesProfileScores") { [weak self] value in
                self?.finishScores(value, fallback: result)
            }
        } else {
            result.history = historyTerms
            parsedCourses = result
            if historyTerms.isEmpty {
                complete(result)
            } else {
                beginHistoryExams()
            }
        }
    }

    private func finishScores(_ encoded: String, fallback: AcademicSyncResult) {
        var result = fallback
        if encoded != "ERROR",
           let scores = try? AcademicParser.parseScores(base64: encoded),
           !scores.isEmpty {
            result.scores = scores
        }
        result.history = historyTerms
        parsedCourses = result
        if historyTerms.isEmpty {
            complete(result)
        } else {
            beginHistoryExams()
        }
    }

    private func beginHistoryExams() {
        historyExamIndex = 0
        loadNextHistoryExam()
    }

    private func loadNextHistoryExam() {
        guard let webView else { return }
        guard historyExamIndex < historyTerms.count else {
            if var result = parsedCourses {
                result.history = historyTerms
                complete(result)
            }
            return
        }
        let term = historyTerms[historyExamIndex]
        phase = .waitingExamPageForHistory
        status = L10n.format("正在读取 %@ 考试 (%lld/%lld)", term.name, historyExamIndex + 1, historyTerms.count)
        guard var components = URLComponents(
            string: "https://jxfw.sues.edu.cn/student/for-std/exam-arrange"
        ) else {
            fail(L10n.text("考试页面地址无效"))
            return
        }
        components.queryItems = [URLQueryItem(name: "semester", value: term.id)]
        guard let url = components.url else {
            fail(L10n.text("学期编号无效，无法打开考试页面"))
            return
        }
        webView.load(URLRequest(url: url))
    }

    private func finishHistoryExam(_ encoded: String, webView: WKWebView) {
        if encoded != "ERROR",
           let data = Data(base64Encoded: encoded),
           let html = String(data: data, encoding: .utf8),
           let exams = try? AcademicParser.parseExams(html: html),
           !exams.isEmpty,
           historyExamIndex < historyTerms.count {
            historyTerms[historyExamIndex].exams = exams
        }
        historyExamIndex += 1
        loadNextHistoryExam()
    }

    private func complete(_ result: AcademicSyncResult) {
        syncing = false
        generation += 1
        disarmWatchdog()
        if skippedTerms.isEmpty {
            status = L10n.text("教务信息已更新")
        } else {
            // 部分成功不能显示成完全成功，否则用户会以为历史考试已经补齐。
            status = L10n.format(
                "教务信息已更新（%lld 个学期考试未读取：%@）",
                skippedTerms.count,
                skippedTerms.joined(separator: L10n.text("、"))
            )
        }
        self.result = result
    }

    private func fail(_ message: String) {
        syncing = false
        generation += 1
        disarmWatchdog()
        status = message
        showingError = true
    }

    private static func unwrapJavaScript(_ value: Any?) -> String {
        guard let value else { return "" }
        if let text = value as? String {
            return text
        }
        return String(describing: value)
    }

    private static let passwordFieldScript = "!!document.querySelector('input[type=password]')"

    private static func loginScript(username: String, password: String) -> String {
        let values = try? JSONSerialization.data(withJSONObject: [username, password])
        let json = values.flatMap { String(data: $0, encoding: .utf8) } ?? "[\"\",\"\"]"
        return #"""
        (() => {
          const credentials = __CREDENTIALS__;
          const inputs = [...document.querySelectorAll('input')].filter(input =>
            !input.disabled && input.type !== 'hidden' &&
            (input.offsetWidth > 0 || input.offsetHeight > 0)
          );
          const passwordInput = inputs.find(input => input.type === 'password');
          const usernameInput = inputs.find(input =>
            input !== passwordInput &&
            /user|account|login|student|name|no|id/i.test(
              [input.name, input.id, input.placeholder, input.autocomplete].join(' ')
            )
          ) || inputs.find(input =>
            input !== passwordInput && ['text','tel',''].includes(input.type)
          );
          if (!usernameInput || !passwordInput) return 'NO_FORM';
          const setValue = (input, value) => {
            const setter = Object.getOwnPropertyDescriptor(
              HTMLInputElement.prototype, 'value'
            ).set;
            setter.call(input, value);
            ['input','change','blur'].forEach(type =>
              input.dispatchEvent(new Event(type, { bubbles: true }))
            );
          };
          setValue(usernameInput, credentials[0]);
          setValue(passwordInput, credentials[1]);
          // 只填写不提交等于没登录；等框架完成校验后再点一次登录按钮。
          const submit = [...document.querySelectorAll('button, input[type="submit"], a[role="button"]')]
            .find(element => /登录|login|sign\s?in|submit/i.test(
              [element.textContent, element.value].join(' ')
            ));
          if (submit) {
            setTimeout(() => submit.click(), 250);
          }
          return 'FILLED';
        })();
        """#
        .replacingOccurrences(of: "__CREDENTIALS__", with: json)
    }

    private static let courseScript = #"""
    window.__suesCourseData = '';
    (async () => {
      // 会话失效时服务端会 302 到登录页，此时页面是登录表单，直接标记需要重登，
      // 而不是空等 30 秒后报“教务页面未返回数据”。
      if (document.querySelector('input[type=password]')) {
        window.__suesCourseData = 'NEED_LOGIN';
        return;
      }
      for (let attempt = 0; attempt < 30; attempt++) {
        const resource = performance.getEntriesByType('resource')
          .map(entry => entry.name)
          .filter(name => name.includes('/student/for-std/course-table/get-data'))
          .pop();
        if (resource) {
          const response = await fetch(resource, { credentials: 'include' });
          if (!response.ok) { window.__suesCourseData = 'ERROR'; return; }
          const data = await response.json();
          if (!Array.isArray(data.lessons)) { window.__suesCourseData = 'ERROR'; return; }
          let semesterId = data.lessons[0]?.semester?.id || '';
          if (!semesterId) {
            const select = document.getElementById('add-drop-take-semesters');
            semesterId = select?.querySelector('option[value]:not([value="all"])')?.value || '';
          }
          const select = document.getElementById('add-drop-take-semesters');
          const semesterIds = select
            ? Array.from(select.querySelectorAll('option'))
                .map(option => option.value)
                .filter(value => value && value !== 'all')
            : (semesterId ? [semesterId] : []);
          let courseData = null;
          if (semesterId) {
            try {
              const detail = await fetch(
                '/student/for-std/course-table/semester/' +
                encodeURIComponent(semesterId) + '/print-data?' +
                'vpn-12-o2-jxfw.sues.edu.cn' +
                '&semesterId=' + encodeURIComponent(semesterId) +
                '&hasExperiment=true',
                { credentials: 'include' }
              );
              if (detail.ok) courseData = await detail.json();
            } catch (_) {}
          }
          const compact = {
            currentWeek: data.currentWeek,
            semester: data.lessons[0]?.semester?.nameZh || '',
            startDate: data.lessons[0]?.semester?.startDate || '',
            semesterIds: semesterIds,
            termId: semesterId,
            studentInternalId: courseData?.studentTableVms?.[0]?.id || '',
            student: (() => {
              const vm = courseData?.studentTableVms?.[0];
              if (!vm) return null;
              return {
                name: vm.name || '',
                code: vm.code || '',
                grade: vm.grade || '',
                department: vm.department || '',
                major: vm.major || '',
                adminclass: vm.adminclass || ''
              };
            })(),
            courseDetails: (() => {
              const vm = courseData?.studentTableVms?.[0];
              if (!vm) return {};
              const rows = [].concat(
                vm.activities || [],
                vm.lessonSearchVms || [],
                vm.arrangedLessonSearchVms || []
              );
              const map = {};
              const nameOf = (value) => {
                if (!value) return '';
                if (typeof value === 'string') return value;
                return value.nameZh || value.name || '';
              };
              for (const row of rows) {
                const course = row && row.course;
                if (!course) continue;
                const name = (course.nameZh || '').trim();
                const code = (course.code || '').trim();
                const key = code || name;
                if (!key) continue;
                const period = row.periodInfo || row.requiredPeriodInfo || {};
                map[key] = {
                  name: name,
                  code: code,
                  courseType: nameOf(course.courseType),
                  examMode: nameOf(course.defaultExamMode),
                  openDepartment: nameOf(course.defaultOpenDepart),
                  teachingFormat: (course.lessonType || '').split(/\s+/).filter(Boolean).join('、'),
                  credit: course.credits === undefined ? null : course.credits,
                  totalHours: period.total === undefined ? null : period.total
                };
              }
              return map;
            })(),
            // 当前学期的结构化课表（weekIndexes/weekday/startUnit），优先于 scheduleText 文本行。
            activities: (courseData?.studentTableVms?.[0]?.activities || []),
            lessons: data.lessons.map(lesson => ({
              course: {
                nameZh: lesson.course?.nameZh || '',
                code: lesson.course?.code || ''
              },
              teacherAssignmentString: lesson.teacherAssignmentString || '',
              scheduleText: {
                dateTimePlacePersonText: {
                  text: lesson.scheduleText?.dateTimePlacePersonText?.text || ''
                }
              }
            }))
          };
          window.__suesCourseData = btoa(unescape(encodeURIComponent(JSON.stringify(compact))));
          return;
        }
        await new Promise(resolve => setTimeout(resolve, 500));
      }
      window.__suesCourseData = 'ERROR';
    })().catch(() => { window.__suesCourseData = 'ERROR'; });
    'STARTED';
    """#

    private static func historyScript(semesterIds: [String], currentTermId: String) -> String {
        let idsData = try? JSONSerialization.data(withJSONObject: semesterIds)
        let currentData = try? JSONSerialization.data(withJSONObject: [currentTermId])
        let idsJson = idsData.flatMap { String(data: $0, encoding: .utf8) } ?? "[]"
        let currentJson = currentData.flatMap { String(data: $0, encoding: .utf8) } ?? "[\"\"]"
        return #"""
        window.__suesHistory = '';
        (async () => {
          const suffix = 'vpn-12-o2-jxfw.sues.edu.cn';
          const ids = __SEMESTER_IDS__;
          const currentId = __CURRENT_ID__[0];
          const readJson = async (url) => {
            const response = await fetch(url, { credentials: 'include' });
            if (!response.ok) return null;
            return await response.json();
          };
          const nameById = {};
          const select = document.getElementById('add-drop-take-semesters');
          if (select) {
            Array.from(select.querySelectorAll('option')).forEach(option => {
              nameById[option.value] = (option.textContent || '').trim();
            });
          }
          const compactPrint = (data) => {
            const vm = data && data.studentTableVms && data.studentTableVms[0];
            const activities = vm && Array.isArray(vm.activities) ? vm.activities : [];
            return { studentTableVms: [{ activities: activities }] };
          };
          const terms = [];
          for (const id of ids) {
            if (id === currentId) continue;
            try {
              const info = await readJson(
                '/student/ws/semester/get/' + encodeURIComponent(id) + '?' + suffix
              );
              const data = await readJson(
                '/student/for-std/course-table/semester/' + encodeURIComponent(id) +
                '/print-data?' + suffix +
                '&semesterId=' + encodeURIComponent(id) + '&hasExperiment=true'
              );
              if (!data) continue;
              terms.push({
                id: id,
                name: (info && info.nameZh) || nameById[id] || id,
                startDate: (info && info.startDate) || '',
                printData: compactPrint(data)
              });
            } catch (_) {}
          }
          window.__suesHistory = btoa(unescape(encodeURIComponent(
            JSON.stringify({ terms: terms })
          )));
        })().catch(() => { window.__suesHistory = 'ERROR'; });
        'STARTED';
        """#
        .replacingOccurrences(of: "__SEMESTER_IDS__", with: idsJson)
        .replacingOccurrences(of: "__CURRENT_ID__", with: currentJson)
    }

    private static let examScript = #"""
    window.__suesExamHtml = '';
    (() => {
      const publish = () => {
        const table = document.querySelector('#exams');
        if (!table) return false;
        window.__suesExamHtml = btoa(unescape(encodeURIComponent(table.outerHTML)));
        return true;
      };
      if (publish()) return 'READY';
      const observer = new MutationObserver(() => {
        if (publish()) observer.disconnect();
      });
      observer.observe(document.documentElement, { childList: true, subtree: true });
      setTimeout(() => {
        observer.disconnect();
        if (!window.__suesExamHtml) window.__suesExamHtml = 'ERROR';
      }, 15000);
      return 'WAITING';
    })();
    """#

    private static func profileScript(studentId: String, semesterIds: [String]) -> String {
        let idData = try? JSONSerialization.data(withJSONObject: [studentId])
        let semestersData = try? JSONSerialization.data(withJSONObject: semesterIds)
        let idJson = idData.flatMap { String(data: $0, encoding: .utf8) } ?? "[\"\"]"
        let semestersJson = semestersData.flatMap { String(data: $0, encoding: .utf8) } ?? "[]"
        return #"""
        window.__suesProfileScores = '';
        (async () => {
          const suffix = 'vpn-12-o2-jxfw.sues.edu.cn';
          const studentId = __STUDENT_ID__[0];
          const semesterIds = __SEMESTER_IDS__;
          const getText = async (url) => {
            const response = await fetch(url, { credentials: 'include' });
            if (!response.ok) throw new Error('HTTP ' + response.status);
            return response.text();
          };
          let student = null;
          const scores = {};
          for (const id of semesterIds) {
            try {
              const text = await getText(
                '/student/for-std/grade/sheet/info/' +
                encodeURIComponent(studentId) + '?' + suffix +
                '&semester=' + encodeURIComponent(id)
              );
              scores[id] = JSON.parse(text);
            } catch (_) {
              scores[id] = {};
            }
          }
          window.__suesProfileScores = btoa(unescape(encodeURIComponent(
            JSON.stringify({ student, scores })
          )));
        })().catch(error => {
          window.__suesProfileScores = 'ERROR:' + error.message;
        });
        'STARTED';
        """#
        .replacingOccurrences(of: "__STUDENT_ID__", with: idJson)
        .replacingOccurrences(of: "__SEMESTER_IDS__", with: semestersJson)
    }
}
