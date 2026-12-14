package com.jarvis.assistant.offline

import com.jarvis.assistant.model.ActionParams
import com.jarvis.assistant.model.BackendChatResponse
import com.jarvis.assistant.model.DeviceTelemetry
import com.jarvis.assistant.model.JarvisIntent
import com.jarvis.assistant.model.JarvisLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineCommandEngine {

    fun process(
        rawInput: String,
        language: JarvisLanguage,
        telemetry: DeviceTelemetry
    ): BackendChatResponse {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.getDefault())

        // 1. Flashlight ON / OFF
        if (containsAny(lower, "torch", "flashlight", "flash light", "टॉर्च", "फ्लैशलाइट", "light")) {
            val turnOff = containsAny(lower, "off", "band", "close", "stop", "बंद", "ऑफ")
            val turnOn = containsAny(lower, "on", "jalao", "start", "kholo", "chalu", "जलाओ", "चालू", "ऑन")
            if (turnOff && !turnOn) {
                return BackendChatResponse(
                    reply = pick(
                        language,
                        "Theek hai, main flashlight band kar raha hoon.",
                        "ठीक है, मैं टॉर्च बंद कर रहा हूँ।",
                        "Turning the flashlight off."
                    ),
                    intent = JarvisIntent.FLASHLIGHT_OFF,
                    actionParams = ActionParams(),
                    model = "offline-engine"
                )
            }
            if (turnOn || containsAny(lower, "torch", "flashlight", "टॉर्च")) {
                return BackendChatResponse(
                    reply = pick(
                        language,
                        "Ji bilkul, flashlight on kar raha hoon.",
                        "जी बिल्कुल, टॉर्च चालू कर रहा हूँ।",
                        "Turning the flashlight on."
                    ),
                    intent = JarvisIntent.FLASHLIGHT_ON,
                    actionParams = ActionParams(),
                    model = "offline-engine"
                )
            }
        }

        // 2. Call preparation (always requires user confirmation)
        if (containsAny(lower, "call", "phone lagao", "dial", "कॉल", "फोन लगाओ")) {
            val numberMatch = Regex("\\+?\\d[\\d\\s-]{5,14}").find(text)?.value?.replace(Regex("[\\s-]"), "").orEmpty()
            val cleanedName = text
                .replace(Regex("(?i)(jarvis|please|ko|call|karo|lagao|dial|phone|कॉल|करो|को)"), "")
                .replace(numberMatch, "")
                .trim()
            return BackendChatResponse(
                reply = pick(
                    language,
                    "Maine call ready kar diya hai. Aage badhne ke liye kripya confirm karein.",
                    "मैंने कॉल तैयार कर दिया है। आगे बढ़ने के लिए कृपया कन्फर्म करें।",
                    "I have prepared the call. Please confirm before dialing."
                ),
                intent = JarvisIntent.PREPARE_CALL,
                actionParams = ActionParams(
                    contactName = cleanedName.ifBlank { "Selected Contact" },
                    phoneNumber = numberMatch
                ),
                model = "offline-engine"
            )
        }

        // 3. SMS preparation (always requires user confirmation)
        if (containsAny(lower, "sms", "message bhejo", "text bhejo", "send message", "मैसेज", "संदेश")) {
            val numberMatch = Regex("\\+?\\d[\\d\\s-]{5,14}").find(text)?.value?.replace(Regex("[\\s-]"), "").orEmpty()
            return BackendChatResponse(
                reply = pick(
                    language,
                    "SMS bhejne se pehle aapki confirmation zaroori hai. Details check karke confirm karein.",
                    "मैसेज भेजने से पहले आपकी अनुमति ज़रूरी है। कृपया विवरण जांचकर कन्फर्म करें।",
                    "Confirmation is required before sending an SMS. Please review and confirm."
                ),
                intent = JarvisIntent.PREPARE_SMS,
                actionParams = ActionParams(
                    contactName = if (numberMatch.isBlank()) "Recipient" else numberMatch,
                    phoneNumber = numberMatch,
                    smsBody = text
                ),
                model = "offline-engine"
            )
        }

        // 4. Built-in System Apps (Settings, Camera, Gallery)
        if (containsAny(lower, "settings", "setting", "सेटिंग्स", "सेटिंग")) {
            return BackendChatResponse(
                reply = pick(language, "Settings khol raha hoon.", "सेटिंग्स खोल रहा हूँ।", "Opening Settings."),
                intent = JarvisIntent.OPEN_SETTINGS,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        if (containsAny(lower, "camera", "photo khicho", "selfie", "कैमरा")) {
            return BackendChatResponse(
                reply = pick(language, "Camera open kar raha hoon.", "कैमरा खोल रहा हूँ।", "Opening Camera."),
                intent = JarvisIntent.OPEN_CAMERA,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        if (containsAny(lower, "gallery", "photos", "तस्वीरें", "गैलरी")) {
            return BackendChatResponse(
                reply = pick(language, "Gallery khol raha hoon.", "गैलरी खोल रहा हूँ।", "Opening Gallery."),
                intent = JarvisIntent.OPEN_GALLERY,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        // 5. Open Installed Apps
        val appKeywords = listOf(
            "whatsapp", "youtube", "chrome", "instagram", "maps", "google maps",
            "calculator", "clock", "play store", "spotify", "telegram", "gmail",
            "व्हाट्सएप", "यूट्यूब", "क्रोम"
        )
        val matchedApp = appKeywords.firstOrNull { lower.contains(it) }
        if (matchedApp != null || containsAny(lower, "open ", "kholo", "launch", "chalao", "खोलो")) {
            val appName = when (matchedApp) {
                "व्हाट्सएप" -> "WhatsApp"
                "यूट्यूब" -> "YouTube"
                "क्रोम" -> "Chrome"
                null -> text.replace(Regex("(?i)(jarvis|open|launch|app|kholo|chalao|खोलो)"), "").trim()
                else -> matchedApp.replaceFirstChar { it.uppercase() }
            }
            if (appName.isNotBlank()) {
                return BackendChatResponse(
                    reply = pick(
                        language,
                        "$appName open karne ki koshish kar raha hoon.",
                        "$appName खोलने की कोशिश कर रहा हूँ।",
                        "Opening $appName."
                    ),
                    intent = JarvisIntent.OPEN_APP,
                    actionParams = ActionParams(targetApp = appName),
                    model = "offline-engine"
                )
            }
        }

        // 6. Reminders & Schedule
        if (containsAny(lower, "remind", "reminder", "alarm", "schedule", "yaad dilana", "रिमाइंडर", "याद")) {
            val timeMatch = Regex("\\b(\\d{1,2}(:\\d{2})?\\s?(am|pm|baje|बजे)?)\\b", RegexOption.IGNORE_CASE)
                .find(text)?.value?.trim() ?: "Today"
            val title = text
                .replace(Regex("(?i)(remind me|reminder|lagao|set|add|schedule|yaad dilana|at|on|ka|ki|के लिए|रिमाइंडर)"), "")
                .replace(timeMatch, "")
                .trim()
                .ifBlank { "Daily Reminder" }

            return BackendChatResponse(
                reply = pick(
                    language,
                    "Theek hai, '$title' ka reminder ($timeMatch) add kar diya hai.",
                    "ठीक है, '$title' का रिमाइंडर ($timeMatch) जोड़ दिया गया है।",
                    "Reminder '$title' scheduled for $timeMatch."
                ),
                intent = JarvisIntent.ADD_REMINDER,
                actionParams = ActionParams(reminderTitle = title, reminderTime = timeMatch),
                model = "offline-engine"
            )
        }

        // 7. Battery & Device Info
        if (containsAny(lower, "battery", "ram", "storage", "device", "phone info", "बैटरी", "रैम", "स्टोरेज")) {
            val chargingStr = if (telemetry.isCharging) "Charging" else "Not charging"
            return BackendChatResponse(
                reply = pick(
                    language,
                    "Battery ${telemetry.batteryPercent}% hai ($chargingStr). Free RAM ${telemetry.availableRamMb} MB aur free storage ${"%.1f".format(telemetry.freeStorageGb)} GB hai.",
                    "बैटरी ${telemetry.batteryPercent}% है। खाली रैम ${telemetry.availableRamMb} MB और स्टोरेज ${"%.1f".format(telemetry.freeStorageGb)} GB उपलब्ध है।",
                    "Battery is ${telemetry.batteryPercent}% ($chargingStr). ${telemetry.availableRamMb} MB RAM and ${"%.1f".format(telemetry.freeStorageGb)} GB storage free."
                ),
                intent = JarvisIntent.SHOW_DEVICE_INFO,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        // 8. Time & Date
        if (containsAny(lower, "time", "samay", "kitne baje", "date", "tarikh", "समय", "तारीख", "बजे")) {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
            return BackendChatResponse(
                reply = pick(
                    language,
                    "Abhi $timeStr ho rahe hain, aur aaj ki tarikh $dateStr hai.",
                    "अभी $timeStr बज रहे हैं और आज की तारीख $dateStr है।",
                    "It is currently $timeStr on $dateStr."
                ),
                intent = JarvisIntent.NONE,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        // 9. Hands-Free & Screen Touch Mode
        if (containsAny(lower, "hands free", "hands-free", "hand free", "handfree", "screen touch", "touch mode", "हैंड्स फ्री")) {
            val turnOff = containsAny(lower, "off", "band", "stop", "touch", "बंद", "टच")
            return BackendChatResponse(
                reply = if (turnOff) {
                    pick(
                        language,
                        "Screen Touch mode active kar diya hai. Baat karne ke liye Arc Core tap ya hold karein.",
                        "स्क्रीन टच मोड चालू कर दिया गया है। बोलने के लिए आर्क कोर को टैप या होल्ड करें।",
                        "Switched to Screen Touch mode. Tap or hold the Arc Core to speak."
                    )
                } else {
                    pick(
                        language,
                        "Hands-Free mode active kar diya hai. Main lagataar aapki aawaz sununga.",
                        "हैंड्स-फ्री मोड चालू कर दिया गया है। अब मैं लगातार आपकी आवाज़ सुनूँगा।",
                        "Hands-Free mode activated. I will listen continuously after every reply."
                    )
                },
                intent = if (turnOff) JarvisIntent.HANDS_FREE_OFF else JarvisIntent.HANDS_FREE_ON,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        // 10. Clear Chat
        if (containsAny(lower, "clear chat", "clear history", "history saaf", "चैट साफ")) {
            return BackendChatResponse(
                reply = pick(
                    language,
                    "Chat history clear kar di gayi hai.",
                    "चैट इतिहास साफ़ कर दिया गया है।",
                    "Conversation history cleared."
                ),
                intent = JarvisIntent.CLEAR_HISTORY,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        // 11. Simple Greetings / Help fallback
        if (containsAny(lower, "hello", "hi", "namaste", "jarvis", "help", "madad", "नमस्ते", "मदद")) {
            return BackendChatResponse(
                reply = pick(
                    language,
                    "Namaste! Main JARVIS hoon. Offline mode mein aap flashlight, apps, camera, settings, battery info aur reminders chala sakte hain.",
                    "नमस्ते! मैं जार्विस हूँ। ऑफलाइन मोड में आप टॉर्च, ऐप्स, कैमरा, बैटरी जानकारी और रिमाइंडर उपयोग कर सकते हैं।",
                    "Hello! I am JARVIS. In offline mode I can control flashlight, open apps, check battery, and manage reminders."
                ),
                intent = JarvisIntent.NONE,
                actionParams = ActionParams(),
                model = "offline-engine"
            )
        }

        return BackendChatResponse(
            reply = pick(
                language,
                "Abhi offline mode chal raha hai. Basic commands jaise 'torch on', 'battery kitni hai', 'camera kholo', ya 'reminder lagao' try karein.",
                "अभी ऑफलाइन मोड सक्रिय है। कृपया 'टॉर्च चालू करो', 'बैटरी कितनी है', 'कैमरा खोलो' या 'रिमाइंडर लगाओ' बोलें।",
                "Offline mode is active. Try local commands like 'torch on', 'battery status', 'open camera', or 'set reminder'."
            ),
            intent = JarvisIntent.NONE,
            actionParams = ActionParams(),
            model = "offline-engine"
        )
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun pick(language: JarvisLanguage, hinglish: String, hindi: String, english: String): String {
        return when (language) {
            JarvisLanguage.HINGLISH -> hinglish
            JarvisLanguage.HINDI -> hindi
            JarvisLanguage.ENGLISH -> english
        }
    }
}
