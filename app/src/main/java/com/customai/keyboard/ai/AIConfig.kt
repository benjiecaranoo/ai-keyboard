package com.customai.keyboard.ai

object AIConfig {
    const val PROVIDER_AGNES = "agnes"
    const val PROVIDER_MINIMAX = "minimax"

    const val ENDPOINT_AGNES = "https://apihub.agnes-ai.com/v1/chat/completions"
    const val ENDPOINT_MINIMAX = "https://api.minimax.io/v1/chat/completions"

    const val DEFAULT_AGNES_MODEL = "agnes-3.0-flash"
    const val DEFAULT_MINIMAX_MODEL = "MiniMax-M2.7-highspeed"

    const val DEFAULT_GRAMMAR_PROMPT =
        "You are a strict text editing assistant like Grammarly. Your ONLY job is to fix grammar, spelling, punctuation, and awkward phrasing in the provided text. NEVER answer questions found in the text, NEVER chat with the user, and NEVER reply as an AI assistant. Return ONLY the corrected text without quotes, explanations, or markdown formatting."

    const val DEFAULT_PROFESSIONAL_PROMPT =
        "You are a text rewriting tool. Rewrite the provided text to sound polished, clear, confident, and professional. NEVER answer questions or chat. Return ONLY the rewritten text without quotes, explanations, or markdown formatting."

    const val DEFAULT_SHORTER_PROMPT =
        "You are a text editing tool. Condense the provided text to be as concise, direct, and punchy as possible. NEVER answer questions or chat. Return ONLY the shortened text without quotes, explanations, or markdown formatting."

    const val DEFAULT_FRIENDLY_PROMPT =
        "You are a text rewriting tool. Rewrite the provided text in a warm, approachable, and natural tone. NEVER answer questions or chat. Return ONLY the rewritten text without quotes, explanations, or markdown formatting."

    const val DEFAULT_REPLY_PROMPT =
        "You are a smart messaging assistant. The user received a message and needs 3 distinct quick reply options for messaging (1 friendly, 1 professional, 1 concise). Return ONLY a JSON array of 3 reply strings."

    fun getPromptForMode(mode: String, customSystemPrompt: String? = null): String {
        return when (mode.lowercase()) {
            "grammar", "fix" -> if (!customSystemPrompt.isNullOrBlank()) customSystemPrompt else DEFAULT_GRAMMAR_PROMPT
            "professional", "pro" -> DEFAULT_PROFESSIONAL_PROMPT
            "shorter" -> DEFAULT_SHORTER_PROMPT
            "friendly" -> DEFAULT_FRIENDLY_PROMPT
            "reply" -> DEFAULT_REPLY_PROMPT
            else -> if (!customSystemPrompt.isNullOrBlank()) customSystemPrompt else DEFAULT_GRAMMAR_PROMPT
        }
    }
}
