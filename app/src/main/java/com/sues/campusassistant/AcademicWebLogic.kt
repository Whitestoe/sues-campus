package com.sues.campusassistant

import com.sues.campusassistant.data.AcademicParser
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.StudentProfile
import org.json.JSONObject
import java.net.URI
import java.util.Locale

/**
 * 教务 WebView 的纯 Kotlin 判定与合并逻辑（不依赖 Android），可直接用 JVM JUnit 覆盖。
 *
 * 成绩 payload 约定（PROFILE_SCORES_SCRIPT 产出，sibling 字段不破坏旧解析）：
 * ```
 * { "student": {...}|null,
 *   "scores": { "<学期id>": <仅成功学期的原始响应> },
 *   "scoreStatus": { "<学期id>": "ok" | "error" } }
 * ```
 * 失败学期不再写入 `scores[id] = {}`；成功但为空的学期写入 `{}` 且标记 `"ok"`。
 * 旧版 payload 没有 `scoreStatus`：非空对象按成功处理，`{}` 按旧 JS 的失败占位处理。
 */
internal object AcademicWebLogic {
    const val STATUS_OK = "ok"
    const val STATUS_ERROR = "error"

    private const val SUES_DOMAIN = "sues.edu.cn"
    private const val LOGIN_HOST = "jxfw.sues.edu.cn"
    private const val LOGIN_PATH = "/student/login"

    private fun parseUri(value: String): URI? =
        runCatching { URI(value.trim()) }.getOrNull()

    private fun parseHttpsUri(value: String): URI? {
        val uri = parseUri(value) ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null
        return uri
    }

    /** 允许浏览的教务域名：https 且主机为 sues.edu.cn 或其子域。 */
    fun isAllowedAcademicUrl(value: String): Boolean {
        val uri = parseHttpsUri(value) ?: return false
        val host = uri.host.lowercase(Locale.ROOT)
        return host == SUES_DOMAIN || host.endsWith(".$SUES_DOMAIN")
    }

    /**
     * 只有主框架、https、精确主机 jxfw.sues.edu.cn、精确路径 /student/login
     * （忽略 query/fragment，允许末尾斜杠）才允许自动填充凭据。
     * 其它 sues.edu.cn 子域仍可浏览，但不会触发自动登录。
     */
    fun isAutoLoginPage(value: String): Boolean {
        val uri = parseHttpsUri(value) ?: return false
        if (!uri.userInfo.isNullOrEmpty()) return false
        if (!uri.host.equals(LOGIN_HOST, ignoreCase = true)) return false
        if (uri.port != -1 && uri.port != 443) return false
        val path = uri.normalize().path ?: return false
        val normalized = if (path.length > 1) path.trimEnd('/') else path
        return normalized == LOGIN_PATH
    }

    /** 在 [isAutoLoginPage] 基础上再要求主框架。 */
    fun isAutoLoginUrl(value: String, isMainFrame: Boolean): Boolean =
        isMainFrame && isAutoLoginPage(value)

    data class ProfileScoresMergeResult(
        val student: StudentProfile?,
        val scores: List<ScoreRecord>,
    )

    /**
     * 按学期合并成绩：
     * - `scoreStatus[id] == "ok"`：本次成功，用该学期的新成绩替换旧成绩；新成绩为空表示明确清空该学期。
     * - `scoreStatus[id] != "ok"` 或缺失：保留该学期旧成绩。
     * - 本次 payload 中没有出现的学期（未覆盖）：保留旧成绩。
     * - 没有 `scoreStatus` 的旧 payload：非空对象视为成功；`{}` 按旧 JS 的失败占位处理，保留旧成绩。
     *
     * @param termNames 学期 id -> 展示名（来自 snapshot.terms/currentTerm），用于成功空结果
     *   没有 `id2semesters` 名称时也能定位旧成绩所属学期。
     * @throws org.json.JSONException rawJson 不是合法 JSON 对象时抛出，由调用方兜底。
     */
    fun mergeProfileScores(
        rawJson: String,
        previousScores: List<ScoreRecord>,
        termNames: Map<String, String> = emptyMap(),
    ): ProfileScoresMergeResult {
        val root = JSONObject(rawJson)
        val parsed = AcademicParser.parseProfileScores(rawJson)
        val scoreMap = root.optJSONObject("scores")
            ?: return ProfileScoresMergeResult(parsed.student, previousScores)
        val statuses = root.optJSONObject("scoreStatus")
        var merged = previousScores
        val keys = scoreMap.keys()
        while (keys.hasNext()) {
            val termId = keys.next()
            val response = scoreMap.optJSONObject(termId) ?: continue
            val succeeded = if (statuses == null) {
                // 旧版 JS 在失败时写 scores[id] = {}，旧版成功但没有成绩也只能是 {}，
                // 无法区分时按失败处理，保留旧数据更安全。
                response.length() > 0
            } else {
                statuses.optString(termId) == STATUS_OK
            }
            if (!succeeded) continue
            val fresh = AcademicParser.parseProfileScores(
                JSONObject()
                    .put("scores", JSONObject().put(termId, response))
                    .toString()
            ).scores
            val aliases = linkedSetOf<String>()
            termNames[termId]?.trim()?.takeIf(String::isNotBlank)?.let(aliases::add)
            response.optJSONObject("id2semesters")
                ?.optJSONObject(termId)
                ?.optString("nameZh")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.let(aliases::add)
            fresh.forEach { record ->
                record.semester.trim().takeIf(String::isNotBlank)?.let(aliases::add)
            }
            merged = if (aliases.isEmpty()) {
                merged + fresh
            } else {
                merged.filterNot { it.semester.trim() in aliases } + fresh
            }
        }
        return ProfileScoresMergeResult(
            student = parsed.student,
            scores = normalizeScores(merged),
        )
    }

