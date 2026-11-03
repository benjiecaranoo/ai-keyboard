package com.customai.keyboard.service

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.customai.keyboard.R
import com.customai.keyboard.ai.AIConfig
import com.customai.keyboard.ai.AIService
import com.customai.keyboard.data.DictionaryHelper
import com.customai.keyboard.data.EmojiCategory
import com.customai.keyboard.data.EmojiData
import com.customai.keyboard.data.PreferencesManager
import com.customai.keyboard.ui.EmojiAdapter
import com.customai.keyboard.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class AIInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var prefs: PreferencesManager
    private lateinit var aiService: AIService
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

    private lateinit var rootView: View
    private lateinit var tvEngineBadge: TextView
    private lateinit var btnOpenSettings: TextView
    private lateinit var btnSwitchIme: TextView

    // AI Mode Buttons
    private lateinit var btnModeFix: TextView
    private lateinit var btnModeReply: TextView
    private lateinit var btnModeEmoji: TextView
    private lateinit var btnModePro: TextView
    private lateinit var btnModeShorter: TextView
    private lateinit var btnModeFriendly: TextView
    private lateinit var btnModeCustom: TextView
    private lateinit var btnModeResize: TextView

    // Smart reply controls
    private lateinit var smartReplyContainer: LinearLayout
    private lateinit var tvReplyHeader: TextView
    private lateinit var btnReplyRetry: TextView
    private lateinit var btnReplyDismiss: TextView
    private lateinit var replyLoadingLayout: LinearLayout
    private lateinit var tvReplyLoadingStatus: TextView
    private lateinit var replyInputPromptContainer: LinearLayout
    private lateinit var etReplyIncomingMessage: EditText
    private lateinit var btnPasteReplyMessage: TextView
    private lateinit var btnSubmitReplyMessage: TextView
    private lateinit var replyOptionsScrollView: HorizontalScrollView
    private lateinit var replyOptionsContainer: LinearLayout
    private var lastReplyTargetMessage: String = ""

    // Custom prompt bar
    private lateinit var customPromptContainer: LinearLayout
    private lateinit var etCustomPrompt: EditText
    private lateinit var btnCustomSubmit: TextView
    private lateinit var btnCustomClose: TextView

    // Resize controls
    private lateinit var resizeControlContainer: LinearLayout
    private lateinit var dragHandleBar: LinearLayout
    private lateinit var btnResizeMinus: TextView
    private lateinit var tvResizePercent: TextView
    private lateinit var btnResizePlus: TextView
    private lateinit var btnPresetSmall: TextView
    private lateinit var btnPresetNormal: TextView
    private lateinit var btnPresetTall: TextView
    private lateinit var btnPresetMax: TextView
    private lateinit var btnResizeReset: TextView
    private lateinit var btnResizeDone: TextView

    // Suggestion preview container
    private lateinit var suggestionContainer: LinearLayout
    private lateinit var loadingLayout: LinearLayout
    private lateinit var tvLoadingStatus: TextView
    private lateinit var tvSuggestionText: TextView
    private lateinit var suggestionActions: LinearLayout
    private lateinit var btnSuggestionAccept: TextView
    private lateinit var btnSuggestionRetry: TextView
    private lateinit var btnSuggestionCopy: TextView
    private lateinit var btnSuggestionDismiss: TextView

    // Word suggestion strip
    private lateinit var wordSuggestionStrip: LinearLayout
    private lateinit var tvSuggestion1: TextView
    private lateinit var tvSuggestion2: TextView
    private lateinit var tvSuggestion3: TextView
    private var currentSuggestionPrefix = ""
    private var isCurrentSuggestionCompletion = false

    // Keyboard rows
    private lateinit var keysContainer: LinearLayout
    private lateinit var row1: LinearLayout
    private lateinit var row2: LinearLayout
    private lateinit var row3: LinearLayout
    private lateinit var row4: LinearLayout

    // Emoji Picker container and controls
    private lateinit var emojiContainer: LinearLayout
    private lateinit var emojiCategoryTabs: LinearLayout
    private lateinit var rvEmojiGrid: RecyclerView
    private lateinit var btnEmojiToAbc: TextView
    private lateinit var btnEmojiSpace: TextView
    private lateinit var btnEmojiBackspace: TextView
    private lateinit var btnEmojiEnter: TextView
    private lateinit var emojiAdapter: EmojiAdapter
    private var isEmojiMode = false
    private var selectedEmojiCategoryId = "recent"

    // Floating Smart Clipboard Paste & Reply Banner (Gboard style)
    private lateinit var clipboardBanner: LinearLayout
    private lateinit var tvClipboardSnippet: TextView
    private lateinit var btnClipboardReply: TextView
    private lateinit var btnClipboardPaste: TextView
    private lateinit var btnClipboardDismiss: TextView
    private var lastDismissedClip: String = ""

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (::clipboardBanner.isInitialized) {
            checkAndShowClipboardBanner()
        }
    }

    // Keyboard state
    private var isShifted = false
    private var isSymbolMode = false
    private val letterKeyViews = mutableListOf<Pair<TextView, String>>()
    private var shiftButtonView: TextView? = null

    // Context tracking for AI replace
    private var lastExtractedText = ""
    private var lastUsedMode = "grammar"
    private var lastCustomPrompt = ""
    private var isPartialSelection = false
    private var selectionLengthBefore = 0
    private var selectionLengthAfter = 0

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesManager(this)
        aiService = AIService(prefs)
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.removePrimaryClipChangedListener(clipListener)
        repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
        repeatHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val themedContext = android.view.ContextThemeWrapper(this, R.style.Theme_CustomAIKeyboard)
        rootView = LayoutInflater.from(themedContext).inflate(R.layout.keyboard_view, null)

        initViews(rootView)
        setupAIControls()
        setupSuggestionActions()
        setupResizeControls()
        setupReplyActions()
        setupEmojiPicker()
        setupClipboardBanner()
        setupSuggestionStripListeners()
        applyKeyboardScale(prefs.keyboardHeightScale, updateViews = false)
        renderKeyboardLayout()
        checkAutoCapitalize()
        updateSuggestions()

        return rootView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        updateEngineBadge()
        hideSuggestion()
        hideSmartReply()
        hideEmojiPicker()
        customPromptContainer.visibility = View.GONE
        resizeControlContainer.visibility = View.GONE
        btnModeReply.visibility = if (prefs.smartReplies) View.VISIBLE else View.GONE
        applyKeyboardScale(prefs.keyboardHeightScale, updateViews = false)
        renderKeyboardLayout()
        checkAutoCapitalize()
        updateSuggestions()
        if (prefs.smartReplies) {
            checkClipboardForReplyAffordance()
            checkAndShowClipboardBanner()
        }
    }

    private fun initViews(v: View) {
        tvEngineBadge = v.findViewById(R.id.tvEngineBadge)
        btnOpenSettings = v.findViewById(R.id.btnOpenSettings)
        btnSwitchIme = v.findViewById(R.id.btnSwitchIme)
        btnSwitchIme.setOnClickListener {
            showImePicker()
        }

        btnModeFix = v.findViewById(R.id.btnModeFix)
        btnModeReply = v.findViewById(R.id.btnModeReply)
        btnModeEmoji = v.findViewById(R.id.btnModeEmoji)
        btnModePro = v.findViewById(R.id.btnModePro)
        btnModeShorter = v.findViewById(R.id.btnModeShorter)
        btnModeFriendly = v.findViewById(R.id.btnModeFriendly)
        btnModeCustom = v.findViewById(R.id.btnModeCustom)
        btnModeResize = v.findViewById(R.id.btnModeResize)

        keysContainer = v.findViewById(R.id.keysContainer)
        emojiContainer = v.findViewById(R.id.emojiContainer)
        emojiCategoryTabs = v.findViewById(R.id.emojiCategoryTabs)
        rvEmojiGrid = v.findViewById(R.id.rvEmojiGrid)
        btnEmojiToAbc = v.findViewById(R.id.btnEmojiToAbc)
        btnEmojiSpace = v.findViewById(R.id.btnEmojiSpace)
        btnEmojiBackspace = v.findViewById(R.id.btnEmojiBackspace)
        btnEmojiEnter = v.findViewById(R.id.btnEmojiEnter)

        clipboardBanner = v.findViewById(R.id.clipboardBanner)
        tvClipboardSnippet = v.findViewById(R.id.tvClipboardSnippet)
        btnClipboardReply = v.findViewById(R.id.btnClipboardReply)
        btnClipboardPaste = v.findViewById(R.id.btnClipboardPaste)
        btnClipboardDismiss = v.findViewById(R.id.btnClipboardDismiss)

        smartReplyContainer = v.findViewById(R.id.smartReplyContainer)
        tvReplyHeader = v.findViewById(R.id.tvReplyHeader)
        btnReplyRetry = v.findViewById(R.id.btnReplyRetry)
        btnReplyDismiss = v.findViewById(R.id.btnReplyDismiss)
        replyLoadingLayout = v.findViewById(R.id.replyLoadingLayout)
        tvReplyLoadingStatus = v.findViewById(R.id.tvReplyLoadingStatus)
        replyInputPromptContainer = v.findViewById(R.id.replyInputPromptContainer)
        etReplyIncomingMessage = v.findViewById(R.id.etReplyIncomingMessage)
        btnPasteReplyMessage = v.findViewById(R.id.btnPasteReplyMessage)
        btnSubmitReplyMessage = v.findViewById(R.id.btnSubmitReplyMessage)
        replyOptionsScrollView = v.findViewById(R.id.replyOptionsScrollView)
        replyOptionsContainer = v.findViewById(R.id.replyOptionsContainer)

        customPromptContainer = v.findViewById(R.id.customPromptContainer)
        etCustomPrompt = v.findViewById(R.id.etCustomPrompt)
        btnCustomSubmit = v.findViewById(R.id.btnCustomSubmit)
        btnCustomClose = v.findViewById(R.id.btnCustomClose)

        resizeControlContainer = v.findViewById(R.id.resizeControlContainer)
        dragHandleBar = v.findViewById(R.id.dragHandleBar)
        btnResizeMinus = v.findViewById(R.id.btnResizeMinus)
        tvResizePercent = v.findViewById(R.id.tvResizePercent)
        btnResizePlus = v.findViewById(R.id.btnResizePlus)
        btnPresetSmall = v.findViewById(R.id.btnPresetSmall)
        btnPresetNormal = v.findViewById(R.id.btnPresetNormal)
        btnPresetTall = v.findViewById(R.id.btnPresetTall)
        btnPresetMax = v.findViewById(R.id.btnPresetMax)
        btnResizeReset = v.findViewById(R.id.btnResizeReset)
        btnResizeDone = v.findViewById(R.id.btnResizeDone)

        suggestionContainer = v.findViewById(R.id.suggestionContainer)
        loadingLayout = v.findViewById(R.id.loadingLayout)
        tvLoadingStatus = v.findViewById(R.id.tvLoadingStatus)
        tvSuggestionText = v.findViewById(R.id.tvSuggestionText)
        suggestionActions = v.findViewById(R.id.suggestionActions)
        btnSuggestionAccept = v.findViewById(R.id.btnSuggestionAccept)
        btnSuggestionRetry = v.findViewById(R.id.btnSuggestionRetry)
        btnSuggestionCopy = v.findViewById(R.id.btnSuggestionCopy)
        btnSuggestionDismiss = v.findViewById(R.id.btnSuggestionDismiss)

        row1 = v.findViewById(R.id.row1)
        row2 = v.findViewById(R.id.row2)
        row3 = v.findViewById(R.id.row3)
        row4 = v.findViewById(R.id.row4)

        wordSuggestionStrip = v.findViewById(R.id.wordSuggestionStrip)
        tvSuggestion1 = v.findViewById(R.id.tvSuggestion1)
        tvSuggestion2 = v.findViewById(R.id.tvSuggestion2)
        tvSuggestion3 = v.findViewById(R.id.tvSuggestion3)
    }

    private fun updateEngineBadge() {
        val provider = prefs.activeProvider
        tvEngineBadge.text = if (provider == AIConfig.PROVIDER_MINIMAX) "🧠 MiniMax" else "⚡ Agnes"
    }

    private fun setupAIControls() {
        // Toggle provider on badge click
        tvEngineBadge.setOnClickListener {
            performHaptic()
            val next = prefs.toggleProvider()
            updateEngineBadge()
            Toast.makeText(this, "Switched to ${if (next == AIConfig.PROVIDER_MINIMAX) "MiniMax" else "Agnes AI"}", Toast.LENGTH_SHORT).show()
        }

        btnOpenSettings.setOnClickListener {
            performHaptic()
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        }

        btnModeFix.setOnClickListener {
            hideEmojiPicker()
            hideSmartReply()
            triggerAIMode("grammar")
        }
        btnModeReply.setOnClickListener {
            hideEmojiPicker()
            triggerReplyMode()
        }
        btnModeEmoji.setOnClickListener {
            performHaptic()
            toggleEmojiPicker()
        }
        btnModePro.setOnClickListener {
            hideEmojiPicker()
            hideSmartReply()
            triggerAIMode("professional")
        }
        btnModeShorter.setOnClickListener {
            hideEmojiPicker()
            hideSmartReply()
            triggerAIMode("shorter")
        }
        btnModeFriendly.setOnClickListener {
            hideEmojiPicker()
            hideSmartReply()
            triggerAIMode("friendly")
        }

        btnModeCustom.setOnClickListener {
            performHaptic()
            resizeControlContainer.visibility = View.GONE
            hideSmartReply()
            if (customPromptContainer.visibility == View.VISIBLE) {
                customPromptContainer.visibility = View.GONE
            } else {
                customPromptContainer.visibility = View.VISIBLE
                etCustomPrompt.requestFocus()
            }
        }

        btnCustomClose.setOnClickListener {
            customPromptContainer.visibility = View.GONE
        }

        btnCustomSubmit.setOnClickListener {
            val prompt = etCustomPrompt.text.toString().trim()
            if (prompt.isNotBlank()) {
                customPromptContainer.visibility = View.GONE
                triggerAIMode("custom", prompt)
            }
        }
    }

    private fun setupReplyActions() {
        btnReplyRetry.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            if (clipText.isNotBlank() && isValidChatMessage(clipText)) {
                executeSmartReplyWorkflow(clipText)
            } else if (lastReplyTargetMessage.isNotBlank()) {
                executeSmartReplyWorkflow(lastReplyTargetMessage)
            } else {
                triggerReplyMode()
            }
        }

        btnReplyDismiss.setOnClickListener {
            performHaptic()
            hideSmartReply()
        }

        btnPasteReplyMessage.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            if (clipText.isNotBlank()) {
                etReplyIncomingMessage.setText(clipText)
                etReplyIncomingMessage.setSelection(clipText.length)
            } else {
                Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            }
        }

        btnSubmitReplyMessage.setOnClickListener {
            performHaptic()
            val text = etReplyIncomingMessage.text.toString().trim()
            if (text.isNotBlank()) {
                executeSmartReplyWorkflow(text)
            } else {
                Toast.makeText(this, "Please enter a message to reply to", Toast.LENGTH_SHORT).show()
            }
        }

        etReplyIncomingMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val text = etReplyIncomingMessage.text.toString().trim()
                if (text.isNotBlank()) {
                    executeSmartReplyWorkflow(text)
                    true
                } else false
            } else false
        }
    }

    private fun setupClipboardBanner() {
        btnClipboardReply.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            clipboardBanner.visibility = View.GONE
            if (isValidChatMessage(clipText)) {
                executeSmartReplyWorkflow(clipText)
            } else {
                triggerReplyMode()
            }
        }

        btnClipboardPaste.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
            clipboardBanner.visibility = View.GONE
            if (clipText.isNotEmpty()) {
                currentInputConnection?.commitText(clipText, 1)
            }
        }

        btnClipboardDismiss.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            lastDismissedClip = clipText
            clipboardBanner.visibility = View.GONE
        }
    }

    private fun checkAndShowClipboardBanner() {
        if (!::clipboardBanner.isInitialized) return
        try {
            // Don't show floating banner if emoji picker, resize, or smart reply is actively showing
            if (isEmojiMode || smartReplyContainer.visibility == View.VISIBLE || resizeControlContainer.visibility == View.VISIBLE) {
                clipboardBanner.visibility = View.GONE
                return
            }

            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = clipboard?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val clipText = clip.getItemAt(0)?.text?.toString()?.trim() ?: ""
                if (clipText.isNotBlank() && clipText != lastDismissedClip && isValidChatMessage(clipText)) {
                    val snippet = if (clipText.length > 28) clipText.take(28) + "…" else clipText
                    tvClipboardSnippet.text = "\"$snippet\""
                    clipboardBanner.visibility = View.VISIBLE
                    btnModeReply.text = "💬 Reply"
                    btnModeReply.setBackgroundResource(R.drawable.bg_key_accent)
                    btnModeReply.setTextColor(getColor(R.color.kb_key_accent_text))
                    return
                }
            }
        } catch (_: Exception) {}
        clipboardBanner.visibility = View.GONE
        btnModeReply.text = getString(R.string.mode_reply)
        btnModeReply.setBackgroundResource(R.drawable.bg_ai_chip)
        btnModeReply.setTextColor(getColor(R.color.kb_text_primary))
    }

    private fun isValidChatMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 2 || trimmed.length > 1000) return false
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return false
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.contains("\"")) return false
        if (trimmed.startsWith("<") && trimmed.endsWith(">")) return false
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return false
        if (trimmed.contains("\"error\":") || trimmed.contains("Exception in thread") ||
            trimmed.contains("at com.android.") || trimmed.contains("Traceback (most recent call last)")
        ) return false
        return true
    }

    private fun triggerReplyMode() {
        performHaptic()
        hideEmojiPicker()
        hideSuggestion()
        if (::clipboardBanner.isInitialized) {
            clipboardBanner.visibility = View.GONE
        }
        customPromptContainer.visibility = View.GONE
        resizeControlContainer.visibility = View.GONE
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }

        // 1. (Clipboard) Check copied message first!
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
        if (isValidChatMessage(clipText)) {
            executeSmartReplyWorkflow(clipText)
            return
        }

        // 2. Check selected text in input field
        val ic = currentInputConnection
        val selectedText = ic?.getSelectedText(0)?.toString()?.trim() ?: ""
        if (selectedText.isNotBlank() && isValidChatMessage(selectedText)) {
            executeSmartReplyWorkflow(selectedText)
            return
        }

        // 3. Check current text in field
        val before = ic?.getTextBeforeCursor(1000, 0)?.toString()?.trim() ?: ""
        val after = ic?.getTextAfterCursor(1000, 0)?.toString()?.trim() ?: ""
        val fieldText = (before + after).trim()
        if (fieldText.isNotBlank() && isValidChatMessage(fieldText)) {
            executeSmartReplyWorkflow(fieldText)
            return
        }

        // 4. Prompt manual input or paste
        smartReplyContainer.visibility = View.VISIBLE
        replyLoadingLayout.visibility = View.GONE
        replyOptionsScrollView.visibility = View.GONE
        replyInputPromptContainer.visibility = View.VISIBLE
        tvReplyHeader.text = "💬 Paste or Type Message Below"
        etReplyIncomingMessage.setText("")
        
        // Auto-fill clipboard if present
        if (clipText.isNotBlank() && !clipText.startsWith("{") && !clipText.startsWith("http")) {
            etReplyIncomingMessage.setText(clipText)
            etReplyIncomingMessage.setSelection(clipText.length)
        }
        etReplyIncomingMessage.requestFocus()
    }

    private fun executeSmartReplyWorkflow(incomingMessage: String) {
        lastReplyTargetMessage = incomingMessage

        if (::clipboardBanner.isInitialized) {
            clipboardBanner.visibility = View.GONE
        }
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }
        smartReplyContainer.visibility = View.VISIBLE
        replyLoadingLayout.visibility = View.VISIBLE
        replyInputPromptContainer.visibility = View.GONE
        replyOptionsScrollView.visibility = View.GONE
        replyOptionsContainer.removeAllViews()

        val preview = if (incomingMessage.length > 25) incomingMessage.take(25) + "…" else incomingMessage
        tvReplyHeader.text = "Replying to: \"$preview\""

        serviceScope.launch {
            val result = aiService.generateReplySuggestions(incomingMessage)
            withContext(Dispatchers.Main) {
                replyLoadingLayout.visibility = View.GONE
                result.fold(
                    onSuccess = { replies ->
                        showReplyOptions(replies)
                    },
                    onFailure = { error ->
                        Toast.makeText(this@AIInputMethodService, "Error: ${error.localizedMessage}", Toast.LENGTH_SHORT).show()
                        tvReplyHeader.text = "⚠️ Failed to generate replies"
                        replyInputPromptContainer.visibility = View.VISIBLE
                    }
                )
            }
        }
    }

    private fun showReplyOptions(replies: List<String>) {
        replyOptionsContainer.removeAllViews()
        replyOptionsScrollView.visibility = View.VISIBLE

        val labels = listOf("👍 Yes / Agree", "❓ Ask / Question", "👌 Short / Noted")

        replies.forEachIndexed { index, replyText ->
            val badgeLabel = if (index < labels.size) labels[index] else "💬 Option ${index + 1}"
            addReplyOptionCard(badgeLabel, replyText)
        }
    }

    private fun addReplyOptionCard(badge: String, text: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_input_field)
            val padH = dpToPx(10)
            val padV = dpToPx(6)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, dpToPx(8), 0)
            }
            isClickable = true
            isFocusable = false

            val tvBadge = TextView(context).apply {
                this.text = badge
                textSize = 10f
                setTextColor(getColor(R.color.kb_key_accent))
                typeface = Typeface.DEFAULT_BOLD
            }
            addView(tvBadge)

            val tvText = TextView(context).apply {
                this.text = text
                textSize = 12f
                setTextColor(getColor(R.color.kb_text_primary))
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dpToPx(2), 0, 0)
            }
            addView(tvText)

            setOnClickListener {
                performHaptic(this)
                val ic = currentInputConnection
                ic?.commitText(text, 1)
                hideSmartReply()
                Toast.makeText(context, "Reply inserted!", Toast.LENGTH_SHORT).show()
            }
        }
        replyOptionsContainer.addView(card)
    }

    private fun hideSmartReply() {
        smartReplyContainer.visibility = View.GONE
        if (::wordSuggestionStrip.isInitialized && prefs.showSuggestionStrip) {
            wordSuggestionStrip.visibility = View.VISIBLE
        }
        checkAndShowClipboardBanner()
    }

    private fun checkClipboardForReplyAffordance() {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            if (isValidChatMessage(clipText)) {
                btnModeReply.text = "💬 Reply"
                btnModeReply.setBackgroundResource(R.drawable.bg_key_accent)
                btnModeReply.setTextColor(getColor(R.color.kb_key_accent_text))
            } else {
                btnModeReply.text = getString(R.string.mode_reply)
                btnModeReply.setBackgroundResource(R.drawable.bg_ai_chip)
                btnModeReply.setTextColor(getColor(R.color.kb_text_primary))
            }
        } catch (_: Exception) {}
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()

    private fun setupSuggestionActions() {
        btnSuggestionAccept.setOnClickListener {
            performHaptic()
            val suggestion = tvSuggestionText.text.toString()
            applySuggestion(suggestion)
            hideSuggestion()
        }

        btnSuggestionRetry.setOnClickListener {
            performHaptic()
            executeAIWorkflow(lastExtractedText, lastUsedMode, lastCustomPrompt)
        }

        btnSuggestionCopy.setOnClickListener {
            performHaptic()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("AI Suggestion", tvSuggestionText.text.toString())
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show()
        }

        btnSuggestionDismiss.setOnClickListener {
            performHaptic()
            hideSuggestion()
        }
    }

    private fun triggerAIMode(mode: String, customPrompt: String = "") {
        performHaptic()
        hideEmojiPicker()
        hideSmartReply()
        if (::clipboardBanner.isInitialized) {
            clipboardBanner.visibility = View.GONE
        }
        val ic = currentInputConnection ?: return

        val selectedText = ic.getSelectedText(0)?.toString() ?: ""

        if (selectedText.isNotBlank()) {
            isPartialSelection = true
            lastExtractedText = selectedText
        } else {
            isPartialSelection = false
            val before = ic.getTextBeforeCursor(1000, 0)?.toString() ?: ""
            val after = ic.getTextAfterCursor(1000, 0)?.toString() ?: ""
            selectionLengthBefore = before.length
            selectionLengthAfter = after.length
            lastExtractedText = before + after
        }

        lastUsedMode = mode
        lastCustomPrompt = customPrompt
        resizeControlContainer.visibility = View.GONE

        if (lastExtractedText.isBlank() && mode != "custom") {
            Toast.makeText(this, getString(R.string.error_empty_selection), Toast.LENGTH_SHORT).show()
            return
        }

        executeAIWorkflow(lastExtractedText, mode, customPrompt)
    }

    private fun executeAIWorkflow(text: String, mode: String, customPrompt: String) {
        showLoading()

        serviceScope.launch {
            val result = aiService.executeAI(text, mode, customPrompt)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { suggestion ->
                        showSuggestion(suggestion)
                    },
                    onFailure = { error ->
                        showError(error.localizedMessage ?: "Unknown error occurred")
                    }
                )
            }
        }
    }

    private fun showLoading() {
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }
        suggestionContainer.visibility = View.VISIBLE
        loadingLayout.visibility = View.VISIBLE
        tvSuggestionText.visibility = View.GONE
        suggestionActions.visibility = View.GONE
        tvLoadingStatus.text = getString(R.string.status_generating)
    }

    private fun showSuggestion(suggestion: String) {
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }
        loadingLayout.visibility = View.GONE
        tvSuggestionText.visibility = View.VISIBLE
        suggestionActions.visibility = View.VISIBLE
        tvSuggestionText.text = suggestion
    }

    private fun showError(message: String) {
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }
        loadingLayout.visibility = View.GONE
        tvSuggestionText.visibility = View.VISIBLE
        suggestionActions.visibility = View.VISIBLE
        tvSuggestionText.text = "⚠️ $message"
    }

    private fun hideSuggestion() {
        suggestionContainer.visibility = View.GONE
        if (::wordSuggestionStrip.isInitialized && prefs.showSuggestionStrip && smartReplyContainer.visibility != View.VISIBLE) {
            wordSuggestionStrip.visibility = View.VISIBLE
        }
        checkAndShowClipboardBanner()
    }

    private fun applySuggestion(suggestion: String) {
        val ic = currentInputConnection ?: return
        if (isPartialSelection) {
            // Replace selected text
            ic.commitText(suggestion, 1)
        } else {
            // Replace surrounding text that was scanned
            ic.deleteSurroundingText(selectionLengthBefore, selectionLengthAfter)
            ic.commitText(suggestion, 1)
        }
    }

    private fun performHaptic(targetView: View? = null) {
        if (!prefs.hapticFeedbackEnabled) return
        try {
            val handled = targetView?.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING or HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            ) ?: false

            if (!handled) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(10)
                }
            }
        } catch (_: Exception) {}
    }

    private fun playKeySound(fx: Int) {
        try {
            audioManager?.playSoundEffect(fx)
        } catch (_: Exception) {}
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindInstantTouch(
        view: View,
        soundEffect: Int = AudioManager.FX_KEYPRESS_STANDARD,
        onDown: () -> Unit
    ) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    playKeySound(soundEffect)
                    performHaptic(v)
                    try {
                        onDown()
                    } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    true
                }
                else -> false
            }
        }
    }

    private fun safelyCommitText(text: String) {
        try {
            currentInputConnection?.commitText(text, 1)
        } catch (_: Exception) {}
    }

    private fun setShiftState(newShift: Boolean) {
        if (isSymbolMode) return
        isShifted = newShift
        for ((tv, key) in letterKeyViews) {
            tv.text = if (isShifted) key.uppercase() else key.lowercase()
        }
        shiftButtonView?.let { btn ->
            btn.text = if (isShifted) "▲" else "⇧"
            if (isShifted) {
                btn.setTextColor(getColor(R.color.kb_key_accent_text))
                btn.setBackgroundResource(R.drawable.bg_key_accent)
            } else {
                btn.setTextColor(getColor(R.color.kb_text_primary))
                btn.setBackgroundResource(R.drawable.bg_keyboard_key)
            }
        }
    }

    private fun handleBackspace() {
        try {
            val ic = currentInputConnection ?: return
            val selected = ic.getSelectedText(0)
            if (!selected.isNullOrEmpty()) {
                ic.commitText("", 1)
            } else {
                val before = ic.getTextBeforeCursor(2, 0)
                if (before != null && before.isNotEmpty()) {
                    val lastChar = before.last()
                    val charsToDelete = if (Character.isLowSurrogate(lastChar) && before.length >= 2 && Character.isHighSurrogate(before[before.length - 2])) {
                        2
                    } else {
                        1
                    }
                    ic.deleteSurroundingText(charsToDelete, 0)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                }
            }
            checkAutoCapitalize()
            updateSuggestions()
        } catch (_: Exception) {}
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindRepeatingBackspace(view: View) {
        var isHolding = false

        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) {
                isHolding = false
                v.isPressed = false
                repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                repeatRunnable = null
            }
        })

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isHolding = true
                    v.isPressed = true
                    playKeySound(AudioManager.FX_KEYPRESS_DELETE)
                    performHaptic(v)
                    handleBackspace()

                    repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                    repeatRunnable = object : Runnable {
                        override fun run() {
                            if (isHolding && v.isAttachedToWindow) {
                                playKeySound(AudioManager.FX_KEYPRESS_DELETE)
                                performHaptic(v)
                                handleBackspace()
                                repeatHandler.postDelayed(this, 50)
                            } else {
                                isHolding = false
                            }
                        }
                    }
                    repeatHandler.postDelayed(repeatRunnable!!, 350)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val x = event.x
                    val y = event.y
                    val slop = 60f
                    if (x < -slop || x > v.width + slop || y < -slop || y > v.height + slop) {
                        if (isHolding) {
                            isHolding = false
                            v.isPressed = false
                            repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                            repeatRunnable = null
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isHolding = false
                    v.isPressed = false
                    repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                    repeatRunnable = null
                    true
                }
                else -> false
            }
        }
    }

    // --- KEYBOARD RENDERING ---

    private fun renderKeyboardLayout() {
        row1.removeAllViews()
        row2.removeAllViews()
        row3.removeAllViews()
        row4.removeAllViews()
        letterKeyViews.clear()
        shiftButtonView = null

        val keysRow1: List<String>
        val keysRow2: List<String>
        val keysRow3: List<String>

        if (isSymbolMode) {
            keysRow1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            keysRow2 = listOf("@", "#", "$", "%", "&", "*", "-", "+", "(", ")")
            keysRow3 = listOf("!", "\"", "'", ":", ";", "/", "?", ",", ".")
        } else {
            keysRow1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            keysRow2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
            keysRow3 = listOf("z", "x", "c", "v", "b", "n", "m")
        }

        // Render Row 1
        for (k in keysRow1) {
            val keyLabel = if (isShifted && !isSymbolMode) k.uppercase() else k
            val keyBtn = createKeyButton(keyLabel) {
                val currentText = if (isShifted && !isSymbolMode) k.uppercase() else k
                safelyCommitText(currentText)
                if (isShifted && !isSymbolMode) {
                    setShiftState(false)
                }
                updateSuggestions()
            }
            if (!isSymbolMode) {
                letterKeyViews.add(keyBtn to k)
            }
            row1.addView(keyBtn)
        }

        // Render Row 2
        for (k in keysRow2) {
            val keyLabel = if (isShifted && !isSymbolMode) k.uppercase() else k
            val keyBtn = createKeyButton(keyLabel) {
                val currentText = if (isShifted && !isSymbolMode) k.uppercase() else k
                safelyCommitText(currentText)
                if (isShifted && !isSymbolMode) {
                    setShiftState(false)
                }
                updateSuggestions()
            }
            if (!isSymbolMode) {
                letterKeyViews.add(keyBtn to k)
            }
            row2.addView(keyBtn)
        }

        // Render Row 3: Shift + Keys + Backspace
        if (!isSymbolMode) {
            val shiftBtn = createSpecialKeyButton(if (isShifted) "▲" else "⇧", isAccent = isShifted) {
                setShiftState(!isShifted)
            }
            shiftButtonView = shiftBtn
            row3.addView(shiftBtn)
        }

        for (k in keysRow3) {
            val keyLabel = if (isShifted && !isSymbolMode) k.uppercase() else k
            val keyBtn = createKeyButton(keyLabel) {
                val currentText = if (isShifted && !isSymbolMode) k.uppercase() else k
                safelyCommitText(currentText)
                if (isShifted && !isSymbolMode) {
                    setShiftState(false)
                }
                updateSuggestions()
            }
            if (!isSymbolMode) {
                letterKeyViews.add(keyBtn to k)
            }
            row3.addView(keyBtn)
        }

        val backspaceBtn = createRepeatingBackspaceButton()
        row3.addView(backspaceBtn)

        // Render Row 4: [?123 / ABC] [😊 Emoji] [Space] [.] [Enter]
        val modeToggleBtn = createSpecialKeyButton(if (isSymbolMode) "ABC" else "?123", weight = 1.3f) {
            isSymbolMode = !isSymbolMode
            renderKeyboardLayout()
        }
        row4.addView(modeToggleBtn)

        val emojiKeyBtn = createSpecialKeyButton("😊", weight = 1.1f) {
            toggleEmojiPicker()
        }
        row4.addView(emojiKeyBtn)

        val spaceBtn = createSpecialKeyButton("Space", weight = 4.5f, soundEffect = AudioManager.FX_KEYPRESS_SPACEBAR) {
            handleSpacePress()
        }
        spaceBtn.setOnLongClickListener {
            showImePicker()
            true
        }
        row4.addView(spaceBtn)

        val dotBtn = createKeyButton(".", weight = 1.0f) {
            safelyCommitText(".")
            checkAutoCapitalize()
            updateSuggestions()
        }
        row4.addView(dotBtn)

        val enterBtn = createSpecialKeyButton("↵", weight = 1.4f, isAccent = true, soundEffect = AudioManager.FX_KEYPRESS_RETURN) {
            try {
                val ic = currentInputConnection
                if (ic != null) {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
                checkAutoCapitalize()
                updateSuggestions()
            } catch (_: Exception) {}
        }
        row4.addView(enterBtn)
    }

    private fun showImePicker() {
        performHaptic()
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        } catch (_: Exception) {}
    }

    // --- EMOJI PICKER IMPLEMENTATION ---

    private fun setupEmojiPicker() {
        // Grid setup: 7 columns of emojis like Gboard
        rvEmojiGrid.layoutManager = GridLayoutManager(this, 7)
        emojiAdapter = EmojiAdapter(emptyList()) { emoji ->
            performHaptic()
            currentInputConnection?.commitText(emoji, 1)
            prefs.addRecentEmoji(emoji)
            if (selectedEmojiCategoryId == "recent") {
                loadEmojiCategory("recent")
            }
        }
        rvEmojiGrid.adapter = emojiAdapter

        btnEmojiToAbc.setOnClickListener {
            performHaptic()
            hideEmojiPicker()
        }

        btnEmojiSpace.setOnClickListener {
            performHaptic()
            playKeySound(AudioManager.FX_KEYPRESS_SPACEBAR)
            currentInputConnection?.commitText(" ", 1)
        }

        bindRepeatingBackspace(btnEmojiBackspace)

        btnEmojiEnter.setOnClickListener {
            performHaptic()
            playKeySound(AudioManager.FX_KEYPRESS_RETURN)
            val ic = currentInputConnection
            if (ic != null) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            }
        }

        renderEmojiCategoryTabs()
        loadEmojiCategory("recent")
    }

    private fun renderEmojiCategoryTabs() {
        emojiCategoryTabs.removeAllViews()

        // 1. Recent category tab
        addCategoryTab("recent", "🕒")

        // 2. All standard categories from EmojiData
        for (cat in EmojiData.categories) {
            addCategoryTab(cat.id, cat.icon)
        }
    }

    private fun addCategoryTab(id: String, icon: String) {
        val tab = TextView(this).apply {
            text = icon
            textSize = 18f
            gravity = Gravity.CENTER
            val pad = (8 * resources.displayMetrics.density).roundToInt()
            setPadding(pad, 0, pad, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            val isSelected = (id == selectedEmojiCategoryId)
            setBackgroundResource(if (isSelected) R.drawable.bg_ai_chip else 0)

            setOnClickListener {
                performHaptic()
                selectedEmojiCategoryId = id
                renderEmojiCategoryTabs()
                loadEmojiCategory(id)
            }
        }
        emojiCategoryTabs.addView(tab)
    }

    private fun loadEmojiCategory(id: String) {
        val emojis = if (id == "recent") {
            val list = prefs.recentEmojis.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (list.isEmpty()) {
                EmojiData.categories.firstOrNull()?.emojis ?: emptyList()
            } else {
                list
            }
        } else {
            EmojiData.categories.firstOrNull { it.id == id }?.emojis ?: emptyList()
        }
        emojiAdapter.updateEmojis(emojis)
        rvEmojiGrid.scrollToPosition(0)
    }

    private fun toggleEmojiPicker() {
        if (isEmojiMode) {
            hideEmojiPicker()
        } else {
            showEmojiPicker()
        }
    }

    private fun showEmojiPicker() {
        isEmojiMode = true
        hideSuggestion()
        hideSmartReply()
        if (::clipboardBanner.isInitialized) {
            clipboardBanner.visibility = View.GONE
        }
        customPromptContainer.visibility = View.GONE
        resizeControlContainer.visibility = View.GONE
        if (::wordSuggestionStrip.isInitialized) {
            wordSuggestionStrip.visibility = View.GONE
        }
        keysContainer.visibility = View.GONE
        emojiContainer.visibility = View.VISIBLE
        loadEmojiCategory(selectedEmojiCategoryId)
    }

    private fun hideEmojiPicker() {
        if (!isEmojiMode && emojiContainer.visibility != View.VISIBLE) return
        isEmojiMode = false
        emojiContainer.visibility = View.GONE
        keysContainer.visibility = View.VISIBLE
        if (::wordSuggestionStrip.isInitialized && prefs.showSuggestionStrip) {
            wordSuggestionStrip.visibility = View.VISIBLE
        }
        checkAndShowClipboardBanner()
    }

    private fun setupResizeControls() {
        btnModeResize.setOnClickListener {
            performHaptic()
            hideEmojiPicker()
            hideSmartReply()
            if (::clipboardBanner.isInitialized) {
                clipboardBanner.visibility = View.GONE
            }
            if (resizeControlContainer.visibility == View.VISIBLE) {
                resizeControlContainer.visibility = View.GONE
            } else {
                customPromptContainer.visibility = View.GONE
                hideSuggestion()
                resizeControlContainer.visibility = View.VISIBLE
                updateResizeUi(prefs.keyboardHeightScale)
            }
        }

        btnResizeDone.setOnClickListener {
            performHaptic()
            resizeControlContainer.visibility = View.GONE
        }

        btnResizeReset.setOnClickListener {
            performHaptic()
            setKeyboardScale(PreferencesManager.DEFAULT_HEIGHT_SCALE)
        }

        btnResizeMinus.setOnClickListener {
            performHaptic()
            val newScale = (prefs.keyboardHeightScale - 0.05f).coerceIn(
                PreferencesManager.MIN_HEIGHT_SCALE,
                PreferencesManager.MAX_HEIGHT_SCALE
            )
            setKeyboardScale(newScale)
        }

        btnResizePlus.setOnClickListener {
            performHaptic()
            val newScale = (prefs.keyboardHeightScale + 0.05f).coerceIn(
                PreferencesManager.MIN_HEIGHT_SCALE,
                PreferencesManager.MAX_HEIGHT_SCALE
            )
            setKeyboardScale(newScale)
        }

        btnPresetSmall.setOnClickListener {
            performHaptic()
            setKeyboardScale(PreferencesManager.SCALE_SMALL)
        }

        btnPresetNormal.setOnClickListener {
            performHaptic()
            setKeyboardScale(PreferencesManager.SCALE_NORMAL)
        }

        btnPresetTall.setOnClickListener {
            performHaptic()
            setKeyboardScale(PreferencesManager.SCALE_TALL)
        }

        btnPresetMax.setOnClickListener {
            performHaptic()
            setKeyboardScale(PreferencesManager.SCALE_MAX)
        }

        setupDragHandle()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDragHandle() {
        var startRawY = 0f
        var startScale = 1.0f

        dragHandleBar.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawY = event.rawY
                    startScale = prefs.keyboardHeightScale
                    v.isPressed = true
                    performHaptic()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaY = startRawY - event.rawY
                    val sensitivity = 250f * resources.displayMetrics.density
                    val newScale = (startScale + (deltaY / sensitivity)).coerceIn(
                        PreferencesManager.MIN_HEIGHT_SCALE,
                        PreferencesManager.MAX_HEIGHT_SCALE
                    )
                    applyKeyboardScale(newScale, updateViews = false)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    val finalScale = (tvResizePercent.tag as? Float) ?: prefs.keyboardHeightScale
                    prefs.keyboardHeightScale = finalScale
                    applyKeyboardScale(finalScale, updateViews = true)
                    performHaptic()
                    true
                }
                else -> false
            }
        }
    }

    private fun setKeyboardScale(scale: Float) {
        prefs.keyboardHeightScale = scale
        applyKeyboardScale(scale, updateViews = true)
    }

    private fun applyKeyboardScale(scale: Float, updateViews: Boolean = true) {
        val clamped = scale.coerceIn(
            PreferencesManager.MIN_HEIGHT_SCALE,
            PreferencesManager.MAX_HEIGHT_SCALE
        )
        val rowHeightPx = (44f * clamped * resources.displayMetrics.density).roundToInt()
        listOf(row1, row2, row3, row4).forEach { row ->
            val lp = row.layoutParams
            if (lp != null) {
                lp.height = rowHeightPx
                row.layoutParams = lp
            }
        }
        if (::rvEmojiGrid.isInitialized) {
            val emojiGridLp = rvEmojiGrid.layoutParams
            if (emojiGridLp != null) {
                emojiGridLp.height = (rowHeightPx * 3)
                rvEmojiGrid.layoutParams = emojiGridLp
            }
        }
        updateResizeUi(clamped)
        if (updateViews) {
            renderKeyboardLayout()
        }
    }

    private fun updateResizeUi(scale: Float) {
        val percent = (scale * 100).roundToInt()
        tvResizePercent.text = "$percent%"
        tvResizePercent.tag = scale

        val isSmall = abs(scale - PreferencesManager.SCALE_SMALL) < 0.03f
        val isNormal = abs(scale - PreferencesManager.SCALE_NORMAL) < 0.03f
        val isTall = abs(scale - PreferencesManager.SCALE_TALL) < 0.03f
        val isMax = abs(scale - PreferencesManager.SCALE_MAX) < 0.03f

        btnPresetSmall.setTextColor(getColor(if (isSmall) R.color.kb_key_accent else R.color.kb_text_secondary))
        btnPresetNormal.setTextColor(getColor(if (isNormal) R.color.kb_key_accent else R.color.kb_text_secondary))
        btnPresetTall.setTextColor(getColor(if (isTall) R.color.kb_key_accent else R.color.kb_text_secondary))
        btnPresetMax.setTextColor(getColor(if (isMax) R.color.kb_key_accent else R.color.kb_text_secondary))
    }

    private fun createKeyButton(
        label: String,
        weight: Float = 1.0f,
        soundEffect: Int = AudioManager.FX_KEYPRESS_STANDARD,
        onClick: () -> Unit
    ): TextView {
        val scale = prefs.keyboardHeightScale
        val calculatedTextSize = 17f * (0.65f + 0.35f * scale)
        val tv = TextView(this).apply {
            text = label
            textSize = calculatedTextSize
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.kb_text_primary))
            setBackgroundResource(R.drawable.bg_keyboard_key)
            isClickable = true
            isFocusable = false
            isFocusableInTouchMode = false
            stateListAnimator = null
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(2, 2, 2, 2)
            }
        }
        bindInstantTouch(tv, soundEffect, onClick)
        return tv
    }

    private fun createSpecialKeyButton(
        label: String,
        weight: Float = 1.3f,
        isAccent: Boolean = false,
        soundEffect: Int = AudioManager.FX_KEYPRESS_STANDARD,
        onClick: () -> Unit
    ): TextView {
        val scale = prefs.keyboardHeightScale
        val calculatedTextSize = 14f * (0.65f + 0.35f * scale)
        val tv = TextView(this).apply {
            text = label
            textSize = calculatedTextSize
            gravity = Gravity.CENTER
            if (isAccent) {
                setTextColor(getColor(R.color.kb_key_accent_text))
                setBackgroundResource(R.drawable.bg_key_accent)
            } else {
                setTextColor(getColor(R.color.kb_text_primary))
                setBackgroundResource(R.drawable.bg_keyboard_key)
            }
            isClickable = true
            isFocusable = false
            isFocusableInTouchMode = false
            stateListAnimator = null
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(2, 2, 2, 2)
            }
        }
        bindInstantTouch(tv, soundEffect, onClick)
        return tv
    }

    private fun createRepeatingBackspaceButton(): View {
        val scale = prefs.keyboardHeightScale
        val calculatedTextSize = 14f * (0.65f + 0.35f * scale)
        val tv = TextView(this).apply {
            text = "⌫"
            textSize = calculatedTextSize
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.kb_text_primary))
            setBackgroundResource(R.drawable.bg_keyboard_key)
            isClickable = true
            isFocusable = false
            isFocusableInTouchMode = false
            stateListAnimator = null
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f).apply {
                setMargins(2, 2, 2, 2)
            }
        }
        bindRepeatingBackspace(tv)
        return tv
    }

    // --- CORRECTIONS & SUGGESTIONS ---

    private fun setupSuggestionStripListeners() {
        tvSuggestion1.setOnClickListener {
            val text = tvSuggestion1.text.toString()
            if (text.isNotEmpty()) {
                performHaptic(tvSuggestion1)
                selectSuggestion(text)
            }
        }
        tvSuggestion2.setOnClickListener {
            val text = tvSuggestion2.text.toString()
            if (text.isNotEmpty()) {
                performHaptic(tvSuggestion2)
                selectSuggestion(text)
            }
        }
        tvSuggestion3.setOnClickListener {
            val text = tvSuggestion3.text.toString()
            if (text.isNotEmpty()) {
                performHaptic(tvSuggestion3)
                selectSuggestion(text)
            }
        }
    }

    private fun selectSuggestion(chosen: String) {
        if (chosen.isBlank()) return
        try {
            val ic = currentInputConnection ?: return
            if (isCurrentSuggestionCompletion && currentSuggestionPrefix.isNotEmpty()) {
                ic.deleteSurroundingText(currentSuggestionPrefix.length, 0)
            }
            ic.commitText("$chosen ", 1)
            currentSuggestionPrefix = ""
            isCurrentSuggestionCompletion = false
            checkAutoCapitalize()
            updateSuggestions()
        } catch (_: Exception) {}
    }

    private fun handleSpacePress() {
        try {
            val ic = currentInputConnection ?: return
            val currentWord = getCurrentWordBeforeCursor()
            if (prefs.autoCorrection && currentWord.isNotEmpty()) {
                val correction = DictionaryHelper.getAutoCorrection(currentWord)
                if (correction != null && correction != currentWord) {
                    ic.deleteSurroundingText(currentWord.length, 0)
                    ic.commitText("$correction ", 1)
                    checkAutoCapitalize()
                    updateSuggestions()
                    return
                }
            }
            ic.commitText(" ", 1)
            checkAutoCapitalize()
            updateSuggestions()
        } catch (_: Exception) {}
    }

    private fun getCurrentWordBeforeCursor(): String {
        try {
            val ic = currentInputConnection ?: return ""
            val text = ic.getTextBeforeCursor(50, 0)?.toString() ?: return ""
            val lastSpaceIndex = text.lastIndexOfAny(charArrayOf(' ', '\n', '\t'))
            val word = if (lastSpaceIndex >= 0) text.substring(lastSpaceIndex + 1) else text
            return word.filter { it.isLetter() || it == '\'' }
        } catch (_: Exception) {
            return ""
        }
    }

    private fun getPreviousWordBeforeCursor(): String {
        try {
            val ic = currentInputConnection ?: return ""
            val text = ic.getTextBeforeCursor(50, 0)?.toString()?.trimEnd() ?: return ""
            val lastSpaceIndex = text.lastIndexOfAny(charArrayOf(' ', '\n', '\t'))
            val word = if (lastSpaceIndex >= 0) text.substring(lastSpaceIndex + 1) else text
            return word.filter { it.isLetter() || it == '\'' }
        } catch (_: Exception) {
            return ""
        }
    }

    private fun checkAutoCapitalize() {
        if (!prefs.autoCapitalization || isSymbolMode) return
        try {
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(20, 0)?.toString() ?: ""
            val shouldShift = before.isEmpty() || before.matches(Regex(".*[.!?]\\s+$")) || before.endsWith("\n")
            if (isShifted != shouldShift) {
                setShiftState(shouldShift)
            }
        } catch (_: Exception) {}
    }

    private fun populateSuggestionStrip(words: List<String>) {
        if (!::wordSuggestionStrip.isInitialized) return
        when (words.size) {
            0 -> clearSuggestionStrip()
            1 -> {
                tvSuggestion1.text = ""
                tvSuggestion2.text = words[0]
                tvSuggestion3.text = ""
            }
            2 -> {
                tvSuggestion1.text = words[0]
                tvSuggestion2.text = words[1]
                tvSuggestion3.text = ""
            }
            else -> {
                tvSuggestion1.text = words[0]
                tvSuggestion2.text = words[1]
                tvSuggestion3.text = words[2]
            }
        }
    }

    private fun clearSuggestionStrip() {
        if (!::tvSuggestion1.isInitialized) return
        tvSuggestion1.text = ""
        tvSuggestion2.text = ""
        tvSuggestion3.text = ""
    }

    private fun updateSuggestions() {
        if (!::wordSuggestionStrip.isInitialized) return
        if (!prefs.showSuggestionStrip) {
            wordSuggestionStrip.visibility = View.GONE
            return
        }
        wordSuggestionStrip.visibility = View.VISIBLE

        try {
            val ic = currentInputConnection
            if (ic == null) {
                clearSuggestionStrip()
                return
            }

            val textBefore = ic.getTextBeforeCursor(60, 0)?.toString() ?: ""
            if (textBefore.endsWith(" ") || textBefore.endsWith("\n") || textBefore.isEmpty()) {
                if (prefs.nextWordSuggestions) {
                    val prevWord = getPreviousWordBeforeCursor()
                    val nextWords = DictionaryHelper.getNextWordSuggestions(prevWord)
                    isCurrentSuggestionCompletion = false
                    currentSuggestionPrefix = ""
                    populateSuggestionStrip(nextWords)
                } else {
                    clearSuggestionStrip()
                }
            } else {
                val currentWord = getCurrentWordBeforeCursor()
                if (prefs.showWordSuggestions && currentWord.isNotEmpty()) {
                    isCurrentSuggestionCompletion = true
                    currentSuggestionPrefix = currentWord
                    val suggestions = DictionaryHelper.getWordSuggestions(currentWord, prefs.blockOffensiveWords)
                    populateSuggestionStrip(suggestions)
                } else {
                    clearSuggestionStrip()
                }
            }
        } catch (_: Exception) {
            clearSuggestionStrip()
        }
    }
}
