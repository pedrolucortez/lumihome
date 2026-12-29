package com.personalcontrol.center.feature.lumihome

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SmartThingsOAuthTest {

    @Test
    fun buildAuthorizeUrlAndBasicAuthHeaderFormatProperly() {
        val url = SmartThingsOAuth.buildAuthorizeUrl(
            clientId = "client-123",
            redirectUri = "https://httpbin.org/get",
            state = "abc_state",
        )
        assertTrue(url.startsWith("https://api.smartthings.com/oauth/authorize?"))
        assertTrue(url.contains("client_id=client-123"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("redirect_uri=https%3A%2F%2Fhttpbin.org%2Fget"))
        assertTrue(url.contains("state=abc_state"))
        assertTrue(url.contains("scope=r%3Adevices%3A*+x%3Adevices%3A*"))

        // "id:secret" in Base64 = "aWQ6c2VjcmV0"
        assertEquals("Basic aWQ6c2VjcmV0", SmartThingsOAuth.basicAuthHeader("id", "secret"))
    }

    @Test
    fun validateRedirectUriAcceptsHttpsLocalAndDeepLinkAndRejectsPlainHttp() {
        assertEquals("https://httpbin.org/get", SmartThingsOAuth.validateRedirectUri("https://httpbin.org/get"))
        assertEquals(
            "http://localhost:8080/cb",
            SmartThingsOAuth.validateRedirectUri("http://localhost:8080/cb"),
        )
        assertEquals(
            SmartThingsOAuth.DEEP_LINK_REDIRECT_URI,
            SmartThingsOAuth.validateRedirectUri(SmartThingsOAuth.DEEP_LINK_REDIRECT_URI),
        )
        val rejected = runCatching { SmartThingsOAuth.validateRedirectUri("http://example.com/cb") }
        assertTrue(rejected.isFailure)
    }

    @Test
    fun parseAuthorizationInputHandlesUrlDeepLinkHttpbinJsonRawCodeAndError() {
        val fromHttps = SmartThingsOAuth.parseAuthorizationInput(
            "https://httpbin.org/get?code=XYZ_123&state=st_1",
        ).getOrThrow()
        assertEquals("XYZ_123" to "st_1", fromHttps)

        val fromDeepLink = SmartThingsOAuth.parseAuthorizationInput(
            "personalcontrol://callback/smartthings?code=DL_456&state=st_2",
        ).getOrThrow()
        assertEquals("DL_456" to "st_2", fromDeepLink)

        val fromJson = SmartThingsOAuth.parseAuthorizationInput(
            """{"args":{"code":"JSON_789","state":"st_3"},"url":"https://httpbin.org/get"}""",
        ).getOrThrow()
        assertEquals("JSON_789" to "st_3", fromJson)

        val fromRaw = SmartThingsOAuth.parseAuthorizationInput("RAW_CODE_1").getOrThrow()
        assertEquals("RAW_CODE_1" to null, fromRaw)

        val fromError = SmartThingsOAuth.parseAuthorizationInput(
            "https://httpbin.org/get?error=access_denied&error_description=User+cancelled",
        )
        assertTrue(fromError.isFailure)
        assertTrue(fromError.exceptionOrNull()!!.message!!.contains("access_denied"))
    }

    @Test
    fun parseTokenResponseRotatesTokensAndClassifiesErrors() {
        val now = 1_000_000L
        val ok = SmartThingsOAuth.parseTokenResponse(
            status = 200,
            body = """{"access_token":"new_acc","refresh_token":"new_ref","expires_in":86400,"scope":"r:devices:* x:devices:*"}""",
            previousRefreshToken = "old_ref",
            previousRefreshCount = 3,
            nowMs = now,
        ).getOrThrow()
        assertEquals("new_acc", ok.accessToken)
        assertEquals("new_ref", ok.refreshToken)
        assertEquals(now + 86_400_000L, ok.expiresAtMs)
        assertEquals(now, ok.lastRefreshedAtMs)
        assertEquals(4, ok.refreshCount)

        val invalidGrant = SmartThingsOAuth.parseTokenResponse(
            status = 400,
            body = """{"error":"invalid_grant","error_description":"refresh token expired"}""",
            nowMs = now,
        )
        assertTrue(invalidGrant.exceptionOrNull() is SmartThingsPermanentAuthException)

        val planError = SmartThingsOAuth.parseTokenResponse(
            status = 403,
            body = """{"message":"Developer Plan required for this country"}""",
            nowMs = now,
        )
        assertTrue(planError.exceptionOrNull() is SmartThingsApiPlanException)

        val transient = SmartThingsOAuth.parseTokenResponse(
            status = 503,
            body = """{"message":"service unavailable"}""",
            nowMs = now,
        )
        assertTrue(transient.exceptionOrNull() is SmartThingsTransientAuthException)
    }

    @Test
    fun needsProactiveRefreshTriggersOneHourBeforeExpiry() {
        val issued = 0L
        val dayMs = 86_400_000L
        val tokens = SmartThingsOAuthTokens(
            accessToken = "acc",
            refreshToken = "ref",
            expiresAtMs = issued + dayMs,
            lastRefreshedAtMs = issued,
        )
        assertFalse(SmartThingsOAuth.needsProactiveRefresh(tokens, issued + dayMs - 61 * 60_000L))
        assertTrue(SmartThingsOAuth.needsProactiveRefresh(tokens, issued + dayMs - 60 * 60_000L))
        assertTrue(SmartThingsOAuth.needsProactiveRefresh(tokens, issued + dayMs + 10_000L))
    }

    @Test
    fun tokenManagerCoalescesConcurrentProactiveRefreshesIntoSingleCall() = runBlocking {
        var now = 1_000_000L
        var stored = SmartThingsOAuthTokens(
            accessToken = "expired_acc",
            refreshToken = "ref_1",
            expiresAtMs = now - 5_000L,
            lastRefreshedAtMs = now - 86_400_000L,
        )
        val config = SmartThingsOAuthConfig("cid", "csec")
        val refreshCalls = AtomicInteger(0)

        val manager = SmartThingsTokenManager(
            loadConfig = { config },
            loadTokens = { stored },
            saveTokens = { stored = it },
            exchangeRefresh = { _, current ->
                val count = refreshCalls.incrementAndGet()
                delay(40)
                assertEquals("ref_1", current.refreshToken)
                Result.success(
                    SmartThingsOAuthTokens(
                        accessToken = "acc_new_$count",
                        refreshToken = "ref_new_$count",
                        expiresAtMs = now + 86_400_000L,
                        lastRefreshedAtMs = now,
                        refreshCount = current.refreshCount + 1,
                    ),
                )
            },
            nowMs = { now },
        )

        val results = (1..12).map { async { manager.getValidAccessToken() } }.awaitAll()
        assertEquals(1, refreshCalls.get())
        assertTrue(results.all { it == "acc_new_1" })
        assertEquals("ref_new_1", stored.refreshToken)
        assertEquals(1, stored.refreshCount)
    }

    @Test
    fun tokenManagerCoalescesConcurrent401RefreshesAndPreservesTokensOnTransientFailure() = runBlocking {
        val now = 1_000_000L
        var stored = SmartThingsOAuthTokens(
            accessToken = "acc_stale",
            refreshToken = "ref_1",
            expiresAtMs = now + 86_400_000L,
            lastRefreshedAtMs = now,
        )
        val config = SmartThingsOAuthConfig("cid", "csec")
        val refreshCalls = AtomicInteger(0)
        var failTransiently = true

        val manager = SmartThingsTokenManager(
            loadConfig = { config },
            loadTokens = { stored },
            saveTokens = { stored = it },
            exchangeRefresh = { _, current ->
                if (failTransiently) {
                    Result.failure(SmartThingsTransientAuthException("network down"))
                } else {
                    val count = refreshCalls.incrementAndGet()
                    delay(40)
                    Result.success(
                        SmartThingsOAuthTokens(
                            accessToken = "acc_rotated_$count",
                            refreshToken = "ref_rotated_$count",
                            expiresAtMs = now + 86_400_000L,
                            lastRefreshedAtMs = now,
                            refreshCount = current.refreshCount + 1,
                        ),
                    )
                }
            },
            nowMs = { now },
        )

        val transientResult = runCatching {
            manager.getValidAccessToken(forceRefresh = true, failedToken = "acc_stale")
        }
        assertTrue(transientResult.exceptionOrNull() is SmartThingsTransientAuthException)
        assertEquals("ref_1", stored.refreshToken)

        failTransiently = false
        val results = (1..8).map {
            async { manager.getValidAccessToken(forceRefresh = true, failedToken = "acc_stale") }
        }.awaitAll()
        assertEquals(1, refreshCalls.get())
        assertTrue(results.all { it == "acc_rotated_1" })
        assertNotEquals("ref_1", stored.refreshToken)
    }
}