    /** 与 AcademicParser.parseScores 保持一致的归一化：去重并按摩学期名/课程名排序。 */
    private fun normalizeScores(scores: List<ScoreRecord>): List<ScoreRecord> =
        scores.distinctBy { listOf(it.course, it.semester, it.grade, it.credit) }
            .sortedWith(compareByDescending<ScoreRecord> { it.semester }.thenBy { it.course })

    /**
     * 逐学期抓成绩并输出带 scoreStatus 的 payload。
     * [studentIdJson] / [semesterIdsJson] 必须是已 JSON 编码好的字面量（JSONObject.quote/JSONArray.toString）。
     */
    fun profileScoresScript(studentIdJson: String, semesterIdsJson: String): String = """
        window.__suesProfileScores = '';
        (async () => {
          const suffix = 'vpn-12-o2-jxfw.sues.edu.cn';
          const studentId = $studentIdJson;
          let semesterIds = $semesterIdsJson;
          const getText = async (url) => {
            const response = await fetch(url, { credentials: 'include' });
            if (!response.ok) throw new Error('HTTP ' + response.status);
            return response.text();
          };
          if (!semesterIds.length) {
            try {
              const coursePage = await getText('/student/for-std/course-table');
              const pageDocument = new DOMParser().parseFromString(
                coursePage,
                'text/html'
              );
              const select = pageDocument.getElementById(
                'add-drop-take-semesters'
              );
              semesterIds = select
                ? Array.from(select.querySelectorAll('option'))
                    .map(option => option.value)
                    .filter(value => value && value !== 'all')
                : [];
            } catch (_) {}
          }
          let student = null;
          const scores = {};
          const scoreStatus = {};
          if (semesterIds.length) {
            try {
              const text = await getText(
                '/student/for-std/course-table/semester/' +
                encodeURIComponent(semesterIds[0]) + '/print-data?' + suffix +
                '&semesterId=' + encodeURIComponent(semesterIds[0]) +
                '&hasExperiment=true'
              );
              const data = JSON.parse(text);
              student = data.studentTableVms?.[0] || null;
            } catch (_) {}
          }
          for (const id of semesterIds) {
            try {
              const text = await getText(
                '/student/for-std/grade/sheet/info/' +
                encodeURIComponent(studentId) + '?' + suffix +
                '&semester=' + encodeURIComponent(id)
              );
              const gradeData = JSON.parse(text);
              if (
                !gradeData ||
                typeof gradeData !== 'object' ||
                Array.isArray(gradeData)
              ) {
                throw new Error('unexpected grade payload');
              }
              scores[id] = gradeData;
              scoreStatus[id] = 'ok';
            } catch (_) {
              // 失败不写 scores[id]，避免下游把 {} 当成明确空成绩。
              scoreStatus[id] = 'error';
            }
          }
          window.__suesProfileScores = btoa(unescape(encodeURIComponent(
            JSON.stringify({ student, scores, scoreStatus })
          )));
        })().catch(error => {
          window.__suesProfileScores = 'ERROR:' + error.message;
        });
        'STARTED';
    """.trimIndent()

