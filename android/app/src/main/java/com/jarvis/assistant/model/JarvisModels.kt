package com.jarvis.assistant.model

enum class JarvisLanguage(val code: String, val label: String, val speechLocale: String) {
    HINGLISH("hinglish", "Hinglish", "en-IN"),
    HINDI("hindi", "हिन्दी", "hi-IN"),
    ENGLISH("english", "English", "en-IN")
}

enum class InteractionMode(val label: String) {
    SCREEN_TOUCH("Screen Touch"),
    HANDS_FREE("Hands-Free")
}

enum class JarvisIntent {
    NONE,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    OPEN_APP,
    OPEN_SETTINGS,
    OPEN_CAMERA,
    OPEN_GALLERY,
    PREPARE_CALL,
    PREPARE_SMS,
    ADD_REMINDER,
    SHOW_DEVICE_INFO,
    HANDS_FREE_ON,
    HANDS_FREE_OFF,
    CLEAR_HISTORY;

    companion object {
        fun fromString(raw: String?): JarvisIntent {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NONE
        }
    }
}

data class ActionParams(
    val targetApp: String = "",
    val contactName: String = "",
    val phoneNumber: String = "",
    val smsBody: String = "",
    val reminderTitle: String = "",
    val reminderTime: String = ""
)

data class BackendChatResponse(
    val reply: String,
    val intent: JarvisIntent,
    val actionParams: ActionParams,
    val model: String = "gemini-4-hydrogen"
)

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val timestamp: String,
    val isOfflineReply: Boolean = false
)

sealed class PendingConfirmation {
    data class CallConfirmation(
        val contactName: String,
        val phoneNumber: String
    ) : PendingConfirmation()

    data class SmsConfirmation(
        val contactName: String,
        val phoneNumber: String,
        val messageBody: String
    ) : PendingConfirmation()
}

data class ReminderItem(
    val id: Long,
    val title: String,
    val timeLabel: String,
    val triggerAtMillis: Long,
    val isDone: Boolean = false
)

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val availableRamMb: Long = 0L,
    val totalRamMb: Long = 2048L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 16f,
    val deviceModel: String = "Android Device",
    val androidVersion: String = "9",
    val sdkInt: Int = 28,
    val isOnline: Boolean = false,
    val networkLabel: String = "Offline"
)
