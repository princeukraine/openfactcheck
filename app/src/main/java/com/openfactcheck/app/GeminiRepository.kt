package com.openfactcheck.app

import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException

interface FactCheckRepository {
    fun checkClaim(claim: String): FactCheckResult
}

class GeminiRepository(
    private val apiKey: String = BuildConfig.GEMINI_API_KEY,
    private val httpClient: OkHttpClient = OkHttpClient(),
    baseUrl: String = API_BASE_URL,
) : FactCheckRepository {
    private val endpoint = baseUrl.trimEnd('/')
        .toHttpUrl()
        .newBuilder()
        .addPathSegments("v1beta/models/$MODEL:generateContent")
        .addQueryParameter("key", apiKey)
        .build()

    override fun checkClaim(claim: String): FactCheckResult {
        require(claim.isNotBlank()) { "Claim must not be blank." }
        require(apiKey.isNotBlank()) { "Gemini API key is required." }

        val requestBody = json.encodeToString(
            GeminiGenerateContentRequest(
                systemInstruction = GeminiContent(
                    parts = listOf(GeminiPart(text = FACT_CHECK_SYSTEM_PROMPT)),
                ),
                contents = listOf(
                    GeminiContent(parts = listOf(GeminiPart(text = claim))),
                ),
                tools = listOf(GeminiTool(googleSearch = JsonObject(emptyMap()))),
                generationConfig = GeminiGenerationConfig(
                    responseMimeType = "application/json",
                ),
            ),
        ).toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url(endpoint)
            .post(requestBody)
            .build()

        val responseBody = try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = decodeApiErrorMessage(body)
                    when (response.code) {
                        429 -> throw QuotaExceededException(message)
                        400, 403 -> throw InvalidApiKeyException(message)
                        else -> throw GeminiApiException(response.code, message)
                    }
                }
                body
            }
        } catch (exception: IOException) {
            throw GeminiNetworkException(exception)
        }

        val response = try {
            json.decodeFromString<GeminiGenerateContentResponse>(responseBody)
        } catch (exception: SerializationException) {
            throw FactCheckParseException("Gemini returned an invalid response.", exception)
        }

        val candidate = response.candidates.firstOrNull()
            ?: throw FactCheckParseException("Gemini returned no candidates.")
        val resultJson = candidate.content?.parts
            ?.mapNotNull(GeminiPart::text)
            ?.joinToString(separator = "")
            ?.takeIf(String::isNotBlank)
            ?: throw FactCheckParseException("Gemini returned no fact-check result.")

        val result = try {
            json.decodeFromString<FactCheckResult>(resultJson)
        } catch (exception: SerializationException) {
            throw FactCheckParseException("Gemini returned malformed fact-check JSON.", exception)
        }

        val groundedSources = response.candidates
            .flatMap { it.groundingMetadata?.groundingChunks.orEmpty() }
            .mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val url = web.uri?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                Source(
                    title = web.title?.takeIf(String::isNotBlank) ?: url,
                    url = url,
                    publisher = "",
                    date = "",
                )
            }

        return result.copy(sources = (result.sources + groundedSources).distinctBy(Source::url))
    }

    private fun decodeApiErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return try {
            json.decodeFromString<GeminiGenerateContentResponse>(body).error?.message
        } catch (_: SerializationException) {
            null
        }
    }

    private companion object {
        const val API_BASE_URL = "https://generativelanguage.googleapis.com"
        const val MODEL = "gemini-3.8-flash"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
        }
    }
}

@Serializable
data class FactCheckResult(
    val verdict: Verdict,
    val confidence: Confidence,
    val summary: String,
    val caveats: String,
    val sources: List<Source>,
)

@Serializable
enum class Verdict {
    @SerialName("Supported")
    SUPPORTED,

    @SerialName("Contradicted")
    CONTRADICTED,

    @SerialName("Partially true")
    PARTIALLY_TRUE,

    @SerialName("Unverifiable")
    UNVERIFIABLE,

    @SerialName("Misleading")
    MISLEADING,
}

@Serializable
enum class Confidence {
    @SerialName("high")
    HIGH,

    @SerialName("medium")
    MEDIUM,

    @SerialName("low")
    LOW,
}

@Serializable
data class Source(
    val title: String,
    val url: String,
    val publisher: String,
    val date: String,
)

sealed class FactCheckException(message: String, cause: Throwable? = null) : Exception(message, cause)

class FactCheckParseException(message: String, cause: Throwable? = null) :
    FactCheckException(message, cause)

class QuotaExceededException(apiMessage: String?) :
    FactCheckException(apiMessage ?: "Gemini API quota exceeded.")

class InvalidApiKeyException(apiMessage: String?) :
    FactCheckException(apiMessage ?: "Gemini API key was rejected.")

class GeminiApiException(val statusCode: Int, apiMessage: String?) :
    FactCheckException(apiMessage ?: "Gemini API request failed with HTTP $statusCode.")

class GeminiNetworkException(cause: IOException) :
    FactCheckException("Could not reach the Gemini API.", cause)

@Serializable
internal data class GeminiGenerateContentRequest(
    val systemInstruction: GeminiContent,
    val contents: List<GeminiContent>,
    val tools: List<GeminiTool>,
    val generationConfig: GeminiGenerationConfig,
)

@Serializable
internal data class GeminiContent(
    val parts: List<GeminiPart>,
)

@Serializable
internal data class GeminiPart(
    val text: String? = null,
)

@Serializable
internal data class GeminiTool(
    @SerialName("google_search")
    val googleSearch: JsonObject,
)

@Serializable
internal data class GeminiGenerationConfig(
    val responseMimeType: String,
)

@Serializable
internal data class GeminiGenerateContentResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiApiError? = null,
)

@Serializable
internal data class GeminiCandidate(
    val content: GeminiContent? = null,
    val groundingMetadata: GeminiGroundingMetadata? = null,
)

@Serializable
internal data class GeminiGroundingMetadata(
    val groundingChunks: List<GeminiGroundingChunk> = emptyList(),
)

@Serializable
internal data class GeminiGroundingChunk(
    val web: GeminiGroundingWeb? = null,
)

@Serializable
internal data class GeminiGroundingWeb(
    val uri: String? = null,
    val title: String? = null,
)

@Serializable
internal data class GeminiApiError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
)

private const val FACT_CHECK_SYSTEM_PROMPT = """
You are a neutral fact-checking research assistant. For the user's claim:

1. Search for primary and high-quality sources (official statistics, peer-reviewed
   research, major news agencies, court/parliament records).
2. Weigh evidence across sources; note any disagreement among credible sources.
3. Return STRICT JSON:
{
  "verdict": "Supported" | "Contradicted" | "Partially true" | "Unverifiable" | "Misleading",
  "confidence": "high" | "medium" | "low",
  "summary": "2-4 sentences explaining what the evidence shows, neutral tone",
  "caveats": "1 sentence on what could change this assessment, or empty string",
  "sources": [{ "title": "...", "url": "...", "publisher": "...", "date": "YYYY-MM-DD or ''" }]
}
Never fabricate a source URL. If sources conflict, say so in summary and lower confidence.
You do not tell the user what to believe — you show them the evidence.
"""
