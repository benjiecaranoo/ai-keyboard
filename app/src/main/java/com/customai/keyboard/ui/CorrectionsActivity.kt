package com.customai.keyboard.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.customai.keyboard.data.PreferencesManager
import com.customai.keyboard.databinding.ActivityCorrectionsBinding

class CorrectionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCorrectionsBinding
    private lateinit var prefs: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCorrectionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PreferencesManager(this)

        binding.btnBack.setOnClickListener {
            finish()
        }

        loadSwitches()
        setupListeners()
    }

    private fun loadSwitches() {
        binding.swAutoCorrection.isChecked = prefs.autoCorrection
        binding.swAutoCapitalization.isChecked = prefs.autoCapitalization
        binding.swSpellCheck.isChecked = prefs.spellCheck
        binding.swGrammarCheck.isChecked = prefs.grammarCheck
        binding.swBlockOffensive.isChecked = prefs.blockOffensiveWords
        binding.swSuggestionStrip.isChecked = prefs.showSuggestionStrip
        binding.swWordSuggestions.isChecked = prefs.showWordSuggestions
        binding.swNextWordSuggestions.isChecked = prefs.nextWordSuggestions
        binding.swSuggestContacts.isChecked = prefs.suggestContacts
        binding.swSmartReplies.isChecked = prefs.smartReplies
    }

    private fun setupListeners() {
        // Auto-correction
        binding.swAutoCorrection.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoCorrection = isChecked
        }
        binding.rowAutoCorrection.setOnClickListener {
            binding.swAutoCorrection.toggle()
        }

        // Auto-capitalization
        binding.swAutoCapitalization.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoCapitalization = isChecked
        }
        binding.rowAutoCapitalization.setOnClickListener {
            binding.swAutoCapitalization.toggle()
        }

        // Spell check
        binding.swSpellCheck.setOnCheckedChangeListener { _, isChecked ->
            prefs.spellCheck = isChecked
        }
        binding.rowSpellCheck.setOnClickListener {
            binding.swSpellCheck.toggle()
        }

        // Grammar check
        binding.swGrammarCheck.setOnCheckedChangeListener { _, isChecked ->
            prefs.grammarCheck = isChecked
        }
        binding.rowGrammarCheck.setOnClickListener {
            binding.swGrammarCheck.toggle()
        }

        // Offensive words
        binding.swBlockOffensive.setOnCheckedChangeListener { _, isChecked ->
            prefs.blockOffensiveWords = isChecked
        }
        binding.rowBlockOffensive.setOnClickListener {
            binding.swBlockOffensive.toggle()
        }

        // Suggestion strip
        binding.swSuggestionStrip.setOnCheckedChangeListener { _, isChecked ->
            prefs.showSuggestionStrip = isChecked
        }
        binding.rowSuggestionStrip.setOnClickListener {
            binding.swSuggestionStrip.toggle()
        }

        // Word suggestions
        binding.swWordSuggestions.setOnCheckedChangeListener { _, isChecked ->
            prefs.showWordSuggestions = isChecked
        }
        binding.rowWordSuggestions.setOnClickListener {
            binding.swWordSuggestions.toggle()
        }

        // Next-word suggestions
        binding.swNextWordSuggestions.setOnCheckedChangeListener { _, isChecked ->
            prefs.nextWordSuggestions = isChecked
        }
        binding.rowNextWordSuggestions.setOnClickListener {
            binding.swNextWordSuggestions.toggle()
        }

        // Suggest contacts
        binding.swSuggestContacts.setOnCheckedChangeListener { _, isChecked ->
            prefs.suggestContacts = isChecked
        }
        binding.rowSuggestContacts.setOnClickListener {
            binding.swSuggestContacts.toggle()
        }

        // Smart replies
        binding.swSmartReplies.setOnCheckedChangeListener { _, isChecked ->
            prefs.smartReplies = isChecked
        }
        binding.rowSmartReplies.setOnClickListener {
            binding.swSmartReplies.toggle()
        }
    }
}
