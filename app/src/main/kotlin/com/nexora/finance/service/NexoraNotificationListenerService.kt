package com.nexora.finance.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import com.nexora.finance.domain.parser.CategoryRuleEngine
import com.nexora.finance.domain.parser.NotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

class NexoraNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parser = NotificationParser()

    // Configurable allowlist of supported banking & payment applications
    private val allowedPackages = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                       // PhonePe
        "net.one97.paytm",                       // Paytm
        "com.cred.android",                      // CRED
        "in.amazon.mShop.android.shopping",      // Amazon Pay
        "in.org.npci.upiapp",                    // BHIM
        "com.sbi.lotusintouch",                  // SBI Yono
        "com.sbi.upi",                           // SBI Pay
        "com.snapwork.hdfc",                     // HDFC MobileBanking
        "com.hdfcbank.payzapp",                  // PayZapp
        "com.csam.icici.bank.imobile",           // ICICI iMobile
        "com.axis.mobile",                       // Axis Mobile
        "com.msf.kbank.mobile",                  // Kotak 811
        "com.pnb.pnbone"                         // PNB ONE
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val packageName = sbn.packageName ?: return

        // 1. Verify package allowlist
        if (!allowedPackages.contains(packageName) && !packageName.contains("bank", ignoreCase = true) && !packageName.contains("upi", ignoreCase = true)) {
            return
        }

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()
        val text = extras.getCharSequence("android.text")?.toString()
        val postTime = sbn.postTime

        serviceScope.launch {
            val database = NexoraDatabase.getInstance(applicationContext)

            // 2. Check if notification detection is enabled by user
            val isEnabled = database.appSettingsDao().getSetting("notification_detection_enabled") ?: "true"
            if (isEnabled != "true") return@launch

            // 3. Parse financial candidate in-memory
            val candidate = parser.parse(packageName, title, text, postTime) ?: return@launch

            val suggestionDao = database.transactionSuggestionDao()
            val accountDao = database.accountDao()
            val categoryRuleEngine = CategoryRuleEngine(database.merchantCategoryRuleDao(), database.categoryDao())

            // 4. Check for duplicate fingerprint
            val existing = suggestionDao.findByFingerprint(candidate.deduplicationFingerprint)
            if (existing != null) return@launch

            // 5. Match candidate account by suffix if available
            val matchedAccount = if (candidate.accountSuffix != null) {
                accountDao.getAccountBySuffix(candidate.accountSuffix)
            } else null

            // 6. Infer candidate category
            val matchedCategoryId = categoryRuleEngine.resolveCategoryId(candidate.merchant)

            // 7. Persist Pending Suggestion (No raw notification text stored)
            val suggestion = TransactionSuggestionEntity(
                id = UUID.randomUUID().toString(),
                sourcePackage = packageName,
                candidateAmountMinorUnits = candidate.amountMinorUnits,
                currency = candidate.currency,
                candidateMerchant = candidate.merchant,
                candidateType = candidate.type,
                candidateCategoryId = matchedCategoryId,
                candidateAccountId = matchedAccount?.id,
                accountSuffix = candidate.accountSuffix,
                notificationTimestamp = postTime,
                detectedAt = System.currentTimeMillis(),
                confidenceLevel = candidate.confidence,
                deduplicationFingerprint = candidate.deduplicationFingerprint
            )

            suggestionDao.insertSuggestion(suggestion)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}

