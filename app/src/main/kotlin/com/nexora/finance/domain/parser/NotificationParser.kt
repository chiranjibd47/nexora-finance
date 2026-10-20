package com.nexora.finance.domain.parser

import com.nexora.finance.core.model.ConfidenceLevel
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import java.security.MessageDigest
import java.util.regex.Pattern

data class ParsedNotificationCandidate(
    val amountMinorUnits: Long,
    val currency: String = "INR",
    val type: TransactionType,
    val merchant: String,
    val accountSuffix: String? = null,
    val referenceId: String? = null,
    val confidence: ConfidenceLevel,
    val deduplicationFingerprint: String
)

class NotificationParser {

    companion object {
        // 1. Strict Security Filter: Immediately drops OTPs, 2FA, statements, promo messages
        private val SECURITY_FILTER_REGEX = Regex(
            "(?i)\\b(OTP|verification\\s*code|one\\s*time\\s*password|secret\\s*code|do\\s*not\\s*share|" +
                    "statement\\s*ready|e-statement|account\\s*statement|" +
                    "bill.*\\bdue|due\\s*on|bill\\s*generated|" +
                    "pre-approved|loan\\s*offer|congratulations\\s*you\\s*won)\\b"
        )

        // 2. Currency + Amount Pattern: matches ₹ 450, Rs. 450.00, INR 1,500.50
        private val AMOUNT_PATTERN = Pattern.compile(
            "(?:INR|Rs\\.?|₹)\\s*([\\d,]+(?:\\.\\d{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )

        // 3. Account Suffix Pattern: e.g. A/c *4012, card ending 9876, Acct XX1234
        private val ACCOUNT_SUFFIX_PATTERN = Pattern.compile(
            "(?:A/c|account|card\\s*ending|ending\\s*in|acct)\\s*(?:no\\.?)?\\s*(?:[xX*]*(\\d{4}))",
            Pattern.CASE_INSENSITIVE
        )

        // 4. Reference ID Pattern: UPI Ref, UTR, Txn ID
        private val REF_ID_PATTERN = Pattern.compile(
            "(?:UPI\\s*Ref(?:\\s*no)?|UTR|Txn\\s*Id|Ref\\s*no)\\s*[:\\-]?\\s*([A-Za-z0-9]+)",
            Pattern.CASE_INSENSITIVE
        )
    }

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        timestamp: Long
    ): ParsedNotificationCandidate? {
        val fullContent = "${title.orEmpty()} ${text.orEmpty()}".trim()
        if (fullContent.isBlank()) return null

        // Step 1: Security & Spam Check (Drops OTPs, verification codes, statements, bills)
        if (SECURITY_FILTER_REGEX.containsMatchIn(fullContent)) {
            return null
        }

        // Step 2: Normalize content (non-breaking spaces, zero-width chars)
        val normalized = fullContent
            .replace('\u00A0', ' ')
            .replace('\u200B', ' ')
            .replace(Regex("\\s+"), " ")

        // Step 3: Extract Amount
        val amountMatcher = AMOUNT_PATTERN.matcher(normalized)
        if (!amountMatcher.find()) {
            return null // No financial amount found
        }

        val rawAmountString = amountMatcher.group(1)?.replace(",", "") ?: return null
        val parsedMoney = Money.fromString(rawAmountString, "INR")
        if (parsedMoney.minorUnits <= 0L) return null

        // Step 4: Determine Transaction Type
        val lower = normalized.lowercase()
        val isCredit = lower.contains("credited") || lower.contains("received from") ||
                lower.contains("deposited") || lower.contains("refund of") || lower.contains("refund received")

        val isDebit = lower.contains("debited") || lower.contains("spent") ||
                lower.contains("paid") || lower.contains("payment to") || lower.contains("sent to") ||
                lower.contains("withdrawal")

        val isTransfer = lower.contains("transferred to account") || lower.contains("transferred from account")

        val transactionType = when {
            isTransfer -> TransactionType.TRANSFER
            isCredit -> TransactionType.INCOME
            isDebit -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }

        // Step 5: Extract Merchant / Counterparty
        val merchant = extractMerchant(normalized, transactionType)

        // Step 6: Extract Account Suffix
        val suffixMatcher = ACCOUNT_SUFFIX_PATTERN.matcher(normalized)
        val accountSuffix = if (suffixMatcher.find()) suffixMatcher.group(1) else null

        // Step 7: Extract Reference ID
        val refMatcher = REF_ID_PATTERN.matcher(normalized)
        val referenceId = if (refMatcher.find()) refMatcher.group(1) else null

        // Step 8: Calculate Confidence Level
        val confidence = when {
            merchant.isNotBlank() && accountSuffix != null -> ConfidenceLevel.HIGH
            merchant.isNotBlank() && merchant != "Unknown Counterparty" -> ConfidenceLevel.HIGH
            accountSuffix != null -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }

        // Step 9: Deduplication Fingerprint (SHA-256 over package, amount, merchant, and 1-minute time slot)
        val timeSlot = timestamp / 60000L
        val fingerprint = computeFingerprint(packageName, parsedMoney.minorUnits, merchant, timeSlot)

        return ParsedNotificationCandidate(
            amountMinorUnits = parsedMoney.minorUnits,
            currency = "INR",
            type = transactionType,
            merchant = merchant,
            accountSuffix = accountSuffix,
            referenceId = referenceId,
            confidence = confidence,
            deduplicationFingerprint = fingerprint
        )
    }

