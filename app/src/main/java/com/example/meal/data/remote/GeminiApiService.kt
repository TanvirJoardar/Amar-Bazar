package com.example.meal.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiModelsResponse(
    val models: List<GeminiModelInfo>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiModelInfo(
    val name: String = "",
    val displayName: String? = null,
    val description: String? = null,
    val supportedGenerationMethods: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val role: String = "user",
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = null,
    val temperature: Double? = null,
    val maxOutputTokens: Int? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate>? = null,
    val error: GeminiApiErrorBody? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiApiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

interface GeminiApiService {
    @GET("v1beta/models")
    suspend fun listModels(
        @Header("x-goog-api-key") apiKey: String
    ): Response<GeminiModelsResponse>

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body body: GeminiGenerateRequest
    ): Response<GeminiGenerateResponse>
}

data class GeminiModelOption(
    val id: String,
    val displayName: String
)

sealed class GeminiCallResult<out T> {
    data class Success<T>(val data: T) : GeminiCallResult<T>()
    data class Failure(val userMessage: String, val httpCode: Int? = null) : GeminiCallResult<Nothing>()
}

class GeminiClient(
    private val service: GeminiApiService = createDefaultService()
) {
    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/"

        val DEFAULT_SUPPORTED_MODELS = listOf(
            GeminiModelOption("gemini-2.5-flash", "Gemini 2.5 Flash (দ্রুত ও নির্ভরযোগ্য)"),
            GeminiModelOption("gemini-2.5-pro", "Gemini 2.5 Pro (উন্নত যুক্তি)"),
            GeminiModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite (হালকা ও দ্রুত)"),
            GeminiModelOption("gemini-3-flash-preview", "Gemini 3 Flash Preview")
        )

        fun createDefaultService(): GeminiApiService {
            val okHttp = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                // Do not attach HttpLoggingInterceptor with headers so API key is never logged
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(GeminiApiService::class.java)
        }

        fun normalizeModelId(rawModel: String): String {
            return rawModel.trim().removePrefix("models/")
        }

        fun sanitizeErrorMessage(raw: String?, apiKey: String): String {
            if (raw.isNullOrBlank()) return ""
            return if (apiKey.isNotBlank()) raw.replace(apiKey, "[REDACTED]") else raw
        }
    }

    suspend fun fetchAvailableModels(apiKey: String): GeminiCallResult<List<GeminiModelOption>> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return GeminiCallResult.Failure("API Key খালি রাখা যাবে না।")
        }
        return try {
            val resp = service.listModels(cleanKey)
            if (resp.isSuccessful) {
                val models = resp.body()?.models.orEmpty()
                    .filter { info ->
                        val methods = info.supportedGenerationMethods.orEmpty()
                        methods.contains("generateContent") &&
                            info.name.contains("gemini", ignoreCase = true)
                    }
                    .map { info ->
                        val id = normalizeModelId(info.name)
                        val label = info.displayName?.takeIf { it.isNotBlank() } ?: id
                        GeminiModelOption(id = id, displayName = "$label ($id)")
                    }
                    .distinctBy { it.id }
                if (models.isEmpty()) {
                    GeminiCallResult.Success(DEFAULT_SUPPORTED_MODELS)
                } else {
                    GeminiCallResult.Success(models)
                }
            } else {
                GeminiCallResult.Failure(mapHttpFailure(resp.code(), resp.errorBody()?.string(), cleanKey), resp.code())
            }
        } catch (e: SocketTimeoutException) {
            GeminiCallResult.Failure("সার্ভার থেকে উত্তর আসতে দেরি হচ্ছে। ইন্টারনেট সংযোগ পরীক্ষা করুন।")
        } catch (e: IOException) {
            GeminiCallResult.Failure("নেটওয়ার্ক সংযোগ ব্যর্থ হয়েছে। ইন্টারনেট চালু আছে কিনা দেখুন।")
        } catch (e: Exception) {
            GeminiCallResult.Failure("মডেল তালিকা লোড করা যায়নি।")
        }
    }

    suspend fun testConnection(apiKey: String, modelId: String): GeminiCallResult<String> {
        val cleanKey = apiKey.trim()
        val cleanModel = normalizeModelId(modelId)
        if (cleanKey.isEmpty()) {
            return GeminiCallResult.Failure("দয়া করে আপনার Google AI Studio API Key লিখুন।")
        }
        if (cleanModel.isEmpty()) {
            return GeminiCallResult.Failure("দয়া করে একটি Gemini মডেল বাছাই করুন।")
        }

        val testRequest = GeminiGenerateRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart("Return valid JSON: {\"ok\": true, \"status\": \"connected\"}"))
                )
            ),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.0,
                maxOutputTokens = 64
            )
        )

        return try {
            val resp = service.generateContent(cleanModel, cleanKey, testRequest)
            if (!resp.isSuccessful) {
                val message = mapHttpFailure(resp.code(), resp.errorBody()?.string(), cleanKey)
                return GeminiCallResult.Failure(message, resp.code())
            }
            val text = resp.body()?.candidates?.firstOrNull()?.content?.parts
                ?.joinToString("") { it.text }
                ?.trim()
                .orEmpty()

            if (text.isBlank()) {
                return GeminiCallResult.Failure("API থেকে খালি উত্তর এসেছে। আবার চেষ্টা করুন।")
            }

            // Verify structured JSON response parses properly
            val cleanedJson = stripCodeFence(text)
            try {
                val json = JSONObject(cleanedJson)
                if (json.has("ok") || json.has("status")) {
                    GeminiCallResult.Success("Google Gemini API connection successful. You can now generate meal plans.")
                } else {
                    GeminiCallResult.Failure("প্রত্যাশিত JSON উত্তর পাওয়া যায়নি। মডেল ও API অ্যাক্সেস যাচাই করুন।")
                }
            } catch (_: Exception) {
                GeminiCallResult.Failure("API উত্তর সঠিকভাবে পার্স করা যায়নি (Malformed response)।")
            }
        } catch (_: SocketTimeoutException) {
            GeminiCallResult.Failure("সংযোগের সময়সীমা শেষ হয়েছে (Timeout)। আবার চেষ্টা করুন।")
        } catch (_: IOException) {
            GeminiCallResult.Failure("নেটওয়ার্ক সংযোগ নেই। ইন্টারনেট পরীক্ষা করে আবার চেষ্টা করুন।")
        } catch (_: Exception) {
            GeminiCallResult.Failure("Connection failed. Please verify your API key, selected model, network connection, or API access.")
        }
    }

    suspend fun generateJsonContent(
        apiKey: String,
        modelId: String,
        prompt: String,
        maxOutputTokens: Int = 32768,
        temperature: Double = 0.25
    ): GeminiCallResult<String> {
        val cleanKey = apiKey.trim()
        val cleanModel = normalizeModelId(modelId)
        if (cleanKey.isEmpty()) {
            return GeminiCallResult.Failure("API Key সেট করা নেই। আগে AI Configuration থেকে যাচাই করুন।")
        }
        if (cleanModel.isEmpty()) {
            return GeminiCallResult.Failure("কোনো Gemini মডেল নির্বাচন করা হয়নি।")
        }

        val request = GeminiGenerateRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(prompt)))
            ),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = temperature,
                maxOutputTokens = maxOutputTokens
            )
        )

        return try {
            val resp = service.generateContent(cleanModel, cleanKey, request)
            if (!resp.isSuccessful) {
                return GeminiCallResult.Failure(mapHttpFailure(resp.code(), resp.errorBody()?.string(), cleanKey), resp.code())
            }
            val body = resp.body()
            val candidate = body?.candidates?.firstOrNull()
            val rawText = candidate?.content?.parts?.joinToString("") { it.text }?.trim().orEmpty()
            if (rawText.isBlank()) {
                return GeminiCallResult.Failure("Gemini থেকে কোনো খাবার পরিকল্পনা পাওয়া যায়নি (Empty response)।")
            }
            if (candidate?.finishReason == "MAX_TOKENS" && !rawText.endsWith("}") && !rawText.endsWith("]")) {
                return GeminiCallResult.Failure("মিল প্ল্যানের উত্তর আংশিকভাবে কেটে গেছে (Token limit)। অনুগ্রহ করে আবার চেষ্টা করুন।")
            }
            GeminiCallResult.Success(stripCodeFence(rawText))
        } catch (_: SocketTimeoutException) {
            GeminiCallResult.Failure("মিল প্ল্যান তৈরি হতে বেশি সময় লাগছে (Timeout)। অনুগ্রহ করে আবার চেষ্টা করুন।")
        } catch (_: IOException) {
            GeminiCallResult.Failure("নেটওয়ার্ক সমস্যা হয়েছে। ইন্টারনেট সংযোগ পরীক্ষা করুন।")
        } catch (_: Exception) {
            GeminiCallResult.Failure("Gemini API অনুরোধ ব্যর্থ হয়েছে।")
        }
    }

    private fun stripCodeFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        val lastFence = trimmed.lastIndexOf("```")
        return if (firstNewLine != -1 && lastFence > firstNewLine) {
            trimmed.substring(firstNewLine + 1, lastFence).trim()
        } else {
            trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        }
    }

    private fun mapHttpFailure(code: Int, rawErrorBody: String?, apiKey: String): String {
        val safeBody = sanitizeErrorMessage(rawErrorBody, apiKey).lowercase()
        return when (code) {
            400 -> when {
                "api key" in safeBody || "api_key_invalid" in safeBody ->
                    "ভুল API Key। অনুগ্রহ করে সঠিক Google AI Studio API Key দিন।"
                "model" in safeBody || "not found" in safeBody ->
                    "নির্বাচিত মডেলটি সমর্থিত নয়। অন্য মডেল বাছাই করুন।"
                else -> "অনুরোধে ত্রুটি হয়েছে (HTTP 400)। আপনার মডেল ও ইনপুট যাচাই করুন।"
            }
            401, 403 -> "API Key অবৈধ বা অনুমোদিত নয় (HTTP $code)। আপনার Google AI Studio API Key পরীক্ষা করুন।"
            404 -> "নির্বাচিত Gemini মডেল পাওয়া যায়নি (HTTP 404)। অন্য মডেল নির্বাচন করুন।"
            429 -> "API কোটা শেষ বা খুব দ্রুত অনুরোধ পাঠানো হয়েছে (HTTP 429)। কিছুক্ষণ পর আবার চেষ্টা করুন।"
            500, 502, 503, 504 -> "Google Gemini সার্ভার সাময়িকভাবে ব্যস্ত (HTTP $code)। কিছুক্ষণ পর চেষ্টা করুন।"
            else -> "Connection failed. Please verify your API key, selected model, network connection, or API access."
        }
    }
}
