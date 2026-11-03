package com.customai.keyboard.data

import android.content.Context
import android.content.SharedPreferences
import com.customai.keyboard.ai.AIConfig

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var activeProvider: String
        get() = prefs.getString(KEY_ACTIVE_PROVIDER, AIConfig.PROVIDER_AGNES) ?: AIConfig.PROVIDER_AGNES
        set(value) = prefs.edit().putString(KEY_ACTIVE_PROVIDER, value).apply()

    var agnesKey: String
        get() = prefs.getString(KEY_AGNES_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_AGNES_KEY, value).apply()

    var agnesModel: String
        get() = prefs.getString(KEY_AGNES_MODEL, AIConfig.DEFAULT_AGNES_MODEL) ?: AIConfig.DEFAULT_AGNES_MODEL
        set(value) = prefs.edit().putString(KEY_AGNES_MODEL, value).apply()

    var minimaxKey: String
        get() = prefs.getString(KEY_MINIMAX_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_MINIMAX_KEY, value).apply()

    var minimaxModel: String
        get() = prefs.getString(KEY_MINIMAX_MODEL, AIConfig.DEFAULT_MINIMAX_MODEL) ?: AIConfig.DEFAULT_MINIMAX_MODEL
        set(value) = prefs.edit().putString(KEY_MINIMAX_MODEL, value).apply()

    var systemPrompt: String
        get() = prefs.getString(KEY_SYSTEM_PROMPT, AIConfig.DEFAULT_GRAMMAR_PROMPT) ?: AIConfig.DEFAULT_GRAMMAR_PROMPT
        set(value) = prefs.edit().putString(KEY_SYSTEM_PROMPT, value).apply()

    var hapticFeedbackEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, value).apply()

    var keyboardHeightScale: Float
        get() = prefs.getFloat(KEY_KEYBOARD_HEIGHT_SCALE, DEFAULT_HEIGHT_SCALE)
        set(value) = prefs.edit().putFloat(
            KEY_KEYBOARD_HEIGHT_SCALE,
            value.coerceIn(MIN_HEIGHT_SCALE, MAX_HEIGHT_SCALE)
        ).apply()

    var autoSuggestReplies: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SUGGEST_REPLIES, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SUGGEST_REPLIES, value).apply()

    var autoCorrection: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CORRECTION, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CORRECTION, value).apply()

    var autoCapitalization: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CAPITALIZATION, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CAPITALIZATION, value).apply()

    var spellCheck: Boolean
        get() = prefs.getBoolean(KEY_SPELL_CHECK, true)
        set(value) = prefs.edit().putBoolean(KEY_SPELL_CHECK, value).apply()

    var grammarCheck: Boolean
        get() = prefs.getBoolean(KEY_GRAMMAR_CHECK, true)
        set(value) = prefs.edit().putBoolean(KEY_GRAMMAR_CHECK, value).apply()

    var blockOffensiveWords: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_OFFENSIVE_WORDS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_OFFENSIVE_WORDS, value).apply()

    var showSuggestionStrip: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SUGGESTION_STRIP, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SUGGESTION_STRIP, value).apply()

    var showWordSuggestions: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WORD_SUGGESTIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_WORD_SUGGESTIONS, value).apply()

    var nextWordSuggestions: Boolean
        get() = prefs.getBoolean(KEY_NEXT_WORD_SUGGESTIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NEXT_WORD_SUGGESTIONS, value).apply()

    var suggestContacts: Boolean
        get() = prefs.getBoolean(KEY_SUGGEST_CONTACTS, false)
        set(value) = prefs.edit().putBoolean(KEY_SUGGEST_CONTACTS, value).apply()

    var smartReplies: Boolean
        get() = autoSuggestReplies
        set(value) { autoSuggestReplies = value }

    var floatingBubbleEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_BUBBLE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_BUBBLE_ENABLED, value).apply()

    var recentEmojis: String
        get() = prefs.getString(KEY_RECENT_EMOJIS, "😂,❤️,👍,🔥,😊,🥺,🙏,✨,🤣,😍,🎉,💯") ?: "😂,❤️,👍,🔥,😊,🥺,🙏,✨,🤣,😍,🎉,💯"
        set(value) = prefs.edit().putString(KEY_RECENT_EMOJIS, value).apply()

    fun addRecentEmoji(emoji: String) {
        val list = recentEmojis.split(",").map { it.trim() }.filter { it.isNotBlank() && it != emoji }.toMutableList()
        list.add(0, emoji)
        recentEmojis = list.take(30).joinToString(",")
    }

    fun toggleProvider(): String {
        val next = if (activeProvider == AIConfig.PROVIDER_AGNES) {
            AIConfig.PROVIDER_MINIMAX
        } else {
            AIConfig.PROVIDER_AGNES
        }
        activeProvider = next
        return next
    }

    companion object {
        private const val PREFS_NAME = "custom_ai_keyboard_prefs"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
        private const val KEY_AGNES_KEY = "agnes_key"
        private const val KEY_AGNES_MODEL = "agnes_model"
        private const val KEY_MINIMAX_KEY = "minimax_key"
        private const val KEY_MINIMAX_MODEL = "minimax_model"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_KEYBOARD_HEIGHT_SCALE = "keyboard_height_scale"
        private const val KEY_AUTO_SUGGEST_REPLIES = "auto_suggest_replies"

        private const val KEY_AUTO_CORRECTION = "auto_correction"
        private const val KEY_AUTO_CAPITALIZATION = "auto_capitalization"
        private const val KEY_SPELL_CHECK = "spell_check"
        private const val KEY_GRAMMAR_CHECK = "grammar_check"
        private const val KEY_BLOCK_OFFENSIVE_WORDS = "block_offensive_words"
        private const val KEY_SHOW_SUGGESTION_STRIP = "show_suggestion_strip"
        private const val KEY_SHOW_WORD_SUGGESTIONS = "show_word_suggestions"
        private const val KEY_NEXT_WORD_SUGGESTIONS = "next_word_suggestions"
        private const val KEY_SUGGEST_CONTACTS = "suggest_contacts"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
        private const val KEY_FLOATING_BUBBLE_ENABLED = "floating_bubble_enabled"

        const val DEFAULT_HEIGHT_SCALE = 1.0f
        const val MIN_HEIGHT_SCALE = 0.70f
        const val MAX_HEIGHT_SCALE = 1.40f

        const val SCALE_SMALL = 0.80f
        const val SCALE_NORMAL = 1.00f
        const val SCALE_TALL = 1.20f
        const val SCALE_MAX = 1.35f
    }
}