    private fun extractMerchant(text: String, type: TransactionType): String {
        // Pattern 1: "Payment of ₹320.50 to Zomato successful" / "UPI payment to Swiggy" / "Paid to Swiggy"
        val paymentToRegex = Regex(
            "(?i)(?:payment(?:\\s+of\\s+[^to]+?)?\\s+to|paid\\s+to|sent\\s+to|spent\\s+at|payment\\s+for|transfer\\s+to)\\s+([A-Za-z0-9&.\\- ]+?)(?:\\s+(?:successful|via|ref|using|on|from|for|upi|a/c)|$|\\.)"
        )
        paymentToRegex.find(text)?.let {
            val candidate = it.groupValues[1].trim()
            if (candidate.length in 2..50 && !candidate.startsWith("your", ignoreCase = true)) {
                return cleanMerchantName(candidate)
            }
        }

        // Pattern 2: "Received from Rahul Sharma" / "credited with ... by SALARY"
        val receivedFromRegex = Regex(
            "(?i)(?:received\\s+from|credited\\s+by|by)\\s+([A-Za-z0-9&.\\- ]+?)(?:\\s+(?:via|on|ref|upi|a/c|for)|$|\\.)"
        )
        receivedFromRegex.find(text)?.let {
            val candidate = it.groupValues[1].trim()
            if (candidate.length in 2..50 && !candidate.startsWith("your", ignoreCase = true)) {
                return cleanMerchantName(candidate)
            }
        }

        // Pattern 3: "Refund of Rs. ... received from Flipkart"
        val refundRegex = Regex(
            "(?i)received\\s+from\\s+([A-Za-z0-9&.\\- ]+?)(?:\\s+(?:for|on|via|ref|order)|$|\\.)"
        )
        refundRegex.find(text)?.let {
            val candidate = it.groupValues[1].trim()
            if (candidate.length in 2..50) return cleanMerchantName(candidate)
        }

        // Pattern 4: ATM Cash withdrawal
        if (text.contains("ATM", ignoreCase = true) && text.contains("withdrawal", ignoreCase = true)) {
            return "ATM Cash Withdrawal"
        }

        return if (type == TransactionType.INCOME) "Incoming Credit" else "Unknown Merchant"
    }

    private fun cleanMerchantName(raw: String): String {
        return raw.replace(Regex("(?i)\\b(successful|upi|ref|a/c|account|credited|debited|inr|rs|for|cancelled|order)\\b"), "")
            .trim()
            .ifBlank { "Unknown Merchant" }
    }

    private fun computeFingerprint(pkg: String, amount: Long, merchant: String, timeSlot: Long): String {
        val input = "$pkg:$amount:${merchant.uppercase()}:$timeSlot"
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

