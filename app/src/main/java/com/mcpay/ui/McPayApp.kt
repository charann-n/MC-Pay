package com.mcpay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.mcpay.McPayApplication
import com.mcpay.ui.navigation.McPayNavGraph
import com.mcpay.ui.navigation.Routes
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirLavender
import kotlinx.coroutines.flow.StateFlow

/**
 * The root composable for the whole app.
 * Determines start destination (Setup vs Home) based on whether first-run setup is completed.
 * Listens for payment result events to navigate directly to ResultScreen.
 */
@Composable
fun McPayApp(
    incomingTxIdFlow: StateFlow<Long?>? = null,
    onTxNavigated: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as McPayApplication
    val settingsRepository = app.settingsRepository
    val paymentSessionManager = app.paymentSessionManager

    val settingsState by settingsRepository.settingsFlow.collectAsStateWithLifecycle(initialValue = null)

    val currentSettings = settingsState
    if (currentSettings == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NoirBg),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = NoirLavender)
        }
        return
    }

    val startDestination = if (currentSettings.isSetupCompleted) {
        Routes.HOME
    } else {
        Routes.SETUP
    }

    val navController = rememberNavController()

    // Navigate to ResultScreen when active payment completes in foreground
    LaunchedEffect(paymentSessionManager) {
        paymentSessionManager.activeResultEvent.collect { transactionId ->
            navController.navigate(Routes.resultRoute(transactionId))
        }
    }

    // Navigate to ResultScreen if opened from a notification
    val incomingTxId by (incomingTxIdFlow ?: kotlinx.coroutines.flow.MutableStateFlow(null))
        .collectAsStateWithLifecycle()
    LaunchedEffect(incomingTxId) {
        val txId = incomingTxId
        if (txId != null && txId > 0) {
            navController.navigate(Routes.resultRoute(txId))
            onTxNavigated()
        }
    }

    McPayNavGraph(
        navController = navController,
        settingsRepository = settingsRepository,
        startDestination = startDestination,
    )
}
