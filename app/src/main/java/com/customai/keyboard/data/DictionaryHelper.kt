package com.customai.keyboard.data

import java.util.Locale

object DictionaryHelper {

    // Common English typos to their automatic correction
    val AUTO_CORRECTIONS = mapOf(
        "teh" to "the",
        "adn" to "and",
        "cant" to "can't",
        "dont" to "don't",
        "wont" to "won't",
        "didnt" to "didn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "couldnt" to "couldn't",
        "shouldnt" to "shouldn't",
        "wouldnt" to "wouldn't",
        "hasnt" to "hasn't",
        "havent" to "haven't",
        "im" to "I'm",
        "ive" to "I've",
        "ill" to "I'll",
        "id" to "I'd",
        "youre" to "you're",
        "theyre" to "they're",
        "were" to "we're",
        "ther" to "there",
        "becuase" to "because",
        "recieve" to "receive",
        "seperate" to "separate",
        "definately" to "definitely",
        "untill" to "until",
        "thier" to "their",
        "wierd" to "weird",
        "goverment" to "government",
        "tommorow" to "tomorrow",
        "alot" to "a lot",
        "thru" to "through",
        "occured" to "occurred",
        "neccessary" to "necessary",
        "beleive" to "believe",
        "freind" to "friend",
        "shoudl" to "should",
        "woudl" to "would",
        "coudl" to "could",
        "wich" to "which",
        "truely" to "truly",
        "helpfull" to "helpful",
        "beautifull" to "beautiful",
        "thnks" to "thanks",
        "plz" to "please",
        "pls" to "please"
    )

    // Next-word prediction context map
    private val NEXT_WORD_PREDICTIONS = mapOf(
        "how" to listOf("are", "is", "about"),
        "what" to listOf("is", "are", "do"),
        "thank" to listOf("you", "so", "very"),
        "thanks" to listOf("for", "you", "again"),
        "i" to listOf("am", "will", "have"),
        "you" to listOf("are", "can", "know"),
        "we" to listOf("are", "will", "can"),
        "good" to listOf("morning", "day", "night"),
        "let" to listOf("me", "us", "know"),
        "see" to listOf("you", "soon", "later"),
        "can" to listOf("you", "we", "I"),
        "where" to listOf("are", "is", "were"),
        "it" to listOf("is", "was", "will"),
        "have" to listOf("a", "been", "to"),
        "going" to listOf("to", "out", "home"),
        "nice" to listOf("to", "meeting", "day"),
        "please" to listOf("let", "find", "call"),
        "are" to listOf("you", "we", "they"),
        "is" to listOf("it", "there", "that"),
        "do" to listOf("you", "not", "we")
    )

    // Top frequent English words for autocomplete suggestions
    private val COMMON_WORDS = listOf(
        "the", "be", "to", "of", "and", "a", "in", "that", "have", "I",
        "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
        "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
        "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
        "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
        "when", "make", "can", "like", "time", "no", "just", "him", "know", "take",
        "people", "into", "year", "your", "good", "some", "could", "them", "see", "other",
        "than", "then", "now", "look", "only", "come", "its", "over", "think", "also",
        "back", "after", "use", "two", "how", "our", "work", "first", "well", "way",
        "even", "new", "want", "because", "any", "these", "give", "day", "most", "us",
        "hello", "help", "here", "happy", "hope", "home", "hear", "hard", "hold", "hour",
        "thanks", "thank", "today", "tomorrow", "tonight", "talk", "tell", "together",
        "please", "phone", "place", "part", "problem", "point", "plan", "play",
        "great", "game", "group", "general", "girl", "guy", "grow",
        "friend", "family", "find", "feel", "fast", "fun", "food", "fact",
        "sure", "start", "stop", "send", "same", "seem", "show", "still", "small",
        "need", "never", "next", "night", "number", "name", "nice",
        "again", "always", "already", "almost", "around", "ask", "answer",
        "week", "weekend", "world", "water", "write", "wait", "while", "where", "why",
        "yes", "yeah", "yesterday", "yet", "young",
        "love", "leave", "last", "long", "little", "live", "life", "learn", "later",
        "much", "many", "maybe", "more", "meet", "meeting", "message", "money",
        "call", "check", "change", "come", "care", "city", "case", "clear",
        "busy", "best", "better", "both", "book", "business", "bring",
        "really", "right", "read", "remember", "ready", "run", "room"
    )

    private val OFFENSIVE_WORDS = setOf(
        "fuck", "shit", "bitch", "asshole", "bastard", "dick", "cunt", "pussy"
    )

    /**
     * Get 3 word suggestions for the prefix currently typed.
     */
    fun getWordSuggestions(prefix: String, blockOffensive: Boolean = true): List<String> {
        if (prefix.isBlank()) return emptyList()

        val lowerPrefix = prefix.lowercase(Locale.ROOT)
        val isCapitalized = prefix.isNotEmpty() && prefix[0].isUpperCase()

        val candidates = mutableListOf<String>()

        // 1. Direct typo correction candidate
        AUTO_CORRECTIONS[lowerPrefix]?.let {
            candidates.add(it)
        }

        // 2. Exact/prefix matches from common words
        for (w in COMMON_WORDS) {
            if (candidates.size >= 5) break
            val lowerW = w.lowercase(Locale.ROOT)
            if (lowerW.startsWith(lowerPrefix) && !candidates.contains(lowerW) && lowerW != lowerPrefix) {
                if (blockOffensive && OFFENSIVE_WORDS.contains(lowerW)) continue
                candidates.add(lowerW)
            }
        }

        // Format case to match typed prefix
        return candidates.take(3).map { word ->
            if (isCapitalized && word.isNotEmpty()) {
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            } else {
                word
            }
        }
    }

    /**
     * Get 3 next-word predictions based on the previous word.
     */
    fun getNextWordSuggestions(previousWord: String): List<String> {
        val lower = previousWord.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        val list = NEXT_WORD_PREDICTIONS[lower]
        return list ?: listOf("I", "the", "you")
    }

    /**
     * Checks if a word is a known typo and returns its auto-correction if enabled.
     */
    fun getAutoCorrection(word: String): String? {
        val clean = word.trim()
        val isCap = clean.isNotEmpty() && clean[0].isUpperCase()
        val correction = AUTO_CORRECTIONS[clean.lowercase(Locale.ROOT)] ?: return null

        return if (isCap && correction.isNotEmpty()) {
            correction.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        } else {
            correction
        }
    }
}
