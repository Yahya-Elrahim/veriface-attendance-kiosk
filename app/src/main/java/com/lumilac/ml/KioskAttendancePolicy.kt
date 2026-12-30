package com.lumilac.ml

import com.lumilac.data.FaceProfileEntity
import com.lumilac.util.AppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class KioskPunchDirection {
    AUTO,
    CHECK_IN_ONLY,
    CHECK_OUT_ONLY;

    companion object {
        fun fromRaw(raw: String?): KioskPunchDirection {
            return when (raw?.trim()?.uppercase()) {
                "CHECK_IN_ONLY", "IN_ONLY", "CHECK_IN" -> CHECK_IN_ONLY
                "CHECK_OUT_ONLY", "OUT_ONLY", "CHECK_OUT" -> CHECK_OUT_ONLY
                else -> AUTO
            }
        }
    }
}

/**
 * Pure, deterministic guard policy for kiosk attendance punches:
 * - Duplicate Scan Cooldown (survives restarts when fed from Room DB + server timestamps)
 * - Minimum Check-Out Interval Cooldown after Check-In (prevents immediate accidental check-out)
 * - Optional block on repeat CHECK_IN after CHECK_OUT today
 * - Optional dedicated tablet punch direction (AUTO / CHECK_IN_ONLY / CHECK_OUT_ONLY)
 */
object KioskAttendancePolicy {

    sealed class GuardDecision {
        data class Allow(val actionType: String) : GuardDecision()

        data class BlockedDuplicateScan(
            val remainingSeconds: Long,
            val message: String
        ) : GuardDecision()

        data class BlockedEarlyCheckOut(
            val checkInTimeMillis: Long,
            val formattedCheckInTime: String,
            val remainingMinutes: Long,
            val message: String
        ) : GuardDecision()

        data class BlockedAlreadyCheckedOutToday(
            val checkOutTimeMillis: Long?,
            val formattedCheckOutTime: String?,
            val message: String
        ) : GuardDecision()

        data class BlockedDirectionMismatch(
            val requiredDirection: KioskPunchDirection,
            val message: String
        ) : GuardDecision()
    }

    fun evaluatePunchGuard(
        isCurrentlyCheckedIn: Boolean,
        lastPunchTimeMillis: Long?,
        todayCheckInTimeMillis: Long?,
        nowMillis: Long,
        duplicateCooldownSeconds: Int,
        minCheckOutIntervalMinutes: Int,
        language: AppLanguage = AppLanguage.ENGLISH,
        hasCheckedOutToday: Boolean = false,
        todayCheckOutTimeMillis: Long? = null,
        allowReEntryAfterCheckOut: Boolean = false,
        punchDirection: KioskPunchDirection = KioskPunchDirection.AUTO
    ): GuardDecision {
        val dupCooldownMs = duplicateCooldownSeconds.coerceAtLeast(0) * 1000L
        if (lastPunchTimeMillis != null && lastPunchTimeMillis > 0L && dupCooldownMs > 0L) {
            val elapsedSinceLastPunch = nowMillis - lastPunchTimeMillis
            if (elapsedSinceLastPunch in 0 until dupCooldownMs) {
                val remainingSec = ((dupCooldownMs - elapsedSinceLastPunch) / 1000L) + 1L
                val msg = if (language == AppLanguage.ARABIC) {
                    "تم المسح مسبقاً — يرجى الانتظار $remainingSec ثانية"
                } else {
                    "Already scanned — wait ${remainingSec}s"
                }
                return GuardDecision.BlockedDuplicateScan(
                    remainingSeconds = remainingSec,
                    message = msg
                )
            }
        }

        val blockedAlreadyOut = {
            val formattedOut = todayCheckOutTimeMillis?.takeIf { it > 0L }?.let { formatDisplayTime(it, language) }
            val msg = if (language == AppLanguage.ARABIC) {
                if (formattedOut != null) "تم تسجيل الخروج مسبقاً اليوم الساعة $formattedOut"
                else "تم تسجيل الخروج مسبقاً اليوم"
            } else {
                if (formattedOut != null) "Already checked out today at $formattedOut"
                else "Already checked out today"
            }
            GuardDecision.BlockedAlreadyCheckedOutToday(
                checkOutTimeMillis = todayCheckOutTimeMillis,
                formattedCheckOutTime = formattedOut,
                message = msg
            )
        }

        val evaluateCheckOutAllowed: () -> GuardDecision = {
            val minCheckoutMs = minCheckOutIntervalMinutes.coerceAtLeast(0) * 60_000L
            if (todayCheckInTimeMillis != null && todayCheckInTimeMillis > 0L && minCheckoutMs > 0L) {
                val elapsedSinceCheckIn = nowMillis - todayCheckInTimeMillis
                if (elapsedSinceCheckIn in 0 until minCheckoutMs) {
                    val formattedIn = formatDisplayTime(todayCheckInTimeMillis, language)
                    val remainingMin = ((minCheckoutMs - elapsedSinceCheckIn) / 60_000L) + 1L
                    val msg = if (language == AppLanguage.ARABIC) {
                        "تم تسجيل الدخول مسبقاً الساعة $formattedIn"
                    } else {
                        "Already checked in at $formattedIn"
                    }
                    GuardDecision.BlockedEarlyCheckOut(
                        checkInTimeMillis = todayCheckInTimeMillis,
                        formattedCheckInTime = formattedIn,
                        remainingMinutes = remainingMin,
                        message = msg
                    )
                } else {
                    GuardDecision.Allow("CHECK_OUT")
                }
            } else {
                GuardDecision.Allow("CHECK_OUT")
            }
        }

        return when (punchDirection) {
            KioskPunchDirection.CHECK_IN_ONLY -> {
                when {
                    isCurrentlyCheckedIn -> {
                        val formattedIn = todayCheckInTimeMillis?.takeIf { it > 0L }?.let { formatDisplayTime(it, language) } ?: ""
                        val msg = if (language == AppLanguage.ARABIC) {
                            if (formattedIn.isNotBlank()) "تم تسجيل الدخول مسبقاً الساعة $formattedIn" else "تم تسجيل الدخول مسبقاً"
                        } else {
                            if (formattedIn.isNotBlank()) "Already checked in at $formattedIn" else "Already checked in"
                        }
                        GuardDecision.BlockedEarlyCheckOut(
                            checkInTimeMillis = todayCheckInTimeMillis ?: 0L,
                            formattedCheckInTime = formattedIn,
                            remainingMinutes = 0L,
                            message = msg
                        )
                    }
                    hasCheckedOutToday && !allowReEntryAfterCheckOut -> blockedAlreadyOut()
                    else -> GuardDecision.Allow("CHECK_IN")
                }
            }

            KioskPunchDirection.CHECK_OUT_ONLY -> {
                when {
                    isCurrentlyCheckedIn -> evaluateCheckOutAllowed()
                    hasCheckedOutToday -> blockedAlreadyOut()
                    else -> {
                        val msg = if (language == AppLanguage.ARABIC) {
                            "لا يوجد تسجيل دخول اليوم لهذا الموظف"
                        } else {
                            "No check-in found today"
                        }
                        GuardDecision.BlockedDirectionMismatch(
                            requiredDirection = KioskPunchDirection.CHECK_OUT_ONLY,
                            message = msg
                        )
                    }
                }
            }

            KioskPunchDirection.AUTO -> {
                when {
                    isCurrentlyCheckedIn -> evaluateCheckOutAllowed()
                    hasCheckedOutToday && !allowReEntryAfterCheckOut -> blockedAlreadyOut()
                    else -> GuardDecision.Allow("CHECK_IN")
                }
            }
        }
    }

