package com.customai.keyboard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.customai.keyboard.R
import com.customai.keyboard.ai.AIConfig
import com.customai.keyboard.data.PreferencesManager
import com.customai.keyboard.databinding.ActivityMainBinding
import com.customai.keyboard.service.FloatingBubbleService
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PreferencesManager(this)

        setupStatusCheckers()
        setupFloatingBubbleControls()
        setupHeightControls()
        setupProviderSpinner()
        loadPreferences()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        updateKeyboardStatus()
        refreshHeightControls()
        updateFloatingBubbleStatus()
    }

    private fun setupHeightControls() {
        binding.sbKeyboardHeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val scale = PreferencesManager.MIN_HEIGHT_SCALE + (progress / 100f)
                    prefs.keyboardHeightScale = scale
                    updateHeightLabel(scale)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.btnSettingSmall.setOnClickListener {
            setHeightFromPreset(PreferencesManager.SCALE_SMALL)
        }
        binding.btnSettingNormal.setOnClickListener {
            setHeightFromPreset(PreferencesManager.SCALE_NORMAL)
        }
        binding.btnSettingTall.setOnClickListener {
            setHeightFromPreset(PreferencesManager.SCALE_TALL)
        }
        binding.btnSettingMax.setOnClickListener {
            setHeightFromPreset(PreferencesManager.SCALE_MAX)
        }

        refreshHeightControls()
    }

    private fun setHeightFromPreset(scale: Float) {
        prefs.keyboardHeightScale = scale
        refreshHeightControls()
    }

    private fun refreshHeightControls() {
        val currentScale = prefs.keyboardHeightScale
        val progress = ((currentScale - PreferencesManager.MIN_HEIGHT_SCALE) * 100).roundToInt().coerceIn(0, 70)
        binding.sbKeyboardHeight.progress = progress
        updateHeightLabel(currentScale)
    }

    private fun updateHeightLabel(scale: Float) {
        val percent = (scale * 100).roundToInt()
        val desc = when {
            percent < 85 -> "Small"
            percent in 85..105 -> "Normal"
            percent in 106..125 -> "Tall"
            else -> "Max"
        }
        binding.tvSettingsHeightPercent.text = "$percent% ($desc)"
    }

    private fun setupStatusCheckers() {
        binding.btnEnableKeyboard.setOnClickListener {
            val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
            startActivity(intent)
        }

        binding.btnSelectKeyboard.setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
    }

    private fun updateKeyboardStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabledMethods = imm.enabledInputMethodList
        val myPackage = packageName

        val isEnabled = enabledMethods.any { it.packageName == myPackage }
        val currentIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val isSelected = currentIme.contains(myPackage)

        when {
            isSelected -> {
                binding.tvKeyboardStatus.text = "✓ Keyboard is ENABLED and ACTIVE as current keyboard"
                binding.tvKeyboardStatus.setTextColor(getColor(R.color.kb_accent_green))
            }
            isEnabled -> {
                binding.tvKeyboardStatus.text = "Keyboard is enabled. Tap 'Select as Current Keyboard' to activate."
                binding.tvKeyboardStatus.setTextColor(getColor(R.color.kb_accent_amber))
            }
            else -> {
                binding.tvKeyboardStatus.text = "Keyboard is NOT enabled. Tap Step 1 to enable in Settings."
                binding.tvKeyboardStatus.setTextColor(getColor(R.color.kb_accent_red))
            }
        }
    }

    private fun setupFloatingBubbleControls() {
        binding.swFloatingBubble.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (Settings.canDrawOverlays(this)) {
                    prefs.floatingBubbleEnabled = true
                    startService(Intent(this, FloatingBubbleService::class.java))
                    updateFloatingBubbleStatus()
                } else {
                    binding.swFloatingBubble.isChecked = false
                    Toast.makeText(this, "Please grant 'Display over other apps' permission", Toast.LENGTH_LONG).show()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            } else {
                prefs.floatingBubbleEnabled = false
                stopService(Intent(this, FloatingBubbleService::class.java))
                updateFloatingBubbleStatus()
            }
        }
    }

    private fun updateFloatingBubbleStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val isEnabled = prefs.floatingBubbleEnabled && hasOverlay

        binding.swFloatingBubble.isChecked = isEnabled

        if (isEnabled) {
            binding.tvFloatingBubbleStatus.text = "✓ Floating Bubble is ACTIVE! Floats over your chats."
            binding.tvFloatingBubbleStatus.setTextColor(getColor(R.color.kb_accent_green))
            startService(Intent(this, FloatingBubbleService::class.java))
        } else if (!hasOverlay && prefs.floatingBubbleEnabled) {
            binding.tvFloatingBubbleStatus.text = "⚠️ Overlay permission missing. Tap toggle to grant permission."
            binding.tvFloatingBubbleStatus.setTextColor(getColor(R.color.kb_accent_amber))
        } else {
            binding.tvFloatingBubbleStatus.text = "Status: Disabled. Turn on to reply to chats without opening keyboard."
            binding.tvFloatingBubbleStatus.setTextColor(getColor(R.color.kb_text_muted))
        }
    }

    private fun setupProviderSpinner() {
        val providers = arrayOf("⚡ Agnes AI", "🧠 MiniMax")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, providers)
        binding.spnProvider.adapter = adapter

        binding.spnProvider.setSelection(
            if (prefs.activeProvider == AIConfig.PROVIDER_MINIMAX) 1 else 0
        )

        binding.spnProvider.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val newProvider = if (position == 1) AIConfig.PROVIDER_MINIMAX else AIConfig.PROVIDER_AGNES
                prefs.activeProvider = newProvider
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun loadPreferences() {
        binding.etAgnesKey.setText(prefs.agnesKey)
        binding.etAgnesModel.setText(prefs.agnesModel)
        binding.etMiniMaxKey.setText(prefs.minimaxKey)
        binding.etMiniMaxModel.setText(prefs.minimaxModel)
        binding.etSystemPrompt.setText(prefs.systemPrompt)
    }

    private fun setupListeners() {
        binding.btnOpenCorrections.setOnClickListener {
            val intent = Intent(this, CorrectionsActivity::class.java)
            startActivity(intent)
        }

        binding.btnSaveSettings.setOnClickListener {
            prefs.agnesKey = binding.etAgnesKey.text.toString().trim()
            prefs.agnesModel = binding.etAgnesModel.text.toString().trim().ifBlank { AIConfig.DEFAULT_AGNES_MODEL }
            prefs.minimaxKey = binding.etMiniMaxKey.text.toString().trim()
            prefs.minimaxModel = binding.etMiniMaxModel.text.toString().trim().ifBlank { AIConfig.DEFAULT_MINIMAX_MODEL }
            prefs.systemPrompt = binding.etSystemPrompt.text.toString().trim().ifBlank { AIConfig.DEFAULT_GRAMMAR_PROMPT }

            Toast.makeText(this, "AI Settings Saved Successfully!", Toast.LENGTH_SHORT).show()
        }
    }
}
