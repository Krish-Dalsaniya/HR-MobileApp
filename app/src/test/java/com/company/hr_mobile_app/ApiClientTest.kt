package com.company.hr_mobile_app

import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.ApiException
import com.company.hr_mobile_app.data.network.InMemoryTokenStore
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `getBaseUrl upgrades insecure production http url to https`() {
        val store = InMemoryTokenStore(baseUrl = "http://internal.crudexcontrols.com/api")
        val client = ApiClient(tokenStore = store, isDebugBuild = false)
        assertEquals("https://internal.crudexcontrols.com/api", client.getBaseUrl())
    }

    @Test
    fun `post login captures access token and set-cookie refresh token`() = runTest {
        val store = InMemoryTokenStore(baseUrl = server.url("/api").toString().trimEnd('/'))
        val client = ApiClient(tokenStore = store, isDebugBuild = true)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Set-Cookie", "refreshToken=ref_cookie_123; Path=/; HttpOnly")
                .setBody("""{"data":{"accessToken":"acc_jwt_456","user":{"full_name":"Aditya Gohil","role_name":"Admin"}}}"""),
        )

        val result = client.post(
            ApiConfig.LOGIN,
            body = mapOf("email" to "aditya@company.com", "password" to "secret", "rememberMe" to true),
        )

        assertTrue(result is Map<*, *>)
        assertEquals("acc_jwt_456", client.getToken())
        assertEquals("ref_cookie_123", client.getRefreshToken())
    }

    @Test
    fun `401 triggers single refresh and retries original request`() = runTest {
        val store = InMemoryTokenStore(
            baseUrl = server.url("/api").toString().trimEnd('/'),
            accessToken = "expired_token",
            refreshToken = "valid_refresh",
        )
        val client = ApiClient(tokenStore = store, isDebugBuild = true)

        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Token expired"}"""))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":{"accessToken":"fresh_token"}}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":[{"id":1,"name":"Republic Day"}]}"""),
        )

        val res = client.get(ApiConfig.HOLIDAYS)
        assertTrue(res is List<*>)
        assertEquals("fresh_token", client.getToken())

        val req1 = server.takeRequest()
        assertEquals("GET", req1.method)
        assertEquals("Bearer expired_token", req1.getHeader("Authorization"))

        val reqRefresh = server.takeRequest()
        assertEquals("POST", reqRefresh.method)
        assertTrue(reqRefresh.path!!.endsWith(ApiConfig.REFRESH))

        val reqRetry = server.takeRequest()
        assertEquals("GET", reqRetry.method)
        assertEquals("Bearer fresh_token", reqRetry.getHeader("Authorization"))
    }

    @Test
    fun `non-2xx json error message surfaces in ApiException`() = runTest {
        val store = InMemoryTokenStore(baseUrl = server.url("/api").toString().trimEnd('/'))
        val client = ApiClient(tokenStore = store, isDebugBuild = true)

        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"error":{"message":"Invalid closure hours"}}"""),
        )

        var thrown: ApiException? = null
        try {
            client.post(ApiConfig.PMS_CLOSURES, body = mapOf("status" to "Submitted"))
        } catch (e: ApiException) {
            thrown = e
        }

        assertEquals("Invalid closure hours", thrown?.message)
        assertEquals(400, thrown?.statusCode)
    }
}
