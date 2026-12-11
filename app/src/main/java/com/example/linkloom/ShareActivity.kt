package com.example.linkloom

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.example.linkloom.ui.screens.SaveDraftScreen
import com.example.linkloom.ui.theme.LinkLoomTheme

/**
 * 系统分享入口。从抖音 / B站 / 微信点「分享」选 LinkLoom 就会落到这里，
 * 解析完成后给用户看一眼预览，确认即入库。
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val shared = extractSharedText(intent)
        val repository = (application as LinkLoomApplication).repository

        setContent {
            LinkLoomTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (shared.isNullOrBlank()) {
                        // 没拿到文本就没什么可做的，直接退出
                        LaunchedEffect(Unit) { finish() }
                    } else {
                        SaveDraftScreen(
                            initialText = shared,
                            repository = repository,
                            onDismiss = { finish() },
                            onSaved = { finish() },
                            headerTitle = "收进 LinkLoom",
                        )
                    }
                }
            }
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent == null) return null

        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
            if (text.isNotBlank()) return text
        }
        intent.getStringExtra(Intent.EXTRA_SUBJECT)?.let { subject ->
            if (subject.isNotBlank()) return subject
        }
        intent.clipData?.takeIf { it.itemCount > 0 }?.let { clip ->
            clip.getItemAt(0).coerceToText(this)?.toString()?.let { text ->
                if (text.isNotBlank()) return text
            }
        }
        return null
    }
}
