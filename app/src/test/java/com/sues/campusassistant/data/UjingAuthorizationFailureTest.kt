package com.sues.campusassistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UjingAuthorizationFailureTest {
    @Test
    fun `http 401 is always an authorization failure`() {
        assertTrue(isUjingAuthorizationFailure(code = 401, message = ""))
        assertTrue(isUjingAuthorizationFailure(code = 401, message = "服务繁忙", authenticated = true))
        assertTrue(isUjingAuthorizationFailure(code = 401, message = "", authenticated = false))
    }

    @Test
    fun `ordinary business errors keep the session`() {
        assertFalse(isUjingAuthorizationFailure(500, "服务繁忙，请稍后再试", authenticated = true))
        assertFalse(isUjingAuthorizationFailure(4001, "订单不存在", authenticated = true))
        assertFalse(isUjingAuthorizationFailure(4002, "设备忙碌，请稍后再试", authenticated = true))
        assertFalse(isUjingAuthorizationFailure(403, "", authenticated = true))
    }

    @Test
    fun `explicit login or token expiry messages are authorization failures for authenticated queries`() {
        listOf(
            "登录已失效",
            "登录失效",
            "登录过期",
            "登录已过期",
            "登录状态已失效",
            "未登录",
            "请重新登录",
            "会话已过期",
            "token失效",
            "TOKEN 已失效",
            "token已过期",
            "Token 已过期",
        ).forEach { message ->
            assertTrue("应识别鉴权失效：$message", isUjingAuthorizationFailure(500, message, authenticated = true))
        }
    }

    @Test
    fun `login and verification code requests never flag authorization failure from text`() {
        assertFalse(isUjingAuthorizationFailure(500, "登录已失效", authenticated = false))
        assertFalse(isUjingAuthorizationFailure(400, "验证码错误，请重新登录", authenticated = false))
        assertFalse(isUjingAuthorizationFailure(403, "token已过期", authenticated = false))
    }

    @Test
    fun `business messages that merely mention token or login are not authorization failures`() {
        assertFalse(isUjingAuthorizationFailure(500, "订单积分异常", authenticated = true))
        assertFalse(isUjingAuthorizationFailure(500, "token 使用次数超限", authenticated = true))
        assertFalse(isUjingAuthorizationFailure(500, "登录奖励活动已结束", authenticated = true))
    }
}