    fun formatDisplayTime(epochMillis: Long, language: AppLanguage = AppLanguage.ENGLISH): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.US
        return SimpleDateFormat("hh:mm a", locale).format(Date(epochMillis))
    }

    fun formatDisplayTimestampWithSeconds(epochMillis: Long, language: AppLanguage = AppLanguage.ENGLISH): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.US
        return SimpleDateFormat("hh:mm:ss a", locale).format(Date(epochMillis))
    }

    fun parseServerTimestampMillis(raw: String?): Long? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        // 1. ISO-8601 UTC with Z
        if (trimmed.endsWith("Z", ignoreCase = true)) {
            val clean = trimmed.substringBefore(".").removeSuffix("Z").removeSuffix("z").replace("T", " ")
            runCatching {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(clean)?.time?.let { return it }
            }
        }

        // 2. Standard date-time formats in local timezone
        val localPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm"
        )
        val cleanNoFraction = trimmed.substringBefore(".")
            .replace(Regex("[+-]\\d{2}:?\\d{2}$"), "")
        for (pattern in localPatterns) {
            runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(cleanNoFraction)?.time?.let { return it }
            }
        }

        // 3. Time-only formats ("HH:mm:ss" or "HH:mm") anchored to today
        val timePatterns = listOf("HH:mm:ss", "HH:mm")
        for (pattern in timePatterns) {
            runCatching {
                val parsed = SimpleDateFormat(pattern, Locale.US).parse(cleanNoFraction) ?: return@runCatching
                val timeCal = Calendar.getInstance().apply { time = parsed }
                val todayCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, timeCal.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, timeCal.get(Calendar.MINUTE))
                    set(Calendar.SECOND, timeCal.get(Calendar.SECOND))
                    set(Calendar.MILLISECOND, 0)
                }
                return todayCal.timeInMillis
            }
        }
        return null
    }
}

sealed class KioskScannerUiState {
    data class Idle(
        val mode: KioskDetectionMode = KioskDetectionMode.SMART_AUTO,
        val awaitingTap: Boolean = false,
        val guidance: GatekeeperGuidance = GatekeeperGuidance.NO_FACE
    ) : KioskScannerUiState()

    data class AligningHolding(
        val progress: Float,
        val elapsedMs: Long,
        val targetMs: Long
    ) : KioskScannerUiState()

    data class Recognizing(
        val trackingId: Int,
        val statusMessage: String? = null
    ) : KioskScannerUiState()

    data class ConfirmBorderline(
        val pendingId: String,
        val profile: FaceProfileEntity,
        val actionType: String,
        val timestampMillis: Long,
        val formattedTimestamp: String,
        val confidenceScore: Float,
        val livenessVerified: Boolean,
        val message: String
    ) : KioskScannerUiState()

    data class ResultWithUndo(
        val pendingId: String,
        val profile: FaceProfileEntity,
        val actionType: String,
        val timestampMillis: Long,
        val formattedTimestamp: String,
        val confidenceScore: Float,
        val remainingMillis: Long,
        val totalUndoMillis: Long = 2500L
    ) : KioskScannerUiState()

    data class Cooldown(
        val employeeName: String,
        val message: String,
        val isWarning: Boolean = false,
        val actionType: String? = null,
        val formattedTimestamp: String? = null,
        val department: String? = null,
        val durationMs: Long = 2200L,
        val isSuccessCelebration: Boolean = false
    ) : KioskScannerUiState()
}
