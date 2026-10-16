package com.example.data.api

import com.example.BuildConfig
import com.example.data.model.AnswerKeyItem
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    @param:Json(name = "contents") val contents: List<GeminiContent>,
    @param:Json(name = "generationConfig") val generationConfig: GeminiGenerationConfig? = null,
    @param:Json(name = "systemInstruction") val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    @param:Json(name = "parts") val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    @param:Json(name = "text") val text: String? = null,
    @param:Json(name = "inline_data") val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    @param:Json(name = "mime_type") val mimeType: String,
    @param:Json(name = "data") val data: String
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    @param:Json(name = "responseMimeType") val responseMimeType: String? = "application/json",
    @param:Json(name = "temperature") val temperature: Float? = 0.2f,
    @param:Json(name = "maxOutputTokens") val maxOutputTokens: Int? = 8192
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    @param:Json(name = "candidates") val candidates: List<GeminiCandidate>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    @param:Json(name = "content") val content: GeminiContent? = null,
    @param:Json(name = "finishReason") val finishReason: String? = null
)

@JsonClass(generateAdapter = true)
data class SingleQuestionRegenerateResult(
    @param:Json(name = "question") val question: QuestionItem,
    @param:Json(name = "answerKeyItem") val answerKeyItem: AnswerKeyItem? = null
)

interface GeminiApiService {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

class GeminiException(message: String, cause: Throwable? = null) : Exception(message, cause)

object GeminiApiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    // Configurable primary and fallback models per gemini-api skill
    val PRIMARY_MODEL: String = try {
        val buildModel = BuildConfig::class.java.getField("GEMINI_MODEL").get(null) as? String
        buildModel?.ifBlank { null } ?: "gemini-3.5-flash"
    } catch (e: Exception) {
        "gemini-3.5-flash"
    }

