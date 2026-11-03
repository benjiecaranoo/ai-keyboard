package com.customai.keyboard.ui

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import com.customai.keyboard.service.FloatingBubbleService

class ProcessTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim() ?: ""

        if (selectedText.isNotBlank()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Enable 'Display over other apps' to use Smart AI Reply", Toast.LENGTH_LONG).show()
            } else {
                val serviceIntent = Intent(this, FloatingBubbleService::class.java).apply {
                    putExtra(FloatingBubbleService.EXTRA_TARGET_TEXT, selectedText)
                }
                startService(serviceIntent)
            }
        }

        finish()
    }
}
