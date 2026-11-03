package com.customai.keyboard.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.customai.keyboard.R
import com.customai.keyboard.ai.AIService
import com.customai.keyboard.data.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingBubbleService : Service() {

    companion object {
        const val EXTRA_TARGET_TEXT = "extra_target_text"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PreferencesManager
    private lateinit var aiService: AIService

    private var floatingRoot: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private lateinit var bubbleIconContainer: LinearLayout
    private lateinit var bubbleIcon: FrameLayout
    private lateinit var viewBubbleBadge: View
    private lateinit var btnBubbleQuickReply: TextView

    private lateinit var bubblePopupCard: LinearLayout
    private lateinit var tvBubbleTargetMessage: TextView
    private lateinit var bubbleLoadingLayout: LinearLayout
    private lateinit var bubbleReplyOptionsContainer: LinearLayout
    private lateinit var btnBubblePaste: TextView
    private lateinit var btnBubbleRefresh: TextView
    private lateinit var btnBubbleClose: TextView

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    private var lastCopiedText: String = ""
    private var isPopupExpanded: Boolean = false
    private var savedBubbleX: Int = 0
    private var savedBubbleY: Int = 0

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        readClipboardAndApply(forceGenerate = false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesManager(this)
        aiService = AIService(prefs)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        initFloatingBubble()

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
        checkClipboardContent()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val incomingText = intent?.getStringExtra(EXTRA_TARGET_TEXT)?.trim()
        if (!incomingText.isNullOrBlank()) {
            lastCopiedText = incomingText
            if (isPopupExpanded) {
                val preview = if (incomingText.length > 70) incomingText.take(70) + "…" else incomingText
                tvBubbleTargetMessage.text = "Message: \"$preview\""
                generateReplies(incomingText)
            } else {
                openReplyDialog()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.removePrimaryClipChangedListener(clipListener)
        serviceScope.cancel()

        floatingRoot?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        floatingRoot = null
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun initFloatingBubble() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val displayMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(displayMetrics)
            x = displayMetrics.widthPixels - dpToPx(65)
            y = displayMetrics.heightPixels / 3
        }

        val themedContext = android.view.ContextThemeWrapper(this, R.style.Theme_CustomAIKeyboard)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.layout_floating_bubble, null)
        floatingRoot = view

        bubbleIconContainer = view.findViewById(R.id.bubbleIconContainer)
        bubbleIcon = view.findViewById(R.id.bubbleIcon)
        viewBubbleBadge = view.findViewById(R.id.viewBubbleBadge)
        btnBubbleQuickReply = view.findViewById(R.id.btnBubbleQuickReply)

        bubblePopupCard = view.findViewById(R.id.bubblePopupCard)
        tvBubbleTargetMessage = view.findViewById(R.id.tvBubbleTargetMessage)
        bubbleLoadingLayout = view.findViewById(R.id.bubbleLoadingLayout)
        bubbleReplyOptionsContainer = view.findViewById(R.id.bubbleReplyOptionsContainer)
        btnBubblePaste = view.findViewById(R.id.btnBubblePaste)
        btnBubbleRefresh = view.findViewById(R.id.btnBubbleRefresh)
        btnBubbleClose = view.findViewById(R.id.btnBubbleClose)

        setupDragAndClick(bubbleIcon)

        btnBubbleQuickReply.setOnClickListener {
            openReplyDialog()
        }

        btnBubbleClose.setOnClickListener {
            collapsePopup()
        }

        btnBubblePaste.setOnClickListener {
            readClipboardAndApply(forceGenerate = true)
        }

        btnBubbleRefresh.setOnClickListener {
            readClipboardAndApply(forceGenerate = true)
        }

        tvBubbleTargetMessage.setOnClickListener {
            readClipboardAndApply(forceGenerate = true)
        }

        try {
            windowManager.addView(view, bubbleParams)
        } catch (e: Exception) {
            Toast.makeText(this, "Overlay permission required for Floating Assistant", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDragAndClick(targetView: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var touchStartTime = 0L

        targetView.setOnTouchListener { _, event ->
            val params = bubbleParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    touchStartTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    floatingRoot?.let { windowManager.updateViewLayout(it, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val diffX = abs(event.rawX - initialTouchX)
                    val diffY = abs(event.rawY - initialTouchY)
                    val duration = System.currentTimeMillis() - touchStartTime

                    if (diffX < 15 && diffY < 15 && duration < 250) {
                        // Click detected!
                        togglePopup()
                    } else {
                        // Snap to nearest screen edge (left or right)
                        val displayMetrics = DisplayMetrics()
                        @Suppress("DEPRECATION")
                        windowManager.defaultDisplay.getMetrics(displayMetrics)
                        val screenWidth = displayMetrics.widthPixels
                        val middle = screenWidth / 2
                        params.x = if (params.x + dpToPx(26) < middle) dpToPx(10) else screenWidth - dpToPx(65)
                        floatingRoot?.let { windowManager.updateViewLayout(it, params) }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun checkClipboardContent() {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = clipboard?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val clipText = clip.getItemAt(0)?.text?.toString()?.trim() ?: ""
                if (isValidChatMessage(clipText)) {
                    lastCopiedText = clipText
                    if (isPopupExpanded) {
                        val preview = if (clipText.length > 70) clipText.take(70) + "…" else clipText
                        tvBubbleTargetMessage.text = "Copied: \"$preview\""
                        generateReplies(clipText)
                    } else {
                        viewBubbleBadge.visibility = View.VISIBLE
                        btnBubbleQuickReply.visibility = View.VISIBLE
                    }
                    return
                }
            }
        } catch (_: Exception) {}

        if (!isPopupExpanded) {
            viewBubbleBadge.visibility = View.GONE
            btnBubbleQuickReply.visibility = View.GONE
        }
    }

    private fun readClipboardAndApply(forceGenerate: Boolean = false) {
        val params = bubbleParams ?: return

        // Temporarily or permanently grant focus to overlay so Android 10+ permits clipboard access
        if (isPopupExpanded) {
            params.flags = (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()) or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            floatingRoot?.let {
                windowManager.updateViewLayout(it, params)
                it.isFocusable = true
                it.isFocusableInTouchMode = true
                it.requestFocus()
            }
        }

        floatingRoot?.postDelayed({
            try {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = clipboard?.primaryClip
                val clipText = if (clip != null && clip.itemCount > 0) {
                    clip.getItemAt(0)?.text?.toString()?.trim() ?: ""
                } else ""

                if (clipText.isNotBlank() && isValidChatMessage(clipText)) {
                    lastCopiedText = clipText
                    if (isPopupExpanded) {
                        val preview = if (clipText.length > 70) clipText.take(70) + "…" else clipText
                        tvBubbleTargetMessage.text = "Copied: \"$preview\""
                        generateReplies(clipText)
                    } else {
                        viewBubbleBadge.visibility = View.VISIBLE
                        btnBubbleQuickReply.visibility = View.VISIBLE
                    }
                } else {
                    if (forceGenerate && lastCopiedText.isNotBlank() && isPopupExpanded) {
                        val preview = if (lastCopiedText.length > 70) lastCopiedText.take(70) + "…" else lastCopiedText
                        tvBubbleTargetMessage.text = "Message: \"$preview\""
                        generateReplies(lastCopiedText)
                    } else if (isPopupExpanded && lastCopiedText.isBlank()) {
                        tvBubbleTargetMessage.text = "Tap [📋 Paste] or copy a message in chat"
                        bubbleReplyOptionsContainer.removeAllViews()
                        bubbleLoadingLayout.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                if (forceGenerate && lastCopiedText.isNotBlank() && isPopupExpanded) {
                    generateReplies(lastCopiedText)
                }
            }
        }, 80)
    }

    private fun togglePopup() {
        if (isPopupExpanded) {
            collapsePopup()
        } else {
            openReplyDialog()
        }
    }

    private fun openReplyDialog() {
        val params = bubbleParams ?: return
        savedBubbleX = params.x
        savedBubbleY = params.y

        val displayMetrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(displayMetrics)
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        // Dynamic width: fills most of the screen nicely (max 340dp)
        val cardWidth = (screenWidth - dpToPx(32)).coerceAtMost(dpToPx(340))
        bubblePopupCard.layoutParams = FrameLayout.LayoutParams(cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT)

        // Center card horizontally on screen so it is NEVER cut off
        params.x = (screenWidth - cardWidth) / 2
        params.y = (savedBubbleY - dpToPx(40)).coerceIn(dpToPx(60), (screenHeight - dpToPx(450)).coerceAtLeast(dpToPx(80)))

        // CRITICAL FOR ANDROID 10+ CLIPBOARD: Remove FLAG_NOT_FOCUSABLE and add FLAG_NOT_TOUCH_MODAL
        params.flags = (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()) or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        isPopupExpanded = true
        bubblePopupCard.visibility = View.VISIBLE
        bubbleIconContainer.visibility = View.GONE
        floatingRoot?.let {
            windowManager.updateViewLayout(it, params)
            it.isFocusable = true
            it.isFocusableInTouchMode = true
            it.requestFocus()
        }

        // Always check clipboard on open
        readClipboardAndApply(forceGenerate = true)
    }

    private fun collapsePopup() {
        val params = bubbleParams ?: return
        isPopupExpanded = false
        bubblePopupCard.visibility = View.GONE
        bubbleIconContainer.visibility = View.VISIBLE

        params.x = savedBubbleX
        params.y = savedBubbleY
        // Restore FLAG_NOT_FOCUSABLE when collapsed so background app touches work effortlessly
        params.flags = (params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) and
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL.inv()
        floatingRoot?.let { windowManager.updateViewLayout(it, params) }
    }

    private fun generateReplies(message: String) {
        bubbleLoadingLayout.visibility = View.VISIBLE
        bubbleReplyOptionsContainer.removeAllViews()

        serviceScope.launch {
            val result = aiService.generateReplySuggestions(message)
            withContext(Dispatchers.Main) {
                bubbleLoadingLayout.visibility = View.GONE
                result.fold(
                    onSuccess = { replies ->
                        renderReplies(replies)
                    },
                    onFailure = { error ->
                        Toast.makeText(this@FloatingBubbleService, "AI Error: ${error.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    private fun renderReplies(replies: List<String>) {
        bubbleReplyOptionsContainer.removeAllViews()
        val labels = listOf("👍 Yes / Agree", "❓ Ask / Question", "👌 Short / Noted")

        replies.forEachIndexed { index, replyText ->
            val label = if (index < labels.size) labels[index] else "💬 Option ${index + 1}"
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = getDrawable(R.drawable.bg_suggestion_card)
                setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, dpToPx(4), 0, dpToPx(4))
                }

                val tvBadge = TextView(context).apply {
                    text = label
                    textSize = 10f
                    setTextColor(getColor(R.color.kb_key_accent))
                    typeface = Typeface.DEFAULT_BOLD
                }
                addView(tvBadge)

                val tvContent = TextView(context).apply {
                    text = replyText
                    textSize = 12f
                    setTextColor(getColor(R.color.kb_text_primary))
                    setPadding(0, dpToPx(2), 0, 0)
                }
                addView(tvContent)

                setOnClickListener {
                    // Copy selected reply to clipboard so user can paste it immediately
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("AI Reply", replyText))
                    lastCopiedText = "" // Reset target message so next copy in chat triggers fresh reply!
                    Toast.makeText(context, "Copied reply! Paste in your chat 📋", Toast.LENGTH_LONG).show()
                    collapsePopup()
                }
            }
            bubbleReplyOptionsContainer.addView(card)
        }
    }

    private fun isValidChatMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 2 || trimmed.length > 2500) return false
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return false
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.contains("\"")) return false
        if (trimmed.startsWith("<") && trimmed.endsWith(">")) return false
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return false
        if (trimmed.contains("\"error\":") || trimmed.contains("Exception in thread") ||
            trimmed.contains("at com.android.") || trimmed.contains("Traceback (most recent call last)")
        ) return false
        return true
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()
}
