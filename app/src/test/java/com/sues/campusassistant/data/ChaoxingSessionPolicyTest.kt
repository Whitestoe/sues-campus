package com.sues.campusassistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChaoxingSessionPolicyTest {
    @Test
    fun `only root and subdomains of chaoxing are treated as learning hosts`() {
        assertTrue(ChaoxingSessionPolicy.ownsHost("chaoxing.com"))
        assertTrue(ChaoxingSessionPolicy.ownsHost("mooc1.chaoxing.com"))
        assertTrue(ChaoxingSessionPolicy.ownsHost("MOOC1.CHAOXING.COM."))
        assertFalse(ChaoxingSessionPolicy.ownsHost("notchaoxing.com"))
        assertFalse(ChaoxingSessionPolicy.ownsHost("chaoxing.com.evil.example"))
        assertFalse(ChaoxingSessionPolicy.ownsHost(""))
        assertFalse(ChaoxingSessionPolicy.ownsHost(null))
    }

    @Test
    fun `cleanup origins cover login course homework exam and mobile hosts`() {
        val origins = ChaoxingSessionPolicy.origins

        assertTrue("https://i.chaoxing.com" in origins)
        assertTrue("https://passport2.chaoxing.com" in origins)
        assertTrue("https://sso.chaoxing.com" in origins)
        assertTrue("https://mooc1.chaoxing.com" in origins)
        assertTrue("https://mooc2-ans.chaoxing.com" in origins)
        assertTrue("https://mobilelearn.chaoxing.com" in origins)
        assertTrue(origins.all { it.startsWith("https://") && it.endsWith(".chaoxing.com") || it == "https://chaoxing.com" })
    }

    @Test
    fun `core cookie names always include both server uid spellings`() {
        assertTrue("_uid" in ChaoxingSessionPolicy.coreCookieNames)
        assertTrue("UID" in ChaoxingSessionPolicy.coreCookieNames)
        assertTrue("uf" in ChaoxingSessionPolicy.coreCookieNames)
    }
}
