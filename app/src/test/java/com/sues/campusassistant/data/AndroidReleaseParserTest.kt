package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
                "body": "旧版本",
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
                "body": "新版本",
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
    }
}
