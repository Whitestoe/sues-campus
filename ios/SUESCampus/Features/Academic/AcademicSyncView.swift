import Combine
import SwiftUI
import WebKit

struct AcademicSyncView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @StateObject private var controller = AcademicWebController()

    var body: some View {
        NavigationStack {
            ZStack(alignment: .top) {
                AcademicWebView(controller: controller)
                if controller.syncing {
                    HStack(spacing: 8) {
                        ProgressView()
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
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
                ToolbarItem(placement: .bottomBar) {
                    Button {
                        controller.startSync()
                    } label: {
                        if controller.syncing {
                            ProgressView()
                        } else {
                            Label("读取教务信息", systemImage: "arrow.down.doc.fill")
                        }
                    }
                    .disabled(controller.syncing)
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
        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = controller
        webView.allowsBackForwardNavigationGestures = true
        controller.attach(webView)
        webView.load(URLRequest(url: URL(string: "https://jxfw.sues.edu.cn/student/login")!))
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
    private var phase: Phase = .login
    private var pollCount = 0
    private var parsedCourses: AcademicSyncResult?
    private var username = ""
    private var password = ""

    private enum Phase {
        case login
        case waitingCoursePage
        case pollingCourses
        case waitingExamPage
        case pollingExams
        case pollingScores
    }

    func attach(_ webView: WKWebView) {
        self.webView = webView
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

    func startSync() {
        guard let webView else { return }
        syncing = true
        status = "正在打开课程表页面"
        phase = .waitingCoursePage
        webView.load(URLRequest(url: URL(string: "https://jxfw.sues.edu.cn/student/for-std/course-table")!))
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        switch phase {
        case .login:
            if !username.isEmpty && !password.isEmpty {
                webView.evaluateJavaScript(Self.loginScript(username: username, password: password))
            }
        case .waitingCoursePage:
            phase = .pollingCourses
            pollCount = 0
            status = "正在读取课程表"
            webView.evaluateJavaScript(Self.courseScript)
            pollVariable("__suesCourseData") { [weak self] value in
                self?.finishCourses(value, webView: webView)
            }
        case .waitingExamPage:
            phase = .pollingExams
            pollCount = 0
            status = "正在读取考试安排"
            webView.evaluateJavaScript(Self.examScript)
            pollVariable("__suesExamHtml") { [weak self] value in
                self?.finishExams(value, webView: webView)
            }
        default:
            break
        }
    }

    private func pollVariable(_ name: String, completion: @escaping (String) -> Void) {
        guard let webView else { return }
        pollCount += 1
        webView.evaluateJavaScript("window['\(name)'] || ''") { [weak self] value, _ in
            guard let self else { return }
            let text = Self.unwrapJavaScript(value)
            if !text.isEmpty {
                completion(text)
            } else if self.pollCount < 60 {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
                    self.pollVariable(name, completion: completion)
                }
            } else {
                self.fail("教务页面未返回数据，请确认已登录并连接 VPN")
            }
        }
    }

    private func finishCourses(_ encoded: String, webView: WKWebView) {
        guard encoded != "ERROR",
              let parsed = try? AcademicParser.parseCourses(base64: encoded) else {
            fail("课程表数据无法识别")
            return
        }
        parsedCourses = parsed
        phase = .waitingExamPage
        status = "课程表已读取，正在打开考试页面"
        webView.load(URLRequest(url: URL(string: "https://jxfw.sues.edu.cn/student/for-std/exam-arrange")!))
    }

    private func finishExams(_ encoded: String, webView: WKWebView) {
        guard encoded != "ERROR",
              let data = Data(base64Encoded: encoded),
              let html = String(data: data, encoding: .utf8),
              var result = parsedCourses else {
            fail("考试数据无法识别")
            return
        }
        result.exams = (try? AcademicParser.parseExams(html: html)) ?? []
        parsedCourses = result
        if !result.studentInternalId.isEmpty && !result.semesterIds.isEmpty {
            status = "正在读取本学期成绩"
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
            complete(result)
        }
    }

    private func finishScores(_ encoded: String, fallback: AcademicSyncResult) {
        var result = fallback
        if encoded != "ERROR",
           let scores = try? AcademicParser.parseScores(base64: encoded),
           !scores.isEmpty {
            result.scores = scores
        }
        complete(result)
    }

    private func complete(_ result: AcademicSyncResult) {
        syncing = false
        status = "教务信息已更新"
        self.result = result
    }

    private func fail(_ message: String) {
        syncing = false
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
          return 'FILLED';
        })();
        """#
        .replacingOccurrences(of: "__CREDENTIALS__", with: json)
    }

    private static let courseScript = #"""
    window.__suesCourseData = '';
    (async () => {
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
            studentInternalId: courseData?.studentTableVms?.[0]?.id || '',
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
