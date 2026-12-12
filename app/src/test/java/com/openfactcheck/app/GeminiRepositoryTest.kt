package com.openfactcheck.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class GeminiRepositoryTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun parsesSavedGroundedResponseAndBuildsExpectedRequest() {
        server.enqueue(
            MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body(fixture("gemini-grounded-response.json"))
                .build(),
        )

        val result = repository().checkClaim("The example claim is supported.")

        assertEquals(Verdict.SUPPORTED, result.verdict)
        assertEquals(Confidence.HIGH, result.confidence)
        assertEquals(2, result.sources.size)
        assertEquals("https://news.example.org/coverage", result.sources[1].url)

        val request = server.takeRequest()
        assertEquals(
            "/v1beta/models/gemini-3.8-flash:generateContent?key=offline-test-key",
            request.url.encodedPath + "?" + request.url.encodedQuery,
        )
        val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
        assertEquals(
            "The example claim is supported.",
            body["contents"]!!.jsonArray[0].jsonObject["parts"]!!
                .jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content,
        )
        assertTrue(
            body["tools"]!!.jsonArray[0].jsonObject["google_search"]!!.jsonObject.isEmpty(),
        )
        assertEquals(
            "application/json",
            body["generationConfig"]!!.jsonObject["responseMimeType"]!!
                .jsonPrimitive.content,
        )
        assertTrue(
            body["systemInstruction"]!!.jsonObject["parts"]!!.jsonArray[0]
                .jsonObject["text"]!!.jsonPrimitive.content.contains("Never fabricate a source URL."),
        )
    }

    @Test
    fun mapsQuotaAndInvalidKeyResponsesToDistinctExceptions() {
        server.enqueue(apiError(429, "RESOURCE_EXHAUSTED", "Quota exceeded"))
        server.enqueue(apiError(400, "INVALID_ARGUMENT", "Invalid API key"))
        server.enqueue(apiError(403, "PERMISSION_DENIED", "API key rejected"))

        assertThrows(QuotaExceededException::class.java) {
            repository().checkClaim("claim")
        }
        assertThrows(InvalidApiKeyException::class.java) {
            repository().checkClaim("claim")
        }
        assertThrows(InvalidApiKeyException::class.java) {
            repository().checkClaim("claim")
        }
    }

    @Test
    fun mapsMalformedFactCheckJsonToParseException() {
        server.enqueue(
            MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body(
                    """{"candidates":[{"content":{"parts":[{"text":"not JSON"}]}}]}""",
                )
                .build(),
        )

        assertThrows(FactCheckParseException::class.java) {
            repository().checkClaim("claim")
        }
    }

    private fun repository() = GeminiRepository(
        apiKey = "offline-test-key",
        httpClient = OkHttpClient(),
        baseUrl = server.url("/").toString(),
    )

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("fixtures/$name"))
            .readText()

    private fun apiError(code: Int, status: String, message: String) =
        MockResponse.Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(
                """{"error":{"code":$code,"status":"$status","message":"$message"}}""",
            )
            .build()
}
