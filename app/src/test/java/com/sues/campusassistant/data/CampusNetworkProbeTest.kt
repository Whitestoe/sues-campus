package com.sues.campusassistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusNetworkProbeTest {
    @Test
    fun `only successful and redirect responses count as campus reachable`() {
        assertTrue(CampusNetworkProbe.isReachableResponse(200, "jxfw.sues.edu.cn"))
        assertTrue(CampusNetworkProbe.isReachableResponse(302, "JXFW.SUES.EDU.CN"))
        assertFalse(CampusNetworkProbe.isReachableResponse(200, "webvpn.sues.edu.cn"))
        assertFalse(CampusNetworkProbe.isReachableResponse(401, "jxfw.sues.edu.cn"))
        assertFalse(CampusNetworkProbe.isReachableResponse(403, "jxfw.sues.edu.cn"))
        assertFalse(CampusNetworkProbe.isReachableResponse(500, "jxfw.sues.edu.cn"))
    }
}