    private val FALLBACK_MODELS = listOf(
        PRIMARY_MODEL,
        "gemini-3.5-flash",
        "gemini-flash-latest",
        "gemini-3.1-flash-lite-preview",
        "gemini-3.1-pro-preview"
    ).distinct()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS) // 120s timeout per requirement A3
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val apiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(AppMoshi.moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    suspend fun generateQuestionPaper(
        apiKeyOverride: String?,
        prompt: String,
        systemInstructionText: String,
        inlineDataMimeType: String? = null,
        inlineDataBase64: String? = null,
        selectedModelOverride: String? = null
    ): QuestionPaperData {
        val keyToUse = resolveApiKey(apiKeyOverride)

        val parts = mutableListOf<GeminiPart>()
        if (!inlineDataBase64.isNullOrBlank() && !inlineDataMimeType.isNullOrBlank()) {
            parts.add(GeminiPart(inlineData = GeminiInlineData(mimeType = inlineDataMimeType, data = inlineDataBase64)))
        }
        parts.add(GeminiPart(text = prompt))

        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = parts)),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstructionText))),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2f,
                maxOutputTokens = 8192
            )
        )

        // Models to try in order
        val modelsToTry = mutableListOf<String>()
        if (!selectedModelOverride.isNullOrBlank()) {
            modelsToTry.add(selectedModelOverride)
        }
        modelsToTry.addAll(FALLBACK_MODELS)
        val deduplicatedModels = modelsToTry.distinct()

        var lastError: Exception? = null

        for (model in deduplicatedModels) {
            try {
                return executeWithRetry(model, keyToUse, request)
            } catch (e: Exception) {
                lastError = e
                // If model not found (404), fall through to next model immediately
                if (e is HttpException && e.code() == 404) {
                    continue
                }
                // For rate limit/quota or server errors, retry mechanism in executeWithRetry already tried
                // We also fall back to next model if available
                continue
            }
        }

        throw lastError ?: GeminiException("Failed to generate paper from all models.")
    }

    /**
     * B1: Regenerates only a single question and updates its corresponding answer key item
     */
    suspend fun regenerateSingleQuestion(
        apiKeyOverride: String?,
        prompt: String,
        systemInstructionText: String
    ): SingleQuestionRegenerateResult {
        val keyToUse = resolveApiKey(apiKeyOverride)
        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstructionText))),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.3f,
                maxOutputTokens = 4096
            )
        )

        val rawJson = executeRawRequest(PRIMARY_MODEL, keyToUse, request)
        val adapter = AppMoshi.moshi.adapter(SingleQuestionRegenerateResult::class.java)
        return adapter.fromJson(cleanJson(rawJson))
            ?: throw GeminiException("Failed to parse regenerated question JSON.")
    }

    private suspend fun executeWithRetry(
        model: String,
        apiKey: String,
        request: GeminiRequest
    ): QuestionPaperData {
        val rawJson = executeRawRequest(model, apiKey, request)
        return parseAndValidateJson(rawJson)
    }

    private suspend fun executeRawRequest(
        model: String,
        apiKey: String,
        request: GeminiRequest
    ): String {
        var maxAttempts = 3
        var currentAttempt = 1
        var delayMs = 1500L

        while (currentAttempt <= maxAttempts) {
            try {
                val response = apiService.generateContent(model, apiKey, request)
                val candidate = response.candidates?.firstOrNull()
                    ?: throw GeminiException("Gemini returned an empty response with no candidates.")

                if (candidate.finishReason == "SAFETY") {
                    throw GeminiException("Generation blocked by safety policies. Please adjust prompt or study material.")
                }

                val text = candidate.content?.parts?.firstOrNull { !it.text.isNullOrBlank() }?.text
                    ?: throw GeminiException("Gemini returned empty text content.")

                return text
            } catch (e: HttpException) {
                val code = e.code()
                // Retryable HTTP codes: 429 (quota/rate-limit), 500, 503
                if ((code == 429 || code == 500 || code == 503) && currentAttempt < maxAttempts) {
                    currentAttempt++
                    delay(delayMs)
                    delayMs *= 2 // exponential backoff
                } else {
                    throw mapHttpError(e)
                }
            } catch (e: IOException) {
                // Retryable network timeouts
                if (currentAttempt < maxAttempts) {
                    currentAttempt++
                    delay(delayMs)
                    delayMs *= 2
                } else {
                    throw mapGeneralError(e)
                }
            } catch (e: Exception) {
                throw mapGeneralError(e)
            }
        }

        throw GeminiException("Exceeded maximum retry attempts ($maxAttempts).")
    }

    private fun cleanJson(rawText: String): String {
        var cleaned = rawText.trim()
        if (cleaned.startsWith("```json", ignoreCase = true)) {
            cleaned = cleaned.substring(7)
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3)
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length - 3)
        }
        return cleaned.trim()
    }

    private fun parseAndValidateJson(rawText: String): QuestionPaperData {
        val cleaned = cleanJson(rawText)
        val adapter = AppMoshi.moshi.adapter(QuestionPaperData::class.java)
        return try {
            adapter.fromJson(cleaned)
                ?: throw GeminiException("Failed to parse question paper JSON: result was null.")
        } catch (e: Exception) {
            throw GeminiException("Malformed JSON received from AI model: ${e.localizedMessage}", e)
        }
    }

    private fun resolveApiKey(apiKeyOverride: String?): String {
        val key = if (!apiKeyOverride.isNullOrBlank()) {
            apiKeyOverride.trim()
        } else {
            try {
                BuildConfig.GEMINI_API_KEY
            } catch (e: Exception) {
                ""
            }
        }

        if (key.isBlank() || key == "MY_GEMINI_API_KEY") {
            throw GeminiException(
                "Missing Gemini API key. Please configure your key in Settings or AI Studio Secrets."
            )
        }
        return key
    }

    private fun mapHttpError(e: HttpException): GeminiException {
        val code = e.code()
        val errorBody = try { e.response()?.errorBody()?.string() ?: "" } catch (_: Exception) { "" }

        val message = when (code) {
            400 -> "Invalid request to Gemini API (400). $errorBody"
            401, 403 -> "Invalid or unauthorized Gemini API key. Please verify your API key in Settings."
            404 -> "Requested Gemini model was not found (404)."
            429 -> "Gemini API quota exceeded or rate limit reached. Please wait a moment or use your own API key."
            500, 503 -> "Gemini service is temporarily unavailable. Please try again shortly."
            else -> "Gemini API returned error code $code: $errorBody"
        }
        return GeminiException(message, e)
    }

    private fun mapGeneralError(e: Throwable): GeminiException {
        return when (e) {
            is UnknownHostException -> GeminiException("No internet connection detected. Please verify your network.", e)
            is SocketTimeoutException -> GeminiException("Connection timed out after 120 seconds.", e)
            is GeminiException -> e
            else -> GeminiException("Error communicating with Gemini: ${e.localizedMessage}", e)
        }
    }
}
