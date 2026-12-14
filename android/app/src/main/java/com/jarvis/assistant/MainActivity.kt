package com.jarvis.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jarvis.assistant.model.InteractionMode
import com.jarvis.assistant.ui.JarvisScreen
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    private var pendingCallNumber: String? = null
    private var pendingSmsPair: Pair<String, String>? = null

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            viewModel.onPermissionDeniedForHandsFree()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.notifyBanner(
                "Notification permission off hai, phir bhi reminder aapke Schedule tab mein save ho gaya."
            )
        }
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        val number = pendingCallNumber.orEmpty()
        pendingCallNumber = null
        viewModel.confirmAndExecutePending(number, "")
    }

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        val (number, body) = pendingSmsPair ?: ("" to "")
        pendingSmsPair = null
        viewModel.confirmAndExecutePending(number, body)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            viewModel.autoListenTrigger.collect {
                ensureMicAndListen()
            }
        }

        setContent {
            JarvisTheme {
                JarvisScreen(
                    viewModel = viewModel,
                    onRequestMic = { handleMicTap() },
                    onInterruptAndListen = { handleInterruptAndListen() },
                    onModeChanged = { mode ->
                        if (mode == InteractionMode.HANDS_FREE) {
                            val hasMic = ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                viewModel.setInteractionMode(InteractionMode.HANDS_FREE)
                            } else {
                                viewModel.markHandsFreePendingPermission()
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            viewModel.setInteractionMode(InteractionMode.SCREEN_TOUCH)
                        }
                    },
                    onRequestNotificationPermission = { ensureNotificationPermission() },
                    onConfirmCallWithPermission = { number -> handleConfirmedCall(number) },
                    onConfirmSmsWithPermission = { number, body -> handleConfirmedSms(number, body) }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.speechManager.stopListening()
        if (viewModel.interactionMode.value == InteractionMode.HANDS_FREE) {
            viewModel.setInteractionMode(InteractionMode.SCREEN_TOUCH)
        }
    }

    private fun handleMicTap() {
        if (viewModel.isListening.value) {
            viewModel.speechManager.stopListening()
            if (viewModel.interactionMode.value == InteractionMode.HANDS_FREE) {
                viewModel.setInteractionMode(InteractionMode.SCREEN_TOUCH)
            }
            return
        }
        ensureMicAndListen()
    }

    private fun handleInterruptAndListen() {
        viewModel.speechManager.stopSpeaking()
        ensureMicAndListen()
    }

    private fun ensureMicAndListen() {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            startVoiceCapture()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceCapture() {
        viewModel.speechManager.startListening(
            language = viewModel.language.value,
            onResult = { spokenText ->
                viewModel.submitQuery(spokenText)
            },
            onError = { errMsg, canAutoRetry ->
                viewModel.onVoiceError(errMsg, canAutoRetry)
            }
        )
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun handleConfirmedCall(phoneNumber: String) {
        if (phoneNumber.isBlank()) {
            viewModel.confirmAndExecutePending("", "")
            return
        }
        val hasCall = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCall) {
            viewModel.confirmAndExecutePending(phoneNumber, "")
        } else {
            pendingCallNumber = phoneNumber
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    private fun handleConfirmedSms(phoneNumber: String, body: String) {
        if (phoneNumber.isBlank()) {
            viewModel.confirmAndExecutePending("", body)
            return
        }
        val hasSms = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasSms) {
            viewModel.confirmAndExecutePending(phoneNumber, body)
        } else {
            pendingSmsPair = phoneNumber to body
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        }
    }
}
