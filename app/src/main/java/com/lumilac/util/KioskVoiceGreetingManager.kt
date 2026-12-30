package com.lumilac.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Pure helper & Android on-device TextToSpeech manager for speaking warm check-in/check-out
 * greetings ("Welcome, <name>" / "Goodbye, <name>") with subtle chime feedback.
 */
class KioskVoiceGreetingManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isInitialized = false

    @Volatile
    private var pendingUtterance: PendingSpeech? = null

    private data class PendingSpeech(
        val text: String,
        val language: AppLanguage
    )

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                isInitialized = (status == TextToSpeech.SUCCESS)
                if (isInitialized) {
                    configureEngineDefaults()
                    pendingUtterance?.let { queued ->
                        pendingUtterance = null
                        speakNow(queued.text, queued.language)
                    }
                }
            }
        } catch (_: Throwable) {
            isInitialized = false
            tts = null
        }
    }

    private fun configureEngineDefaults() {
        val engine = tts ?: return
        try {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setSpeechRate(0.95f)
            engine.setPitch(1.02f)
        } catch (_: Throwable) {
        }
    }

    fun playResultChimeAndGreet(
        employeeName: String,
        actionType: String,
        language: AppLanguage,
        playChime: Boolean,
        speakGreeting: Boolean,
        customWelcome: String = "",
        customGoodbye: String = ""
    ) {
        val isCheckIn = actionType == "CHECK_IN"
        if (playChime) {
            playChimeTone(isCheckIn)
        }
        if (!speakGreeting) return

        val phrase = formatSpokenGreeting(
            employeeName = employeeName,
            actionType = actionType,
            language = language,
            customWelcome = customWelcome,
            customGoodbye = customGoodbye
        )
        if (phrase.isBlank()) return

        // Small gap after chime so the voice greeting sounds crisp and unhurried
        val startDelayMs = if (playChime) 240L else 0L
        val effectiveLanguage = if (containsArabicScript(phrase)) {
            AppLanguage.ARABIC
        } else if (phrase.any { it in 'A'..'Z' || it in 'a'..'z' }) {
            AppLanguage.ENGLISH
        } else {
            language
        }
        scope.launch {
            if (startDelayMs > 0L) delay(startDelayMs)
            speak(phrase, effectiveLanguage)
        }
    }

    fun speak(text: String, language: AppLanguage) {
        if (text.isBlank()) return
        if (!isInitialized) {
            pendingUtterance = PendingSpeech(text, language)
            return
        }
        speakNow(text, language)
    }

    private fun speakNow(text: String, language: AppLanguage) {
        val engine = tts ?: return
        try {
            val targetLocale = if (language == AppLanguage.ARABIC) {
                Locale("ar")
            } else {
                Locale.US
            }
            val langStatus = engine.setLanguage(targetLocale)
            if (langStatus == TextToSpeech.LANG_MISSING_DATA ||
                langStatus == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                // Fallback gracefully to English/device default if Arabic pack is absent
                val fallback = if (language == AppLanguage.ARABIC) Locale.US else Locale.getDefault()
                engine.setLanguage(fallback)
                val fallbackText = if (language == AppLanguage.ARABIC && text.startsWith("أهلاً")) {
                    text.replace("أهلاً وسهلاً،", "Welcome,")
                } else if (language == AppLanguage.ARABIC && text.startsWith("مع السلامة")) {
                    text.replace("مع السلامة،", "Goodbye,")
                } else {
                    text
                }
                speakUtterance(engine, fallbackText)
                return
            }
            speakUtterance(engine, text)
        } catch (_: Throwable) {
        }
    }

    private fun speakUtterance(engine: TextToSpeech, text: String) {
        try {
            val utteranceId = "veriface_greet_${System.currentTimeMillis()}"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } else {
                @Suppress("DEPRECATION")
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null)
            }
        } catch (_: Throwable) {
        }
    }

    private fun playChimeTone(isCheckIn: Boolean) {
        scope.launch(Dispatchers.Default) {
            var toneGen: ToneGenerator? = null
            try {
                toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                if (isCheckIn) {
                    // Bright ascending double-chime for Welcome / Check-In
                    toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 130)
                    delay(160L)
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                    delay(200L)
                } else {
                    // Soft warm confirmation chime for Goodbye / Check-Out
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
                    delay(160L)
                    toneGen.startTone(ToneGenerator.TONE_PROP_NACK, 140)
                    delay(180L)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    toneGen?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stop() {
        pendingUtterance = null
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun shutdown() {
        pendingUtterance = null
        scope.cancel()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
            isInitialized = false
        }
    }

    companion object {
        private fun containsArabicScript(text: String): Boolean {
            return text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }
        }

        fun cleanSpokenName(rawName: String): String {
            val cleaned = rawName
                .trim()
                .replace(Regex("\\s+"), " ")
            if (cleaned.isEmpty()) return ""
            val parts = cleaned.split(" ")
            return if (parts.size > 2) {
                "${parts[0]} ${parts[1]}"
            } else {
                cleaned
            }
        }

        fun resolveGreetingWord(
            actionType: String,
            language: AppLanguage,
            customWelcome: String = "",
            customGoodbye: String = ""
        ): String {
            val isCheckIn = actionType == "CHECK_IN"
            val custom = (if (isCheckIn) customWelcome else customGoodbye)
                .trim()
                .trimEnd(',', '،')
            if (custom.isNotEmpty()) return custom
            return when (language) {
                AppLanguage.ARABIC -> if (isCheckIn) "أهلاً وسهلاً" else "مع السلامة"
                AppLanguage.ENGLISH -> if (isCheckIn) "Welcome" else "Goodbye"
            }
        }

        fun formatSpokenGreeting(
            employeeName: String,
            actionType: String,
            language: AppLanguage,
            customWelcome: String = "",
            customGoodbye: String = ""
        ): String {
            val name = cleanSpokenName(employeeName)
            val word = resolveGreetingWord(
                actionType = actionType,
                language = language,
                customWelcome = customWelcome,
                customGoodbye = customGoodbye
            )
            if (name.isEmpty()) return word
            val separator = if (containsArabicScript(word)) "، " else ", "
            return "$word$separator$name"
        }
    }
}
