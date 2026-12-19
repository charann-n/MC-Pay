package com.mcpay

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.mcpay.telephony.NotificationGuide
import com.mcpay.ui.McPayApp
import com.mcpay.ui.noir.NoirTheme
import com.mcpay.util.UpiClipboardHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single activity for the entire MC'pay app.
 * All screens are handled by Jetpack Compose + Navigation.
 */
class MainActivity : ComponentActivity() {

    private val _incomingTxId = MutableStateFlow<Long?>(null)
    val incomingTxId: StateFlow<Long?> = _incomingTxId.asStateFlow()

    private var pendingCallPermissionsCallback: ((Map<String, Boolean>) -> Unit)? = null
    private val callPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val callback = pendingCallPermissionsCallback
        pendingCallPermissionsCallback = null
        callback?.invoke(results)
    }

    fun requestCallPermissions(
        permissions: Array<String>,
        onResult: (Map<String, Boolean>) -> Unit,
    ) {
        pendingCallPermissionsCallback = onResult
        callPermissionsLauncher.launch(permissions)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            NoirTheme {
                McPayApp(incomingTxIdFlow = incomingTxId, onTxNavigated = { clearIncomingTxId() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val txId = intent.getLongExtra(NotificationGuide.EXTRA_TX_ID, -1L)
        if (txId != -1L) {
            _incomingTxId.value = txId
        }
    }

    private fun clearIncomingTxId() {
        _incomingTxId.value = null
    }

    override fun onResume() {
        super.onResume()
        UpiClipboardHelper.clearIfUpiClip(this)
        val app = application as? McPayApplication
        app?.volumeController?.restoreIfSavedVolumeExists(windowSeconds = 5)
        app?.paymentSessionManager?.onAppResume()
    }
}
