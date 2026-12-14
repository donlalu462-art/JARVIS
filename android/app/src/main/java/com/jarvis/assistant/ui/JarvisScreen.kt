package com.jarvis.assistant.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.model.ChatMessage
import com.jarvis.assistant.model.DeviceTelemetry
import com.jarvis.assistant.model.InteractionMode
import com.jarvis.assistant.model.JarvisLanguage
import com.jarvis.assistant.model.PendingConfirmation
import com.jarvis.assistant.model.ReminderItem
import com.jarvis.assistant.ui.theme.JarvisColors

@Composable
fun JarvisScreen(
    viewModel: JarvisViewModel,
    onRequestMic: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onModeChanged: (InteractionMode) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onConfirmCallWithPermission: (String) -> Unit,
    onConfirmSmsWithPermission: (String, String) -> Unit
) {
    val language by viewModel.language.collectAsState()
    val interactionMode by viewModel.interactionMode.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val networkLabel by viewModel.networkLabel.collectAsState()
    val isTorchSupported by viewModel.isTorchSupported.collectAsState()
    val isTorchOn by viewModel.isTorchOn.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val isThinking by viewModel.isThinking.collectAsState()
    val isTtsMuted by viewModel.isTtsMuted.collectAsState()
    val partialTranscript by viewModel.partialTranscript.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) }
    var inputText by remember { mutableStateOf("") }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Scaffold(
        containerColor = JarvisColors.Background,
        topBar = {
            JarvisTopHud(
                isOnline = isOnline,
                networkLabel = networkLabel,
                batteryPercent = telemetry.batteryPercent,
                language = language,
                interactionMode = interactionMode,
                isTtsMuted = isTtsMuted,
                onLanguageSelected = { viewModel.setLanguage(it) },
                onModeSelected = onModeChanged,
                onToggleMute = { viewModel.speechManager.toggleMute() },
                onClearChat = { viewModel.clearHistory() }
            )
        },
        bottomBar = {
            JarvisBottomTabs(
                activeTab = activeTab,
                remindersCount = reminders.count { !it.isDone },
                onSelectTab = {
                    activeTab = it
                    if (it == 2) viewModel.refreshTelemetry()
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(JarvisColors.Background)
                // Screen Touch horizontal swipe between Assistant / Schedule / Device tabs
                .pointerInput(activeTab) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        },
                        onDragEnd = {
                            if (dragAccumulator < -120f && activeTab < 2) {
                                activeTab += 1
                                if (activeTab == 2) viewModel.refreshTelemetry()
                            } else if (dragAccumulator > 120f && activeTab > 0) {
                                activeTab -= 1
                            }
                            dragAccumulator = 0f
                        }
                    )
                }
        ) {
            if (statusBanner != null) {
                Surface(
                    color = JarvisColors.SurfaceAlt,
                    border = BorderStroke(1.dp, JarvisColors.OfflineAmber.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = JarvisColors.OfflineAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusBanner.orEmpty(),
                            color = JarvisColors.TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissBanner() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss",
                                tint = JarvisColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> AssistantTab(
                    messages = messages,
                    isOnline = isOnline,
                    interactionMode = interactionMode,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isThinking = isThinking,
                    partialTranscript = partialTranscript,
                    isTorchOn = isTorchOn,
                    isTorchSupported = isTorchSupported,
                    inputText = inputText,
                    onInputChange = { inputText = it },
                    onSend = {
                        viewModel.submitQuery(inputText)
                        inputText = ""
                    },
                    onMicTap = onRequestMic,
                    onInterruptAndListen = onInterruptAndListen,
                    onToggleTorch = { viewModel.toggleTorchManual() },
                    onShortcut = { viewModel.openSystemShortcut(it) }
                )

                1 -> ScheduleTab(
                    reminders = reminders,
                    onAddReminder = { title, time ->
                        onRequestNotificationPermission()
                        viewModel.addManualReminder(title, time)
                    },
                    onToggleDone = { viewModel.toggleReminder(it) },
                    onDelete = { viewModel.deleteReminder(it) }
                )

                2 -> DeviceInfoTab(
                    telemetry = telemetry,
                    isOnline = isOnline,
                    networkLabel = networkLabel,
                    isTorchSupported = isTorchSupported,
                    isTorchOn = isTorchOn,
                    onRefresh = { viewModel.refreshTelemetry() },
                    onToggleTorch = { viewModel.toggleTorchManual() },
                    onOpenSettings = { viewModel.openSystemShortcut("settings") }
                )
            }
        }
    }

    pendingConfirmation?.let { pending ->
        ConfirmationSafetyDialog(
            pending = pending,
            onDismiss = { viewModel.cancelConfirmation() },
            onConfirm = { number, body ->
                when (pending) {
                    is PendingConfirmation.CallConfirmation -> onConfirmCallWithPermission(number)
                    is PendingConfirmation.SmsConfirmation -> onConfirmSmsWithPermission(number, body)
                }
            }
        )
    }
}

