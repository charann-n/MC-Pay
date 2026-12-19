package com.mcpay

import android.app.Application
import com.mcpay.data.SettingsRepository
import com.mcpay.data.db.AppDatabase
import com.mcpay.data.repository.TransactionRepository
import com.mcpay.telephony.CallStateCoordinator
import com.mcpay.telephony.InCallOverlayManager
import com.mcpay.telephony.NotificationGuide
import com.mcpay.telephony.PaymentSessionManager
import com.mcpay.telephony.UssdOverlayManager
import com.mcpay.telephony.VolumeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Custom Application class providing hand-rolled Dependency Injection.
 */
class McPayApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var transactionRepository: TransactionRepository
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var callStateCoordinator: CallStateCoordinator
        private set

    lateinit var volumeController: VolumeController
        private set

    lateinit var inCallOverlayManager: InCallOverlayManager
        private set

    lateinit var ussdOverlayManager: UssdOverlayManager
        private set

    lateinit var notificationGuide: NotificationGuide
        private set

    lateinit var paymentSessionManager: PaymentSessionManager
        private set

    lateinit var paymentStarter: com.mcpay.telephony.PaymentStarter
        private set

    lateinit var contactsRepository: com.mcpay.data.repository.ContactsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        transactionRepository = TransactionRepository(database.transactionDao(), database.favouriteDao())
        contactsRepository = com.mcpay.data.repository.ContactsRepository(this)

        settingsRepository = SettingsRepository(this)
        callStateCoordinator = CallStateCoordinator(this)
        volumeController = VolumeController(this, settingsRepository)
        inCallOverlayManager = InCallOverlayManager(this)
        ussdOverlayManager = UssdOverlayManager(this)
        notificationGuide = NotificationGuide(this)

        paymentSessionManager = PaymentSessionManager(
            context = this,
            transactionRepository = transactionRepository,
            callStateCoordinator = callStateCoordinator,
            volumeController = volumeController,
            inCallOverlayManager = inCallOverlayManager,
            ussdOverlayManager = ussdOverlayManager,
            notificationGuide = notificationGuide,
        )

        paymentStarter = com.mcpay.telephony.PaymentStarter(
            transactionRepository = transactionRepository,
            paymentSessionManager = paymentSessionManager,
            callStateCoordinator = callStateCoordinator,
        )

        // Restart safety & one-time settings migration:
        // If still PENDING and older than 30 minutes (USSD_ANSWER_TIMEOUT_MS), mark UNKNOWN.
        CoroutineScope(Dispatchers.IO).launch {
            settingsRepository.migrateBankIfNeeded()
            val thirtyMinutesAgo = System.currentTimeMillis() - com.mcpay.domain.USSD_ANSWER_TIMEOUT_MS
            transactionRepository.markStalePendingAsUnknown(thirtyMinutesAgo)

            // Also restore voice-call volume on app launch if app was killed mid-call
            volumeController.restoreIfSavedVolumeExists(windowSeconds = 5)
        }
    }
}
