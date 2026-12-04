package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidReleaseParserTest {
    private val digest = "a".repeat(64)

    @Test
    fun `选择最高的可信 Android Release`() {
        val json = """
            [
              {
                "tag_name": "android-v0.28.9",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/Whitestoe/sues-campus/releases/tag/android-v0.28.9",
                "body": "## 更新内容\n- 旧版本",
                "assets": [{
                  "name": "SUES-Campus-0.28.9.apk",
                  "size": 1000,
                  "digest": "sha256:$digest",
                  "browser_download_url": "https://github.com/Whitestoe/sues-campus/releases/download/android-v0.28.9/SUES-Campus-0.28.9.apk"
                }]
              },
              {
                "tag_name": "android-v0.28.10",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/Whitestoe/sues-campus/releases/tag/android-v0.28.10",
                "body": "## 更新内容\n- 修复横屏侧栏\n- 优化 U净登录\n\n**Full Changelog**: https://github.com/Whitestoe/sues-campus/compare/a...b",
                "assets": [{
                  "name": "SUES-Campus-0.28.10.apk",
                  "size": 2000,
                  "digest": "sha256:$digest",
                  "browser_download_url": "https://github.com/Whitestoe/sues-campus/releases/download/android-v0.28.10/SUES-Campus-0.28.10.apk"
                }]
              }
            ]
        """.trimIndent()

        val release = AndroidReleaseParser.latest(json, "0.28.5")

        assertEquals("0.28.10", release?.versionName)
        assertEquals("SUES-Campus-0.28.10.apk", release?.apkName)
        assertEquals(digest, release?.sha256)
        assertEquals(
            "版本 0.28.10\n修复横屏侧栏\n优化 U净登录\n\n" +
                "版本 0.28.9\n旧版本",
            release?.releaseNotes,
        )
    }

    @Test
    fun `忽略草稿预发布 iOS 和不安全下载地址`() {
        val json = """
            [
              {
                "tag_name": "android-v9.0.0",
                "draft": true,
                "prerelease": false,
                "assets": []
              },
              {
                "tag_name": "android-v8.0.0",
                "draft": false,
                "prerelease": true,
                "assets": []
              },
              {
                "tag_name": "ios-v8.0.0",
                "draft": false,
                "prerelease": false,
                "assets": []
              },
              {
                "tag_name": "android-v7.0.0",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "SUES-Campus-7.0.0.apk",
                  "size": 1000,
                  "digest": "sha256:$digest",
                  "browser_download_url": "https://example.com/SUES-Campus-7.0.0.apk"
                }]
              }
            ]
        """.trimIndent()

        assertNull(AndroidReleaseParser.latest(json, "0.28.5"))
    }

    @Test
    fun `当前版本和更高版本不会被识别为更新`() {
        val json = """
            [{
              "tag_name": "android-v0.28.5",
              "draft": false,
              "prerelease": false,
              "assets": [{
                "name": "SUES-Campus-0.28.5.apk",
                "size": 1000,
                "digest": "sha256:$digest",
                "browser_download_url": "https://github.com/Whitestoe/sues-campus/releases/download/android-v0.28.5/SUES-Campus-0.28.5.apk"
              }]
            }]
        """.trimIndent()

        assertNull(AndroidReleaseParser.latest(json, "0.28.5"))
        assertEquals(1, AndroidReleaseParser.compareVersions("0.28.10", "0.28.9"))
        assertEquals(-1, AndroidReleaseParser.compareVersions("0.28.5", "0.28.10"))
        assertEquals(1, AndroidReleaseParser.compareVersions("1.1.2", "1.1.2-test.2"))
        assertEquals(-1, AndroidReleaseParser.compareVersions("1.1.2-test.1", "1.1.2"))
        assertEquals(-1, AndroidReleaseParser.compareVersions("1.1.2-test.1", "1.1.2-test.2"))
    }

    @Test
    fun `测试版只向已安装的测试版提供预发布更新`() {
        val json = releaseJson(
            tag = "android-v1.1.2-test.2",
            prerelease = true,
        )

        assertNull(AndroidReleaseParser.latest(json, "1.1.1"))
        assertEquals(
            "1.1.2-test.2",
            AndroidReleaseParser.latest(json, "1.1.2-test.1")?.versionName,
        )
    }

    @Test
    fun `测试版会优先升级到同版本正式版`() {
        val test = releaseEntry(
            tag = "android-v1.1.2-test.2",
            prerelease = true,
        )
        val stable = releaseEntry(
            tag = "android-v1.1.2",
            prerelease = false,
        )

        val release = AndroidReleaseParser.latest("[$test,$stable]", "1.1.2-test.1")

        assertEquals("1.1.2", release?.versionName)
    }

    @Test
    fun `更新说明限制行数并去除 Markdown 前缀`() {
        val body = (1..8).joinToString("\n") { "## 第 $it 项\n- 内容 $it" }

        val notes = AndroidReleaseParser.conciseReleaseNotes(body)

        assertEquals(6, notes.lines().size)
        assertEquals("第 1 项", notes.lines().first())
        assertEquals("内容 3", notes.lines().last())
    }

    @Test
    fun `更新说明只保留一次标题内容`() {
        val notes = AndroidReleaseParser.conciseReleaseNotes(
            "## 更新内容\n### 修复\n- 修复重复标题"
        )

        assertEquals("修复\n修复重复标题", notes)
        assertEquals(0, notes.lines().count { it == "更新内容" })
    }

    @Test
    fun `更新说明忽略源码和许可证技术信息`() {
        val notes = AndroidReleaseParser.conciseReleaseNotes(
            """
            ### 修复
            - 修复页面卡住

            ---

            对应完整源码 / Corresponding source:
            https://github.com/Whitestoe/sues-campus/tree/android-v1.0.4

            许可证与第三方声明 / License bundle:
            https://github.com/Whitestoe/sues-campus/releases/download/android-v1.0.4/licenses.zip

            构建提交 / Build commit: abc123
            """.trimIndent()
        )

        assertEquals("修复\n修复页面卡住", notes)
    }

    @Test
    fun `更新说明排除 Apple 平台内容`() {
        val notes = AndroidReleaseParser.conciseReleaseNotes(
            """
            ### 修复
            - 修复权限卡片文字裁切
            - iOS 工具箱新增反馈入口
            - 修复 Android 更新检查
            - TestFlight 版本说明不应出现
            """.trimIndent()
        )

        assertEquals("修复\n修复权限卡片文字裁切\n修复 Android 更新检查", notes)
    }

    @Test
    fun `仅为受信任的本仓库 APK 生成固定镜像回退`() {
        val canonical =
            "https://github.com/Whitestoe/sues-campus/releases/download/" +
                "android-v1.0.5/SUES-Campus-1.0.5.apk"

        assertEquals(
            listOf(
                canonical,
                "https://gh-proxy.com/$canonical",
                "https://ghfast.top/$canonical",
            ),
            buildDownloadSources(canonical),
        )
    }

    @Test
    fun `拒绝其他仓库或非 HTTPS 地址的下载回退`() {
        assertEquals(
            emptyList<String>(),
            buildDownloadSources(
                "https://github.com/example/other/releases/download/v1/app.apk"
            ),
        )
        assertEquals(
            emptyList<String>(),
            buildDownloadSources(
                "http://github.com/Whitestoe/sues-campus/releases/download/v1/app.apk"
            ),
        )
    }

    @Test
    fun `下载来源只接受固定镜像和本仓库路径`() {
        assertTrue(
            isTrustedDownloadSource(
                "https://gh-proxy.com/https://github.com/Whitestoe/sues-campus/" +
                    "releases/download/android-v1.0.5/SUES-Campus-1.0.5.apk"
            )
        )
        assertTrue(
            isTrustedDownloadSource(
                "https://ghfast.top/https://github.com/Whitestoe/sues-campus/" +
                    "releases/download/android-v1.0.5/SUES-Campus-1.0.5.apk"
            )
        )
        assertFalse(
            isTrustedDownloadSource(
                "https://gh-proxy.com/https://github.com/example/other/" +
                    "releases/download/v1/app.apk"
            )
        )
        assertFalse(
            isTrustedDownloadSource(
                "https://evil.example/https://github.com/Whitestoe/sues-campus/" +
                    "releases/download/v1/app.apk"
            )
        )
    }

    private fun releaseJson(tag: String, prerelease: Boolean): String =
        "[${releaseEntry(tag, prerelease)}]"

    private fun releaseEntry(tag: String, prerelease: Boolean): String {
        val version = tag.removePrefix("android-v")
        return """
            {
              "tag_name": "$tag",
              "draft": false,
              "prerelease": $prerelease,
              "assets": [{
                "name": "SUES-Campus-$version.apk",
                "size": 1000,
                "digest": "sha256:$digest",
                "browser_download_url": "https://github.com/Whitestoe/sues-campus/releases/download/$tag/SUES-Campus-$version.apk"
              }]
            }
        """.trimIndent()
    }
}