    /**
     * 抓课表。一次执行把所有学期的课都拉回来：沿用已捕获的 get-data 地址，
     * 只替换 semesterId 参数逐学期取一遍，所以不需要用户逐学期手动同步。
     */
    fun courseScript(): String = """
        window.__suesCourseData = '';
        (async () => {
          const sleep = (ms) => new Promise(resolve => setTimeout(resolve, ms));
          const lastUrl = () => performance.getEntriesByType('resource')
            .map(entry => entry.name)
            .filter(name => name.includes('/student/for-std/course-table/get-data'))
            .pop();
          const readJson = async (url) => {
            const response = await fetch(url, { credentials: 'include' });
            if (!response.ok) return null;
            return await response.json();
          };
          const termOptions = () => {
            const select = document.getElementById('add-drop-take-semesters');
            if (!select) return [];
            return Array.from(select.querySelectorAll('option'))
              .filter(option => option.value && option.value !== 'all')
              .map(option => ({
                id: option.value,
                name: (option.textContent || '').trim()
              }));
          };
          let url = '';
          for (let attempt = 0; attempt < 30 && !url; attempt++) {
            url = lastUrl() || '';
            if (!url) await sleep(500);
          }
          if (!url) {
            window.__suesCourseData = 'ERROR';
            return;
          }
          let data = await readJson(url);
          if (!data || !Array.isArray(data.lessons)) {
            window.__suesCourseData = 'ERROR';
            return;
          }
          const currentTermId = data.lessons[0]?.semester?.id || '';
          const terms = termOptions();
          const withSemester = (base, id) => {
            try {
              const parsed = new URL(base);
              parsed.searchParams.set('semesterId', id);
              return parsed.toString();
            } catch (_) {
              return base + '&semesterId=' + encodeURIComponent(id);
            }
          };
          const lessons = [];
          // 每条 lesson 优先用自身的 semester.nameZh；缺失时才回退到该批次的学期名。
          const appendLessons = (source, fallbackName) => {
            source.forEach(lesson => {
              const ownName = (lesson.semester?.nameZh || '').trim();
              lessons.push(Object.assign({}, lesson, {
                semesterName: ownName || fallbackName
              }));
            });
          };
          const currentTermName = terms.find(term => term.id === currentTermId)?.name || '';
          appendLessons(
            data.lessons,
            currentTermName || data.lessons[0]?.semester?.nameZh || ''
          );
          // 一次刷新把全部学期都拉回来：同一接口只换 semesterId，不要求用户逐学期同步。
          for (const term of terms) {
            if (term.id === currentTermId) continue;
            try {
              const other = await readJson(withSemester(url, term.id));
              if (!other || !Array.isArray(other.lessons) || !other.lessons.length) {
                continue;
              }
              appendLessons(
                other.lessons,
                term.name || other.lessons[0]?.semester?.nameZh || ''
              );
            } catch (_) {}
          }
          // 同一接口重叠返回同一门课时按「学期 + 课程 + 教师 + 时间地点」去重，避免重复入库。
          const seenLessons = new Set();
          const uniqueLessons = lessons.filter(lesson => {
            const key = JSON.stringify([
              lesson.semesterName || '',
              lesson.course?.code || '',
              lesson.course?.nameZh || '',
              lesson.teacherAssignmentString || '',
              lesson.scheduleText?.dateTimePlacePersonText?.text || ''
            ]);
            if (seenLessons.has(key)) return false;
            seenLessons.add(key);
            return true;
          });
          let courseData = null;
          if (currentTermId) {
            try {
              const detailResponse = await fetch(
                '/student/for-std/course-table/semester/' +
                encodeURIComponent(currentTermId) + '/print-data?' +
                'vpn-12-o2-jxfw.sues.edu.cn' +
                '&semesterId=' + encodeURIComponent(currentTermId) +
                '&hasExperiment=true',
                { credentials: 'include' }
              );
              if (detailResponse.ok) courseData = await detailResponse.json();
            } catch (_) {}
          }
          const compact = {
            currentWeek: data.currentWeek,
            termId: currentTermId,
            semesters: terms,
            semester: data.lessons[0]?.semester?.nameZh || '',
            startDate: data.lessons[0]?.semester?.startDate || '',
            courseData,
            lessons: uniqueLessons.map(lesson => ({
              semester: lesson.semesterName || '',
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
          window.__suesCourseData =
            btoa(unescape(encodeURIComponent(JSON.stringify(compact))));
        })().catch(() => { window.__suesCourseData = 'ERROR'; });
        'STARTED';
    """.trimIndent()
}
