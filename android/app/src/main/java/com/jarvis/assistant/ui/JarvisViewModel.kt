package com.jarvis.assistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.device.DeviceTelemetryProvider
import com.jarvis.assistant.device.FlashlightController
import com.jarvis.assistant.device.SystemIntentHelper
import com.jarvis.assistant.model.BackendChatResponse
import com.jarvis.assistant.model.ChatMessage
import com.jarvis.assistant.model.DeviceTelemetry
import com.jarvis.assistant.model.InteractionMode
import com.jarvis.assistant.model.JarvisIntent
import com.jarvis.assistant.model.JarvisLanguage
import com.jarvis.assistant.model.PendingConfirmation
import com.jarvis.assistant.model.ReminderItem
import com.jarvis.assistant.network.GeminiBackendClient
import com.jarvis.assistant.offline.OfflineCommandEngine
import com.jarvis.assistant.reminders.ReminderRepository
import com.jarvis.assistant.speech.SpeechAndTtsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryProvider = DeviceTelemetryProvider(application)
    private val flashlightController = FlashlightController(application)
    private val systemIntentHelper = SystemIntentHelper(application)
    private val reminderRepository = ReminderRepository(application)
    private val offlineEngine = OfflineCommandEngine()
    private val backendClient = GeminiBackendClient()
    val speechManager = SpeechAndTtsManager(application)

    private val _language = MutableStateFlow(JarvisLanguage.HINGLISH)
    val language: StateFlow<JarvisLanguage> = _language.asStateFlow()

    private val _interactionMode = MutableStateFlow(InteractionMode.SCREEN_TOUCH)
    val interactionMode: StateFlow<InteractionMode> = _interactionMode.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                isUser = false,
                text = "Namaste! Main JARVIS hoon. Screen Touch ya Hands-Free mode chunein aur Hindi ya Hinglish mein baat karein.",
                timestamp = nowLabel()
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _telemetry = MutableStateFlow(telemetryProvider.readSnapshot())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _reminders = MutableStateFlow(reminderRepository.loadAll())
    val reminders: StateFlow<List<ReminderItem>> = _reminders.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _autoListenTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val autoListenTrigger: SharedFlow<Unit> = _autoListenTrigger.asSharedFlow()

    val isOnline = telemetryProvider.isOnline
    val networkLabel = telemetryProvider.networkLabel
    val isTorchSupported = flashlightController.isSupported
    val isTorchOn = flashlightController.isTorchOn
    val isListening = speechManager.isListening
    val isSpeaking = speechManager.isSpeaking
    val isTtsMuted = speechManager.isTtsMuted
    val partialTranscript = speechManager.partialTranscript

    init {
        telemetryProvider.startMonitoring()
    }

    fun refreshTelemetry() {
        _telemetry.value = telemetryProvider.readSnapshot()
    }

    fun setLanguage(lang: JarvisLanguage) {
        _language.value = lang
        speechManager.configureTtsLocale(lang)
    }

    fun setInteractionMode(mode: InteractionMode) {
        _interactionMode.value = mode
        if (mode == InteractionMode.SCREEN_TOUCH) {
            speechManager.stopListening()
        } else {
            scheduleAutoListen(delayMs = 250L)
        }
    }

    fun markHandsFreePendingPermission() {
        _interactionMode.value = InteractionMode.HANDS_FREE
    }

    fun onVoiceError(message: String, canAutoRetry: Boolean) {
        if (_interactionMode.value == InteractionMode.HANDS_FREE && canAutoRetry) {
            scheduleAutoListen(delayMs = 700L)
        } else {
            _statusBanner.value = message
        }
    }

    fun onPermissionDeniedForHandsFree() {
        _interactionMode.value = InteractionMode.SCREEN_TOUCH
        _statusBanner.value = "Microphone permission denied. Screen Touch aur text input use karein."
    }

    private fun scheduleAutoListen(delayMs: Long) {
        if (_interactionMode.value != InteractionMode.HANDS_FREE) return
        if (_pendingConfirmation.value != null || _isThinking.value) return
        viewModelScope.launch {
            delay(delayMs)
            if (_interactionMode.value == InteractionMode.HANDS_FREE &&
                _pendingConfirmation.value == null &&
                !_isThinking.value &&
                !isListening.value
            ) {
                _autoListenTrigger.tryEmit(Unit)
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun notifyBanner(message: String) {
        _statusBanner.value = message
    }

    fun submitQuery(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty() || _isThinking.value) return

        refreshTelemetry()
        appendMessage(ChatMessage(isUser = true, text = text, timestamp = nowLabel()))

        viewModelScope.launch {
            _isThinking.value = true
            val currentTelemetry = _telemetry.value
            val online = isOnline.value

            val result = if (online) {
                backendClient.sendChat(
                    message = text,
                    language = _language.value,
                    history = _messages.value,
                    telemetry = currentTelemetry,
                    flashlightOn = isTorchOn.value,
                    remindersCount = _reminders.value.size
                )
            } else {
                Result.success(offlineEngine.process(text, _language.value, currentTelemetry))
            }

            val resolved = result.getOrElse { err ->
                val fallback = offlineEngine.process(text, _language.value, currentTelemetry)
                _statusBanner.value = "Online AI unavailable (${err.message ?: "offline"}). Local mode active."
                fallback
            }

            _isThinking.value = false
            handleResponse(resolved, isOffline = !online || resolved.model == "offline-engine")
        }
    }

    private fun handleResponse(response: BackendChatResponse, isOffline: Boolean) {
        var finalReply = response.reply

        when (response.intent) {
            JarvisIntent.FLASHLIGHT_ON -> {
                flashlightController.setTorch(true).onFailure { err ->
                    finalReply = err.message ?: "Flashlight is device par support nahi karta."
                }
            }

            JarvisIntent.FLASHLIGHT_OFF -> {
                flashlightController.setTorch(false).onFailure { err ->
                    finalReply = err.message ?: "Flashlight band nahi ho paaya."
                }
            }

            JarvisIntent.OPEN_SETTINGS -> {
                if (!systemIntentHelper.openSettings()) {
                    finalReply = "Settings open nahi ho paaya."
                }
            }

            JarvisIntent.OPEN_CAMERA -> {
                if (!systemIntentHelper.openCamera()) {
                    finalReply = "Camera app nahi mila ya open nahi ho paaya."
                }
            }

            JarvisIntent.OPEN_GALLERY -> {
                if (!systemIntentHelper.openGallery()) {
                    finalReply = "Gallery app open nahi ho paaya."
                }
            }

            JarvisIntent.OPEN_APP -> {
                val target = response.actionParams.targetApp
                systemIntentHelper.openInstalledApp(target).onFailure {
                    finalReply = "$target is phone mein install nahi mila."
                }
            }

            JarvisIntent.PREPARE_CALL -> {
                speechManager.stopListening()
                _pendingConfirmation.value = PendingConfirmation.CallConfirmation(
                    contactName = response.actionParams.contactName.ifBlank { "Phone Call" },
                    phoneNumber = response.actionParams.phoneNumber
                )
            }

            JarvisIntent.PREPARE_SMS -> {
                speechManager.stopListening()
                _pendingConfirmation.value = PendingConfirmation.SmsConfirmation(
                    contactName = response.actionParams.contactName.ifBlank { "SMS Recipient" },
                    phoneNumber = response.actionParams.phoneNumber,
                    messageBody = response.actionParams.smsBody
                )
            }

            JarvisIntent.ADD_REMINDER -> {
                val title = response.actionParams.reminderTitle.ifBlank { "Daily Reminder" }
                val time = response.actionParams.reminderTime.ifBlank { "Today" }
                _reminders.value = reminderRepository.addReminder(title, time)
            }

            JarvisIntent.SHOW_DEVICE_INFO -> {
                refreshTelemetry()
            }

            JarvisIntent.HANDS_FREE_ON -> {
                _interactionMode.value = InteractionMode.HANDS_FREE
            }

            JarvisIntent.HANDS_FREE_OFF -> {
                _interactionMode.value = InteractionMode.SCREEN_TOUCH
                speechManager.stopListening()
            }

            JarvisIntent.CLEAR_HISTORY -> {
                clearHistory()
                return
            }

            JarvisIntent.NONE -> Unit
        }

        appendMessage(
            ChatMessage(
                isUser = false,
                text = finalReply,
                timestamp = nowLabel(),
                isOfflineReply = isOffline
            )
        )

        speechManager.speak(finalReply, _language.value) {
            if (_interactionMode.value == InteractionMode.HANDS_FREE && _pendingConfirmation.value == null) {
                scheduleAutoListen(delayMs = 350L)
            }
        }
    }

    fun requestCallConfirmation(contactName: String = "Dialer", phoneNumber: String = "") {
        speechManager.stopListening()
        _pendingConfirmation.value = PendingConfirmation.CallConfirmation(contactName, phoneNumber)
    }

    fun requestSmsConfirmation(contactName: String = "Messages", phoneNumber: String = "", body: String = "") {
        speechManager.stopListening()
        _pendingConfirmation.value = PendingConfirmation.SmsConfirmation(contactName, phoneNumber, body)
    }

    fun cancelConfirmation() {
        _pendingConfirmation.value = null
        val cancelText = "Theek hai, action cancel kar diya gaya hai."
        appendMessage(
            ChatMessage(
                isUser = false,
                text = cancelText,
                timestamp = nowLabel(),
                isOfflineReply = true
            )
        )
        speechManager.speak(cancelText, _language.value) {
            if (_interactionMode.value == InteractionMode.HANDS_FREE) {
                scheduleAutoListen(delayMs = 450L)
            }
        }
    }

    fun confirmAndExecutePending(phoneOverride: String, bodyOverride: String) {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null

        val status = when (pending) {
            is PendingConfirmation.CallConfirmation -> {
                systemIntentHelper.executeConfirmedCall(phoneOverride.trim())
            }
            is PendingConfirmation.SmsConfirmation -> {
                systemIntentHelper.executeConfirmedSms(phoneOverride.trim(), bodyOverride.trim())
            }
        }
        appendMessage(ChatMessage(isUser = false, text = status, timestamp = nowLabel(), isOfflineReply = true))
        speechManager.speak(status, _language.value) {
            if (_interactionMode.value == InteractionMode.HANDS_FREE && _pendingConfirmation.value == null) {
                scheduleAutoListen(delayMs = 500L)
            }
        }
    }

    fun toggleTorchManual() {
        val target = !isTorchOn.value
        flashlightController.setTorch(target).onFailure { err ->
            _statusBanner.value = err.message ?: "Flashlight unavailable."
        }
    }

    fun openSystemShortcut(shortcut: String) {
        when (shortcut) {
            "settings" -> systemIntentHelper.openSettings()
            "camera" -> systemIntentHelper.openCamera()
            "gallery" -> systemIntentHelper.openGallery()
            "phone" -> requestCallConfirmation("Phone Call", "")
            "messages" -> requestSmsConfirmation("Send SMS", "", "")
        }
    }

    fun addManualReminder(title: String, time: String) {
        if (title.isBlank()) return
        _reminders.value = reminderRepository.addReminder(title, time)
    }

    fun toggleReminder(id: Long) {
        _reminders.value = reminderRepository.toggleDone(id)
    }

    fun deleteReminder(id: Long) {
        _reminders.value = reminderRepository.deleteReminder(id)
    }

    fun clearHistory() {
        speechManager.stopSpeaking()
        _messages.value = listOf(
            ChatMessage(
                isUser = false,
                text = "Chat history saaf ho gayi hai. Main nayi baat-cheet ke liye ready hoon.",
                timestamp = nowLabel(),
                isOfflineReply = true
            )
        )
    }

    private fun appendMessage(msg: ChatMessage) {
        // Cap in-memory chat list at 60 items to stay lean on 2GB RAM devices
        _messages.value = (_messages.value + msg).takeLast(60)
    }

    private fun nowLabel(): String {
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
    }

    override fun onCleared() {
        super.onCleared()
        telemetryProvider.stopMonitoring()
        flashlightController.release()
        speechManager.release()
    }
}