@Composable
private fun JarvisTopHud(
    isOnline: Boolean,
    networkLabel: String,
    batteryPercent: Int,
    language: JarvisLanguage,
    interactionMode: InteractionMode,
    isTtsMuted: Boolean,
    onLanguageSelected: (JarvisLanguage) -> Unit,
    onModeSelected: (InteractionMode) -> Unit,
    onToggleMute: () -> Unit,
    onClearChat: () -> Unit
) {
    Surface(
        color = JarvisColors.Surface,
        border = BorderStroke(1.dp, JarvisColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "J.A.R.V.I.S",
                        color = JarvisColors.CyanPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.2.sp
                    )
                    Text(
                        text = "${if (isOnline) "Online · $networkLabel" else "Offline Mode"} · Battery $batteryPercent%",
                        color = if (isOnline) JarvisColors.OnlineGreen else JarvisColors.OfflineAmber,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TextButton(onClick = onToggleMute) {
                    Text(
                        text = if (isTtsMuted) "Voice Off" else "Hindi Voice",
                        color = if (isTtsMuted) JarvisColors.TextMuted else JarvisColors.CyanPrimary,
                        fontSize = 12.sp
                    )
                }

                IconButton(onClick = onClearChat) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Clear chat history",
                        tint = JarvisColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                // Language Selector
                JarvisLanguage.entries.forEach { lang ->
                    val selected = lang == language
                    Surface(
                        color = if (selected) JarvisColors.CyanPrimary.copy(alpha = 0.16f) else JarvisColors.SurfaceAlt,
                        border = BorderStroke(
                            1.dp,
                            if (selected) JarvisColors.CyanPrimary else JarvisColors.Border
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onLanguageSelected(lang) }
                    ) {
                        Text(
                            text = lang.label,
                            color = if (selected) JarvisColors.CyanPrimary else JarvisColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Screen Touch vs Hands-Free Mode Selector
                InteractionMode.entries.forEach { mode ->
                    val selected = mode == interactionMode
                    val activeColor = if (mode == InteractionMode.HANDS_FREE) JarvisColors.OnlineGreen else JarvisColors.CyanPrimary
                    Surface(
                        color = if (selected) activeColor.copy(alpha = 0.18f) else JarvisColors.SurfaceAlt,
                        border = BorderStroke(
                            1.dp,
                            if (selected) activeColor else JarvisColors.Border
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onModeSelected(mode) }
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) activeColor else JarvisColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantTab(
    messages: List<ChatMessage>,
    isOnline: Boolean,
    interactionMode: InteractionMode,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    partialTranscript: String,
    isTorchOn: Boolean,
    isTorchSupported: Boolean,
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicTap: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onToggleTorch: () -> Unit,
    onShortcut: (String) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Futuristic Arc Reactor Core Stage with Tap, Long-Press & Double-Tap Screen Touch
        ArcReactorHudStage(
            isOnline = isOnline,
            interactionMode = interactionMode,
            isListening = isListening,
            isSpeaking = isSpeaking,
            isThinking = isThinking,
            partialTranscript = partialTranscript,
            onCoreTap = onMicTap,
            onCoreLongPress = onInterruptAndListen,
            onCoreDoubleTap = onInterruptAndListen
        )

        // Screen Touch Quick Hardware & App Intents Strip (48dp touch targets)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            QuickChip(
                label = if (!isTorchSupported) "Flash N/A" else if (isTorchOn) "Torch ON" else "Torch OFF",
                highlighted = isTorchOn,
                onClick = onToggleTorch
            )
            QuickChip("Settings", false) { onShortcut("settings") }
            QuickChip("Camera", false) { onShortcut("camera") }
            QuickChip("Gallery", false) { onShortcut("gallery") }
            QuickChip("Phone", false) { onShortcut("phone") }
            QuickChip("Messages", false) { onShortcut("messages") }
        }

        // Chat Feed
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(msg)
            }
            if (isThinking) {
                item {
                    Text(
                        text = "JARVIS soch raha hai...",
                        color = JarvisColors.CyanPrimary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }
        }

        // Bottom Text Command Bar
        Surface(
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            "Puchhein ya command dein...",
                            color = JarvisColors.TextMuted,
                            fontSize = 14.sp
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisColors.CyanPrimary,
                        unfocusedBorderColor = JarvisColors.Border,
                        focusedTextColor = JarvisColors.TextPrimary,
                        unfocusedTextColor = JarvisColors.TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onSend,
                    enabled = inputText.isNotBlank() && !isThinking
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (inputText.isNotBlank()) JarvisColors.CyanPrimary else JarvisColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ArcReactorHudStage(
    isOnline: Boolean,
    interactionMode: InteractionMode,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    partialTranscript: String,
    onCoreTap: () -> Unit,
    onCoreLongPress: () -> Unit,
    onCoreDoubleTap: () -> Unit
) {
    val active = isListening || isThinking || isSpeaking
    val isHandsFree = interactionMode == InteractionMode.HANDS_FREE
    val transition = rememberInfiniteTransition(label = "jarvis_hud")

    val cwAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 3600 else 14000, easing = LinearEasing)
        ),
        label = "cw_angle"
    )

    val ccwAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 2600 else 9500, easing = LinearEasing)
        ),
        label = "ccw_angle"
    )

    val pulseAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val ringAccent = when {
        isHandsFree && !isThinking -> JarvisColors.OnlineGreen
        !isOnline && !active -> JarvisColors.OfflineAmber
        else -> JarvisColors.CyanPrimary
    }

    val stateLabel = when {
        isHandsFree && isListening -> "HANDS-FREE · LISTENING"
        isHandsFree && isSpeaking -> "HANDS-FREE · SPEAKING"
        isHandsFree -> "HANDS-FREE · AUTO LOOP"
        isListening -> "TOUCH · LISTENING"
        isThinking -> "PROCESSING · GEMINI AI"
        isOnline -> "SCREEN TOUCH · TAP OR HOLD"
        else -> "OFFLINE · TAP OR HOLD CORE"
    }

    Surface(
        color = Color(0xFF060910),
        border = BorderStroke(1.dp, if (isHandsFree) JarvisColors.OnlineGreen.copy(alpha = 0.5f) else JarvisColors.Border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Precision Corner Reticles drawn in lightweight Canvas
            Canvas(modifier = Modifier.matchParentSize()) {
                val len = 14.dp.toPx()
                val stroke = 1.5.dp.toPx()
                val reticleColor = ringAccent.copy(alpha = 0.45f)

                drawLine(reticleColor, Offset(8f, 8f), Offset(8f + len, 8f), stroke)
                drawLine(reticleColor, Offset(8f, 8f), Offset(8f, 8f + len), stroke)

                drawLine(reticleColor, Offset(size.width - 8f, 8f), Offset(size.width - 8f - len, 8f), stroke)
                drawLine(reticleColor, Offset(size.width - 8f, 8f), Offset(size.width - 8f, 8f + len), stroke)

                drawLine(reticleColor, Offset(8f, size.height - 8f), Offset(8f + len, size.height - 8f), stroke)
                drawLine(reticleColor, Offset(8f, size.height - 8f), Offset(8f, size.height - 8f - len), stroke)

                drawLine(reticleColor, Offset(size.width - 8f, size.height - 8f), Offset(size.width - 8f - len, size.height - 8f), stroke)
                drawLine(reticleColor, Offset(size.width - 8f, size.height - 8f), Offset(size.width - 8f, size.height - 8f - len), stroke)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Interactive Arc Reactor Core supporting Tap, Long-Press, and Double-Tap
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onCoreTap() },
                                onLongPress = { onCoreLongPress() },
                                onDoubleTap = { onCoreDoubleTap() }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.size(82.dp)) {
                        drawCircle(
                            color = ringAccent.copy(alpha = 0.16f),
                            radius = size.minDimension * 0.48f,
                            style = Stroke(
                                width = 1.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f))
                            )
                        )

                        rotate(cwAngle) {
                            drawArc(
                                color = ringAccent.copy(alpha = if (active) pulseAlpha else 0.7f),
                                startAngle = 0f,
                                sweepAngle = 110f,
                                useCenter = false,
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringAccent.copy(alpha = if (active) pulseAlpha else 0.7f),
                                startAngle = 180f,
                                sweepAngle = 110f,
                                useCenter = false,
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                            )
                        }

                        rotate(ccwAngle) {
                            drawArc(
                                color = JarvisColors.CyanDeep.copy(alpha = 0.85f),
                                startAngle = 45f,
                                sweepAngle = 80f,
                                useCenter = false,
                                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                                topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
                                size = size * 0.72f
                            )
                            drawArc(
                                color = JarvisColors.CyanDeep.copy(alpha = 0.85f),
                                startAngle = 225f,
                                sweepAngle = 80f,
                                useCenter = false,
                                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                                topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
                                size = size * 0.72f
                            )
                        }

                        drawCircle(
                            color = if (active) ringAccent else JarvisColors.SurfaceAlt,
                            radius = size.minDimension * 0.21f
                        )
                        drawCircle(
                            color = ringAccent,
                            radius = size.minDimension * 0.21f,
                            style = Stroke(width = 2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stateLabel,
                        color = ringAccent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.0.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                            isHandsFree -> "Bina screen chhuye bolein · Tap core to pause"
                            isListening -> "Hindi ya Hinglish mein bolein..."
                            else -> "Tap ya Hold to Talk · Double-tap interrupt · Swipe tabs"
                        },
                        color = JarvisColors.TextPrimary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, highlighted: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (highlighted) JarvisColors.CyanPrimary.copy(alpha = 0.2f) else JarvisColors.Surface,
        border = BorderStroke(1.dp, if (highlighted) JarvisColors.CyanPrimary else JarvisColors.Border),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (highlighted) JarvisColors.CyanPrimary else JarvisColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage) {
    Row(
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (msg.isUser) JarvisColors.CyanDeep.copy(alpha = 0.35f) else JarvisColors.Surface,
            border = BorderStroke(
                1.dp,
                if (msg.isUser) JarvisColors.CyanPrimary.copy(alpha = 0.5f) else JarvisColors.Border
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = msg.text,
                    color = JarvisColors.TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (msg.isUser) "You · ${msg.timestamp}"
                    else if (msg.isOfflineReply) "JARVIS Offline · ${msg.timestamp}"
                    else "JARVIS AI · ${msg.timestamp}",
                    color = JarvisColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ScheduleTab(
    reminders: List<ReminderItem>,
    onAddReminder: (String, String) -> Unit,
    onToggleDone: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("08:00 AM") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Text(
            text = "Daily Schedule & Reminders",
            color = JarvisColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Kaam ya reminder likhein...", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                value = time,
                onValueChange = { time = it },
                placeholder = { Text("Time", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                if (title.isNotBlank()) {
                    onAddReminder(title, time)
                    title = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.CyanPrimary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = JarvisColors.Background)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Reminder", color = JarvisColors.Background, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (reminders.isEmpty()) {
            Text(
                text = "Koi reminder set nahi hai. Bolkar ya type karke reminder add karein.",
                color = JarvisColors.TextMuted,
                fontSize = 13.sp
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders, key = { it.id }) { item ->
                    Surface(
                        color = JarvisColors.Surface,
                        border = BorderStroke(1.dp, JarvisColors.Border),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { onToggleDone(item.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = if (item.isDone) JarvisColors.TextMuted else JarvisColors.TextPrimary,
                                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = item.timeLabel,
                                    color = JarvisColors.CyanPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete reminder",
                                    tint = JarvisColors.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoTab(
    telemetry: DeviceTelemetry,
    isOnline: Boolean,
    networkLabel: String,
    isTorchSupported: Boolean,
    isTorchOn: Boolean,
    onRefresh: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ramPct = if (telemetry.totalRamMb > 0) {
        telemetry.availableRamMb.toFloat() / telemetry.totalRamMb.toFloat()
    } else 0f
    val storagePct = if (telemetry.totalStorageGb > 0f) {
        telemetry.freeStorageGb / telemetry.totalStorageGb
    } else 0f

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Device Diagnostics",
                color = JarvisColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = JarvisColors.CyanPrimary)
            }
        }

        // Radial Arc Telemetry Gauges
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            RadialTelemetryCard(
                label = "Battery",
                value = "${telemetry.batteryPercent}%",
                fraction = telemetry.batteryPercent / 100f,
                accent = if (telemetry.isCharging) JarvisColors.OnlineGreen else JarvisColors.CyanPrimary,
                modifier = Modifier.weight(1f)
            )
            RadialTelemetryCard(
                label = "RAM Free",
                value = "${telemetry.availableRamMb}M",
                fraction = ramPct,
                accent = JarvisColors.CyanPrimary,
                modifier = Modifier.weight(1f)
            )
            RadialTelemetryCard(
                label = "Storage",
                value = "${"%.1f".format(telemetry.freeStorageGb)}G",
                fraction = storagePct,
                accent = JarvisColors.CyanPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        InfoRow("Model", telemetry.deviceModel)
        InfoRow("Android OS", "Android ${telemetry.androidVersion} (API ${telemetry.sdkInt})")
        InfoRow("Battery", "${telemetry.batteryPercent}% · ${if (telemetry.isCharging) "Charging" else "Discharging"} · ${telemetry.batteryTempC}°C")
        InfoRow("Memory (RAM)", "${telemetry.availableRamMb} MB free / ${telemetry.totalRamMb} MB total")
        InfoRow("Storage", "${"%.1f".format(telemetry.freeStorageGb)} GB free / ${"%.1f".format(telemetry.totalStorageGb)} GB total")
        InfoRow("Connection", if (isOnline) "Online ($networkLabel)" else "Offline Mode")
        InfoRow("Flashlight", if (!isTorchSupported) "Not supported on device" else if (isTorchOn) "Active (ON)" else "Ready (OFF)")

        Spacer(modifier = Modifier.height(4.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onToggleTorch,
                enabled = isTorchSupported,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isTorchOn) "Turn Torch OFF" else "Turn Torch ON")
            }
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.CyanPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Text("Open Settings", color = JarvisColors.Background)
            }
        }
    }
}

@Composable
private fun RadialTelemetryCard(
    label: String,
    value: String,
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Surface(
        color = JarvisColors.Surface,
        border = BorderStroke(1.dp, JarvisColors.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                Canvas(modifier = Modifier.size(52.dp)) {
                    drawArc(
                        color = JarvisColors.Border,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5f)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * clamped,
                        useCenter = false,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = value,
                    color = JarvisColors.TextPrimary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = label, color = JarvisColors.TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Surface(
        color = JarvisColors.Surface,
        border = BorderStroke(1.dp, JarvisColors.Border),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(text = label, color = JarvisColors.TextMuted, fontSize = 13.sp)
            Text(
                text = value,
                color = JarvisColors.TextPrimary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ConfirmationSafetyDialog(
    pending: PendingConfirmation,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val initialNumber = when (pending) {
        is PendingConfirmation.CallConfirmation -> pending.phoneNumber
        is PendingConfirmation.SmsConfirmation -> pending.phoneNumber
    }
    val initialBody = when (pending) {
        is PendingConfirmation.CallConfirmation -> ""
        is PendingConfirmation.SmsConfirmation -> pending.messageBody
    }

    var phoneNumber by remember(pending) { mutableStateOf(initialNumber) }
    var smsBody by remember(pending) { mutableStateOf(initialBody) }

    val isCall = pending is PendingConfirmation.CallConfirmation

    AlertDialog(
        containerColor = JarvisColors.Surface,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isCall) Icons.Filled.Call else Icons.Filled.Email,
                contentDescription = null,
                tint = JarvisColors.CyanPrimary
            )
        },
        title = {
            Text(
                text = if (isCall) "Confirm Phone Call" else "Confirm Send SMS",
                color = JarvisColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isCall) {
                        "JARVIS bina aapki permission ke call nahi lagayega. Kripya number check karein:"
                    } else {
                        "JARVIS bina confirmation ke SMS nahi bhejega. Kripya details verify karein:"
                    },
                    color = JarvisColors.TextMuted,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone Number") },
                    singleLine = true
                )
                if (!isCall) {
                    OutlinedTextField(
                        value = smsBody,
                        onValueChange = { smsBody = it },
                        label = { Text("Message Text") },
                        minLines = 2
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(phoneNumber, smsBody) },
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.CyanPrimary)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = JarvisColors.Background)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isCall) "Call Now" else "Send SMS",
                    color = JarvisColors.Background,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = JarvisColors.TextMuted)
            }
        }
    )
}

@Composable
private fun JarvisBottomTabs(
    activeTab: Int,
    remindersCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = JarvisColors.Surface,
        border = BorderStroke(1.dp, JarvisColors.Border)
    ) {
        Column {
            HorizontalDivider(color = JarvisColors.Border)
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                TabItem(
                    label = "Assistant",
                    selected = activeTab == 0,
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = { onSelectTab(0) }
                )
                TabItem(
                    label = if (remindersCount > 0) "Schedule ($remindersCount)" else "Schedule",
                    selected = activeTab == 1,
                    icon = Icons.Filled.Notifications,
                    onClick = { onSelectTab(1) }
                )
                TabItem(
                    label = "Device",
                    selected = activeTab == 2,
                    icon = Icons.Filled.Settings,
                    onClick = { onSelectTab(2) }
                )
            }
        }
    }
}

@Composable
private fun TabItem(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val color = if (selected) JarvisColors.CyanPrimary else JarvisColors.TextMuted
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
