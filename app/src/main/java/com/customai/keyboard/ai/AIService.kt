package com.customai.keyboard.ai

import com.customai.keyboard.data.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class AIService(private val prefs: PreferencesManager) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val thinkTagPattern = Pattern.compile("<think>[\\s\\S]*?</think>", Pattern.CASE_INSENSITIVE)

    suspend fun executeAI(
        text: String,
        mode: String = "grammar",
        customPrompt: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val provider = prefs.activeProvider
        val isMiniMax = provider == AIConfig.PROVIDER_MINIMAX

        val apiUrl = if (isMiniMax) AIConfig.ENDPOINT_MINIMAX else AIConfig.ENDPOINT_AGNES
        val apiKey = if (isMiniMax) prefs.minimaxKey else prefs.agnesKey
        val model = if (isMiniMax) prefs.minimaxModel else prefs.agnesModel

        if (apiKey.isBlank()) {
            val providerName = if (isMiniMax) "MiniMax" else "Agnes AI"
            return@withContext Result.failure(
                IllegalStateException("Missing API key for $providerName. Open keyboard settings to set it.")
            )
        }

        val systemInstruction: String
        val userMessage: String

        if (mode == "custom" && customPrompt.isNotBlank()) {
            if (text.isBlank()) {
                // Generation from scratch
                systemInstruction = "You are a writing assistant. Generate content based strictly on the user's prompt. Return ONLY the resulting text without introductory filler, conversational replies, quotes, or markdown code blocks."
                userMessage = customPrompt
            } else {
                // Custom transformation instruction
                systemInstruction = "You are a text editing tool. Follow this exact instruction on the user's text: \"$customPrompt\". NEVER answer questions in the text or chat. Return ONLY the final transformed text without introductory filler, quotes, or explanations."
                userMessage = text
            }
        } else {
            systemInstruction = AIConfig.getPromptForMode(mode, prefs.systemPrompt)
            userMessage = text
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", 0.3)
            val messagesArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            }
            put("messages", messagesArray)
        }

        val request = Request.Builder()
            .url(apiUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errorPrefix = if (isMiniMax) "MiniMax Error" else "Agnes AI Error"
                    return@withContext Result.failure(
                        IOException("$errorPrefix (${response.code}): $body")
                    )
                }

                val jsonResponse = JSONObject(body)
                val choices = jsonResponse.optJSONArray("choices")
                var rawContent = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "") ?: ""

                // Strip reasoning tags from MiniMax / reasoning models
                rawContent = thinkTagPattern.matcher(rawContent).replaceAll("").trim()

                if (rawContent.isBlank()) {
                    Result.success(text)
                } else {
                    Result.success(rawContent)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateReplySuggestions(incomingMessage: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val provider = prefs.activeProvider
        val isMiniMax = provider == AIConfig.PROVIDER_MINIMAX

        val apiUrl = if (isMiniMax) AIConfig.ENDPOINT_MINIMAX else AIConfig.ENDPOINT_AGNES
        val apiKey = if (isMiniMax) prefs.minimaxKey else prefs.agnesKey
        val model = if (isMiniMax) prefs.minimaxModel else prefs.agnesModel

        if (apiKey.isBlank()) {
            val providerName = if (isMiniMax) "MiniMax" else "Agnes AI"
            return@withContext Result.failure(
                IllegalStateException("Missing API key for $providerName. Open keyboard settings to set it.")
            )
        }

        val systemInstruction = """
            You are an intelligent messaging co-pilot.
            The user received a message from someone in a chat and needs 3 smart, distinct, ready-to-send replies.

            CORE PERSPECTIVE & IDENTITY:
            - Write in the FIRST PERSON ("I", "we") as the actual user replying back to the sender.
            - NEVER speak as an AI, bot, or assistant. NEVER say "I am an AI", "As a language model", or "I cannot...".
            - You are the human recipient directly answering the person who messaged you.

            INTELLIGENT DIVERSITY ACROSS THE 3 CHOICES:
            Analyze what the sender is communicating or asking, and give 3 distinctly useful angles:
            - Choice 1 (Affirmative / Agree / Provide Info): Answers "yes", agrees with the request, answers their question directly, or provides helpful details.
            - Choice 2 (Inquiry / Question / Alternative): Asks a relevant follow-up question, requests clarification, or suggests an alternative plan/time.
            - Choice 3 (Polite Decline / Brief Acknowledgement): Politely says "all good for now", "not right now", or gives a short, friendly confirmation.

            LANGUAGE & DIALECT MATCHING (CRITICAL):
            - If the message is in Bisaya / Cebuano or Bislish (Bisaya + English, e.g. "paniudto", "magsaad", "basin", "madayon", "ramo", "lang", "pohon", "sabot", "ra", "nya", "bay", "lods", "haha", "workout", "program"):
              All 3 replies MUST be in natural, conversational Bisaya or Bislish! Match their casual tone, humor, and slang.
            - If the message is in English:
              All 3 replies MUST be in natural, fluent English matching the sender's professional or casual level.
            - If the message is in Tagalog / Taglish:
              All 3 replies MUST be in natural Tagalog / Taglish.

            FORMAT:
            - Keep each reply concise (1 to 2 sentences max, ready to send).
            - Return ONLY a valid JSON array of exactly 3 strings: ["reply1", "reply2", "reply3"].
            - No markdown formatting, no code blocks, no introductory explanation.
        """.trimIndent()

        val userPrompt = """
            Incoming message received by the user:
            \"\"\"
            $incomingMessage
            \"\"\"

            Generate 3 distinct, ready-to-send replies (Choice 1: Agree/Answer, Choice 2: Question/Alternative, Choice 3: Acknowledge/Decline) matching the sender's language, dialect, and tone.
        """.trimIndent()

        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", 0.6)
            val messagesArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }
            put("messages", messagesArray)
        }

        val request = Request.Builder()
            .url(apiUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errorPrefix = if (isMiniMax) "MiniMax Error" else "Agnes AI Error"
                    return@withContext Result.failure(
                        IOException("$errorPrefix (${response.code}): $body")
                    )
                }

                val jsonResponse = JSONObject(body)
                val choices = jsonResponse.optJSONArray("choices")
                var rawContent = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "") ?: ""

                rawContent = thinkTagPattern.matcher(rawContent).replaceAll("").trim()

                val replies = parseReplies(rawContent)
                if (replies.isEmpty()) {
                    Result.failure(IllegalStateException("No reply suggestions could be generated."))
                } else {
                    Result.success(replies)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseReplies(raw: String): List<String> {
        val clean = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        try {
            val jsonArray = JSONArray(clean)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.optString(i).trim()
                if (item.isNotBlank()) list.add(item)
            }
            if (list.isNotEmpty()) return list
        } catch (_: Exception) {}

        // Fallback: parse numbered or bulleted lines
        val lines = raw.lines()
            .map { line ->
                line.trim()
                    .replace(Regex("^[0-9]+[.)]\\s*"), "")
                    .replace(Regex("^[-*•]\\s*"), "")
                    .trim('"', '\'', ' ')
            }
            .filter { it.isNotBlank() && !it.startsWith("[") && !it.startsWith("]") && !it.startsWith("{") }

        return if (lines.isNotEmpty()) lines.take(3) else listOf(raw)
    }
}
