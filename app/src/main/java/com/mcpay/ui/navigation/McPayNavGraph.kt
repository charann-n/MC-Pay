package com.mcpay.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mcpay.data.SettingsRepository
import com.mcpay.data.UserSettings
import com.mcpay.domain.PayeeTarget
import com.mcpay.ui.noir.screens.NoirAboutScreen
import com.mcpay.ui.noir.screens.NoirAmountScreen
import com.mcpay.ui.noir.screens.NoirHistoryScreen
import com.mcpay.ui.noir.screens.NoirHomeScreen
import com.mcpay.ui.noir.screens.NoirPaymentDetailScreen
import com.mcpay.ui.noir.screens.NoirPersonHistoryScreen
import com.mcpay.ui.noir.screens.NoirResultScreen
import com.mcpay.ui.noir.screens.NoirSettingsScreen
import com.mcpay.ui.noir.screens.NoirSetupScreen
import com.mcpay.ui.noir.screens.NoirToNumberScreen

/**
 * Sets up all app screens and their transitions.
 */
@Composable
fun McPayNavGraph(
    navController: NavHostController,
    settingsRepository: SettingsRepository,
    startDestination: String,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Routes.SETUP) {
            NoirSetupScreen(
                settingsRepository = settingsRepository,
                onSetupFinished = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SETUP) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.HOME) {
            NoirHomeScreen(
                settingsRepository = settingsRepository,
                onScanQrClick = { navController.navigate(Routes.SCAN_QR) },
                onMyQrClick = { navController.navigate(Routes.MY_QR) },
                onToNumberClick = { navController.navigate(Routes.TO_NUMBER) },
                onToContactClick = { navController.navigate(Routes.TO_CONTACT) },
                onViewAllClick = { navController.navigate(Routes.HISTORY) },
                onPaymentDetailClick = { transactionId ->
                    navController.navigate(Routes.paymentDetailRoute(transactionId))
                },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(Routes.TO_CONTACT) {
            com.mcpay.ui.noir.screens.NoirToContactScreen(
                onBack = { navController.popBackStack() },
                onPayeeSelected = { phone, name ->
                    navController.navigate(Routes.amountRoute(phone = phone, name = name))
                },
                onUseToNumber = {
                    navController.navigate(Routes.TO_NUMBER)
                }
            )
        }

        composable(Routes.TO_NUMBER) {
            NoirToNumberScreen(
                onBack = { navController.popBackStack() },
                onContinue = { phone, name ->
                    navController.navigate(Routes.amountRoute(phone = phone, name = name))
                }
            )
        }

        composable(
            route = Routes.AMOUNT,
            arguments = listOf(
                navArgument("phone") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("name") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("upiId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("prefillAmount") {
                    type = NavType.LongType
                    defaultValue = 0L
                },
                navArgument("merchant") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val userSettings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val rawPhone = backStackEntry.arguments?.getString("phone")
            val phone = if (!rawPhone.isNullOrBlank()) {
                com.mcpay.domain.ContactFunnelLogic.normalizeIndianMobile(rawPhone) ?: rawPhone
            } else null
            val rawName = backStackEntry.arguments?.getString("name")
            val name = if (!rawName.isNullOrBlank()) {
                rawName.replace("+", " ")
            } else null
            val upiId = backStackEntry.arguments?.getString("upiId")
            val prefill = backStackEntry.arguments?.getLong("prefillAmount")?.takeIf { it > 0 }
            val isMerchant = backStackEntry.arguments?.getBoolean("merchant") ?: false

            val payee = PayeeTarget(
                key = phone ?: upiId ?: "",
                name = name,
                phone = phone,
                upiId = upiId,
                prefilledRupees = prefill,
                merchantWarning = if (isMerchant) "This looks like a shop QR. USSD may not accept it. Continue anyway?" else null,
                carrierWarning = if (!upiId.isNullOrBlank()) {
                    val gate = com.mcpay.domain.RailCompatibilityGate.gate(userSettings.carrier, upiId)
                    if (gate is com.mcpay.domain.GateResult.Allow) gate.warning else null
                } else null
            )

            NoirAmountScreen(
                payee = payee,
                onBack = { navController.popBackStack() },
                onPaymentStarted = {
                    navController.popBackStack(Routes.HOME, false)
                }
            )
        }

        composable(Routes.SCAN_QR) {
            com.mcpay.ui.noir.screens.NoirScannerScreen(
                onBack = { navController.popBackStack() },
                onNavigateToAmount = { payee ->
                    navController.navigate(
                        Routes.amountRoute(
                            phone = payee.phone,
                            name = payee.name,
                            upiId = payee.upiId,
                            prefillAmount = payee.prefilledRupees,
                            merchant = payee.merchantWarning != null
                        )
                    )
                }
            )
        }

        composable(Routes.MY_QR) {
            com.mcpay.ui.noir.screens.NoirMyQrScreen(
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.HISTORY) {
            NoirHistoryScreen(
                onBack = { navController.popBackStack() },
                onPaymentClick = { transactionId ->
                    navController.navigate(Routes.paymentDetailRoute(transactionId))
                },
                onPersonClick = { payeePhone ->
                    navController.navigate(Routes.personHistoryRoute(payeePhone))
                }
            )
        }

        composable(Routes.SETTINGS) {
            NoirSettingsScreen(
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
                onAboutClick = { navController.navigate(Routes.ABOUT) },
            )
        }

        composable(Routes.ABOUT) {
            NoirAboutScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.RESULT,
            arguments = listOf(
                navArgument("transactionId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getLong("transactionId") ?: 0L
            NoirResultScreen(
                transactionId = transactionId,
                onDone = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.PAYMENT_DETAIL,
            arguments = listOf(
                navArgument("transactionId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getLong("transactionId") ?: 0L
            NoirPaymentDetailScreen(
                transactionId = transactionId,
                onBack = { navController.popBackStack() },
                onViewFullHistory = { payeePhone ->
                    navController.navigate(Routes.personHistoryRoute(payeePhone))
                }
            )
        }

        composable(
            route = Routes.PERSON_HISTORY,
            arguments = listOf(
                navArgument("phone") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val rawKey = backStackEntry.arguments?.getString("phone") ?: ""
            val key = try {
                java.net.URLDecoder.decode(rawKey, java.nio.charset.StandardCharsets.UTF_8.name())
            } catch (_: Exception) {
                rawKey
            }
            NoirPersonHistoryScreen(
                payeeKey = key,
                onBack = { navController.popBackStack() },
                onPaymentClick = { transactionId ->
                    navController.navigate(Routes.paymentDetailRoute(transactionId))
                }
            )
        }
    }
}
