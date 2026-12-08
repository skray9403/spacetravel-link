package com.skray9403.spacetravellink

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.skray9403.spacetravellink.ui.SpaceTravelApp
import com.skray9403.spacetravellink.ui.theme.SpaceTravelTheme

data class IncomingEqHook(
    val apoText: String,
    val autoApply: Boolean = false,
)

class MainActivity : ComponentActivity() {
    private var pendingEqHook by mutableStateOf<IncomingEqHook?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingEqHook = extractEqHook(intent)
        setContent {
            SpaceTravelTheme {
                SpaceTravelApp(
                    pendingEqHook = pendingEqHook,
                    onEqHookConsumed = { pendingEqHook = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractEqHook(intent)?.let { pendingEqHook = it }
    }

    private fun extractEqHook(intent: Intent?): IncomingEqHook? {
        if (intent == null) return null
        val uri = intent.data
        if (uri != null && uri.scheme == "spacetravellink" && uri.host == "import-eq") {
            val apo = uri.getQueryParameter("apo") ?: intent.getStringExtra(Intent.EXTRA_TEXT)
            val apply = uri.getBooleanQueryParameter("apply", false) ||
                intent.getBooleanExtra("auto_apply", false)
            if (!apo.isNullOrBlank()) return IncomingEqHook(apo, apply)
        }
        if (intent.action == Intent.ACTION_SEND) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) return IncomingEqHook(shared, autoApply = false)
        }
        return null
    }
}
