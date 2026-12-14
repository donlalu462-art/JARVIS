import React, { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  BatteryCharging,
  BatteryMedium,
  Camera,
  Check,
  Flashlight,
  Hand,
  Image as ImageIcon,
  MessageSquare,
  Phone,
  Radio,
  Send,
  Settings,
  Trash2,
  Volume2,
  VolumeX,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import { JarvisHudCore, TelemetryArcGauge } from './JarvisHudCore';
import type {
  ChatMessage,
  DeviceState,
  InteractionMode,
  JarvisLanguage,
  PendingConfirmation,
} from '../types/jarvis';

interface AssistantWorkspaceProps {
  language: JarvisLanguage;
  onLanguageChange: (lang: JarvisLanguage) => void;
  interactionMode: InteractionMode;
  onInteractionModeChange: (mode: InteractionMode) => void;
  isOnlineMode: boolean;
  onToggleOnlineMode: (online: boolean) => void;
  isTtsMuted: boolean;
  onToggleTtsMute: () => void;
  messages: ChatMessage[];
  isThinking: boolean;
  isListening: boolean;
  isSpeaking: boolean;
  partialTranscript: string;
  noticeBanner: string | null;
  onDismissNotice: () => void;
  onMicTap: () => void;
  onHoldStart: () => void;
  onHoldEnd: () => void;
  onDoubleTapInterrupt: () => void;
  onSendMessage: (text: string) => void;
  onClearChat: () => void;
  device: DeviceState;
  onToggleFlashlight: () => void;
  onToggleFlashlightSupport: () => void;
  onToggleCharging: () => void;
  onSystemIntent: (target: string) => void;
  pendingConfirmation: PendingConfirmation | null;
  onCancelConfirmation: () => void;
  onConfirmAction: (phoneNumber: string, smsBody: string) => void;
}

const SAMPLE_PROMPTS: Record<JarvisLanguage, string[]> = {
  hinglish: [
    'Hands free mode on karo',
    'Torch on karo',
    'Battery aur RAM kitni hai?',
    'Subah 7 baje gym ka reminder lagao',
    'Mummy ko call lagao 9876543210',
  ],
  hindi: [
    'हैंड्स फ्री मोड चालू करो',
    'टॉर्च चालू करो',
    'बैटरी और रैम कितनी है?',
    'सुबह 8 बजे दवाई का रिमाइंडर लगाओ',
    'कैमरा खोलो',
  ],
  english: [
    'Enable hands free mode',
    'Turn flashlight on',
    'Check battery and RAM',
    'Remind me at 6 PM to study',
    'Prepare SMS to 9876543210',
  ],
};

export function AssistantWorkspace({
  language,
  onLanguageChange,
  interactionMode,
  onInteractionModeChange,
  isOnlineMode,
  onToggleOnlineMode,
  isTtsMuted,
  onToggleTtsMute,
  messages,
  isThinking,
  isListening,
  isSpeaking,
  partialTranscript,
  noticeBanner,
  onDismissNotice,
  onMicTap,
  onHoldStart,
  onHoldEnd,
  onDoubleTapInterrupt,
  onSendMessage,
  onClearChat,
  device,
  onToggleFlashlight,
  onToggleFlashlightSupport,
  onToggleCharging,
  onSystemIntent,
  pendingConfirmation,
  onCancelConfirmation,
  onConfirmAction,
}: AssistantWorkspaceProps) {
  const [inputText, setInputText] = useState('');
  const [confirmPhone, setConfirmPhone] = useState('');
  const [confirmBody, setConfirmBody] = useState('');
  const chatEndRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length, isThinking]);

  useEffect(() => {
    if (pendingConfirmation) {
      setConfirmPhone(pendingConfirmation.phoneNumber);
      setConfirmBody(pendingConfirmation.smsBody);
    }
  }, [pendingConfirmation]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim() || isThinking) return;
    onSendMessage(inputText);
    setInputText('');
  };

  const ramFreePercent = Math.round((device.availableRamMb / device.totalRamMb) * 100);
  const storageFreePercent = Math.round((device.freeStorageGb / device.totalStorageGb) * 100);

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
      {/* Main Conversational HUD Console */}
      <section className="lg:col-span-8 flex flex-col bg-[#0B111C] border border-slate-800/90 rounded-2xl overflow-hidden">
        {/* Top Controls Toolbar */}
        <div className="flex flex-wrap items-center justify-between gap-3 px-5 py-3.5 border-b border-slate-800/80 bg-[#0E1520]">
          <div className="flex flex-wrap items-center gap-2">
            {/* Screen Touch vs Hands-Free Mode Selector */}
            <div
              role="group"
              aria-label="Interaction mode"
              className="inline-flex items-center p-1 bg-[#070B12] border border-slate-800 rounded-lg"
            >
              <button
                type="button"
                onClick={() => onInteractionModeChange('touch')}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  interactionMode === 'touch'
                    ? 'bg-sky-500/20 text-sky-300'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <Hand className="w-3.5 h-3.5" />
                Screen Touch
              </button>
              <button
                type="button"
                onClick={() => onInteractionModeChange('hands_free')}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  interactionMode === 'hands_free'
                    ? 'bg-emerald-500/20 text-emerald-300'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <Radio className="w-3.5 h-3.5" />
                Hands-Free
              </button>
            </div>

            {/* Language Switcher */}
            <div
              role="group"
              aria-label="Assistant language"
              className="inline-flex items-center p-1 bg-[#070B12] border border-slate-800 rounded-lg"
            >
              {(
                [
                  { id: 'hinglish', label: 'Hinglish' },
                  { id: 'hindi', label: 'हिन्दी' },
                  { id: 'english', label: 'English' },
                ] as const
              ).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onLanguageChange(item.id)}
                  className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    language === item.id
                      ? 'bg-sky-500/20 text-sky-300'
                      : 'text-slate-400 hover:text-slate-200'
                  }`}
                >
                  {item.label}
                </button>
              ))}
            </div>

            {/* Online / Offline Mode Toggle */}
            <div
              role="group"
              aria-label="Connection mode"
              className="inline-flex items-center p-1 bg-[#070B12] border border-slate-800 rounded-lg"
            >
              <button
                type="button"
                onClick={() => onToggleOnlineMode(true)}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  isOnlineMode
                    ? 'bg-emerald-500/15 text-emerald-300'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <Wifi className="w-3.5 h-3.5" />
                Online AI
              </button>
              <button
                type="button"
                onClick={() => onToggleOnlineMode(false)}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  !isOnlineMode
                    ? 'bg-amber-500/15 text-amber-300'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <WifiOff className="w-3.5 h-3.5" />
                Offline
              </button>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onToggleTtsMute}
              className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-medium text-slate-300 hover:text-white bg-[#070B12] border border-slate-800 rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer min-h-[40px]"
            >
              {isTtsMuted ? (
                <>
                  <VolumeX className="w-3.5 h-3.5 text-slate-400" />
                  Voice Muted
                </>
              ) : (
                <>
                  <Volume2 className="w-3.5 h-3.5 text-sky-400" />
                  Hindi Voice
                </>
              )}
            </button>

            <button
              type="button"
              onClick={onClearChat}
              className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-medium text-slate-300 hover:text-red-300 bg-[#070B12] border border-slate-800 rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer min-h-[40px]"
            >
              <Trash2 className="w-3.5 h-3.5" />
              Clear Chat
            </button>
          </div>
        </div>

        {/* Interactive Arc Reactor Voice Core Stage */}
        <JarvisHudCore
          interactionMode={interactionMode}
          isListening={isListening}
          isSpeaking={isSpeaking}
          isThinking={isThinking}
          isOnlineMode={isOnlineMode}
          language={language}
          partialTranscript={partialTranscript}
          onCoreTap={onMicTap}
          onHoldStart={onHoldStart}
          onHoldEnd={onHoldEnd}
          onDoubleTapInterrupt={onDoubleTapInterrupt}
        />

        {/* Notice / Permission Denial Banner */}
        {noticeBanner && (
          <div className="mx-5 mt-4 px-4 py-3 bg-[#131C2B] border border-amber-500/40 rounded-xl flex items-center justify-between gap-3">
            <div className="flex items-center gap-2.5 text-xs text-amber-200">
              <AlertTriangle className="w-4 h-4 text-amber-400 shrink-0" />
              <span>{noticeBanner}</span>
            </div>
            <button
              type="button"
              onClick={onDismissNotice}
              aria-label="Dismiss notice"
              className="p-1 text-slate-400 hover:text-white cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        )}

        {/* Chat Stream */}
        <div className="flex-1 overflow-y-auto px-5 py-5 space-y-4 min-h-[260px] max-h-[360px]">
          {messages.map((msg) => (
            <div
              key={msg.id}
              className={`flex ${msg.isUser ? 'justify-end' : 'justify-start'}`}
            >
              <div
                className={`relative max-w-[85%] rounded-2xl px-4 py-3 border ${
                  msg.isUser
                    ? 'bg-sky-500/12 border-sky-500/40 text-slate-100'
                    : 'bg-[#101927] border-slate-800 text-slate-100'
                }`}
              >
                <p className="text-[15px] leading-relaxed">{msg.text}</p>
                <div className="mt-2 flex items-center gap-2 text-xs text-slate-400 tabular-nums">
                  <span>
                    {msg.isUser
                      ? 'You'
                      : msg.isOfflineReply
                        ? 'JARVIS Offline'
                        : 'JARVIS Gemini'}
                  </span>
                  <span aria-hidden="true">·</span>
                  <span>{msg.timestamp}</span>
                  {msg.intentBadge && msg.intentBadge !== 'NONE' && (
                    <>
                      <span aria-hidden="true">·</span>
                      <span className="text-sky-400 font-mono text-[11px]">
                        {msg.intentBadge}
                      </span>
                    </>
                  )}
                </div>
              </div>
            </div>
          ))}

          {isThinking && (
            <div className="flex justify-start">
              <div className="px-4 py-3 bg-[#101927] border border-sky-500/30 rounded-2xl text-sm text-sky-300">
                JARVIS response taiyaar kar raha hai...
              </div>
            </div>
          )}
          <div ref={chatEndRef} />
        </div>

        {/* Sample Voice / Text Commands */}
        <div className="px-5 py-2.5 border-t border-slate-800/70 flex items-center gap-2 overflow-x-auto bg-[#0D1420]">
          <span className="text-xs text-slate-400 whitespace-nowrap shrink-0 font-mono">
            Quick:
          </span>
          {SAMPLE_PROMPTS[language].map((sample) => (
            <button
              key={sample}
              type="button"
              onClick={() => onSendMessage(sample)}
              className="px-3 py-1.5 text-xs text-slate-300 hover:text-sky-300 bg-[#070B12] border border-slate-800 hover:border-sky-500/40 rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer min-h-[36px]"
            >
              {sample}
            </button>
          ))}
        </div>

        {/* Text Command Bar */}
        <form
          onSubmit={handleSubmit}
          className="px-5 py-4 bg-[#0B1019] border-t border-slate-800 flex items-center gap-3"
        >
          <div className="flex-1 min-w-0">
            <input
              type="text"
              value={isListening && partialTranscript ? partialTranscript : inputText}
              onChange={(e) => setInputText(e.target.value)}
              placeholder={
                isListening
                  ? 'Sun raha hoon... Hindi ya Hinglish mein bolein'
                  : 'Command likhein ya upar Arc Core tap/hold karein...'
              }
              className="w-full h-11 px-4 bg-[#070B12] border border-slate-800 focus:border-sky-500 rounded-xl text-sm text-slate-100 placeholder:text-slate-500 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={!inputText.trim() || isThinking}
            className="h-11 px-5 rounded-xl bg-sky-500 hover:bg-sky-400 disabled:bg-slate-800 disabled:text-slate-500 text-slate-950 font-semibold text-sm inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Send className="w-4 h-4" />
            Send
          </button>
        </form>
      </section>

      {/* Right Column: Precision Telemetry & Android Intents */}
      <aside className="lg:col-span-4 flex flex-col gap-5">
        <div className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-5 space-y-5">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-base font-semibold text-slate-100 tracking-wide">
              Realme C1 Telemetry
            </h2>
            <span className="text-xs text-slate-400 font-mono tabular-nums">
              Android 9 · API 28
            </span>
          </div>

          {/* 3 Radial Arc Telemetry Gauges */}
          <div className="grid grid-cols-3 gap-2.5">
            <TelemetryArcGauge
              label="Battery"
              valueText={`${device.batteryLevel}`}
              unit="%"
              percent={device.batteryLevel}
              tone={device.isCharging ? 'emerald' : 'sky'}
            />
            <TelemetryArcGauge
              label="RAM Free"
              valueText={`${device.availableRamMb}`}
              unit="MB"
              percent={ramFreePercent}
              tone="sky"
            />
            <TelemetryArcGauge
              label="Storage"
              valueText={device.freeStorageGb.toFixed(1)}
              unit="GB"
              percent={storageFreePercent}
              tone="sky"
            />
          </div>

          {/* Connection & Power Detail Rows */}
          <div className="space-y-2.5 text-sm pt-1">
            <div className="flex items-center justify-between py-2 border-b border-slate-800/70">
              <span className="inline-flex items-center gap-2 text-slate-400">
                {isOnlineMode ? (
                  <Wifi className="w-4 h-4 text-emerald-400" />
                ) : (
                  <WifiOff className="w-4 h-4 text-amber-400" />
                )}
                Network Link
              </span>
              <span
                className={`font-mono text-xs font-medium ${
                  isOnlineMode ? 'text-emerald-400' : 'text-amber-400'
                }`}
              >
                {isOnlineMode ? 'Online · Wi-Fi' : 'Offline · Local'}
              </span>
            </div>

            <div className="flex items-center justify-between py-2">
              <span className="inline-flex items-center gap-2 text-slate-400">
                {device.isCharging ? (
                  <BatteryCharging className="w-4 h-4 text-emerald-400" />
                ) : (
                  <BatteryMedium className="w-4 h-4 text-sky-400" />
                )}
                Power State
              </span>
              <button
                type="button"
                onClick={onToggleCharging}
                className="font-mono text-xs text-slate-200 hover:text-sky-300 tabular-nums cursor-pointer"
                title="Click to toggle charging state"
              >
                {device.isCharging ? 'AC Charging' : 'Discharging'}
              </button>
            </div>
          </div>

          {/* Flashlight Hardware Toggle & Unsupported Simulation */}
          <div className="pt-2 border-t border-slate-800/80 space-y-2.5">
            <button
              type="button"
              onClick={onToggleFlashlight}
              className={`w-full h-11 px-4 rounded-xl border font-medium text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer ${
                !device.flashlightSupported
                  ? 'bg-slate-900 border-slate-800 text-slate-500'
                  : device.flashlightOn
                    ? 'bg-sky-500 text-slate-950 border-sky-400'
                    : 'bg-[#131C2B] border-slate-700 text-slate-200 hover:border-sky-500/50'
              }`}
            >
              <Flashlight className="w-4 h-4" />
              {!device.flashlightSupported
                ? 'Flashlight Unsupported'
                : device.flashlightOn
                  ? 'Flashlight ON'
                  : 'Flashlight OFF'}
            </button>

            <label className="flex items-center justify-between text-xs text-slate-400 cursor-pointer select-none">
              <span>Simulate missing flash hardware</span>
              <input
                type="checkbox"
                checked={!device.flashlightSupported}
                onChange={onToggleFlashlightSupport}
                className="accent-sky-500 w-4 h-4 cursor-pointer"
              />
            </label>
          </div>
        </div>

        {/* Screen Touch Quick Intents */}
        <div className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-base font-semibold text-slate-100 tracking-wide">
              Screen Touch Intents
            </h2>
            {device.lastLaunchedApp && (
              <span className="text-xs text-sky-400 font-mono truncate max-w-[140px]">
                Opened {device.lastLaunchedApp}
              </span>
            )}
          </div>

          <div className="grid grid-cols-2 gap-2.5">
            {[
              { id: 'settings', label: 'Settings', icon: Settings },
              { id: 'camera', label: 'Camera', icon: Camera },
              { id: 'gallery', label: 'Gallery', icon: ImageIcon },
              { id: 'phone', label: 'Phone (Confirm)', icon: Phone },
              { id: 'messages', label: 'Messages (Confirm)', icon: MessageSquare },
              { id: 'WhatsApp', label: 'WhatsApp', icon: MessageSquare },
            ].map((item) => {
              const IconComp = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onSystemIntent(item.id)}
                  className="min-h-[48px] px-3 py-2.5 bg-[#070B12] hover:bg-[#131C2B] border border-slate-800 hover:border-sky-500/45 active:scale-[0.98] rounded-xl text-xs font-medium text-slate-200 inline-flex items-center gap-2 transition-all cursor-pointer text-left"
                >
                  <IconComp className="w-4 h-4 text-sky-400 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              );
            })}
          </div>
        </div>
      </aside>

      {/* Mandatory Call / SMS Confirmation Modal */}
      {pendingConfirmation && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-action-title"
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
        >
          <div className="w-full max-w-md bg-[#0E1520] border border-sky-500/40 rounded-2xl p-6 space-y-4 shadow-2xl">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-sky-500/15 border border-sky-500/30 flex items-center justify-center text-sky-400">
                {pendingConfirmation.type === 'call' ? (
                  <Phone className="w-5 h-5" />
                ) : (
                  <MessageSquare className="w-5 h-5" />
                )}
              </div>
              <div>
                <h3 id="confirm-action-title" className="font-display text-lg font-semibold text-white">
                  {pendingConfirmation.type === 'call'
                    ? 'Confirm Phone Call'
                    : 'Confirm Send SMS'}
                </h3>
                <p className="text-xs text-slate-400">
                  Safety lock · Action never executes without your approval
                </p>
              </div>
            </div>

            <div className="space-y-3">
              <div>
                <label className="block text-xs text-slate-400 mb-1">
                  Recipient ({pendingConfirmation.contactName})
                </label>
                <input
                  type="text"
                  value={confirmPhone}
                  onChange={(e) => setConfirmPhone(e.target.value)}
                  placeholder="Enter phone number (e.g. 9876543210)"
                  className="w-full h-11 px-3.5 bg-[#070B12] border border-slate-700 rounded-xl text-sm text-white focus:border-sky-500 focus:outline-none tabular-nums"
                />
              </div>

              {pendingConfirmation.type === 'sms' && (
                <div>
                  <label className="block text-xs text-slate-400 mb-1">
                    SMS Message Content
                  </label>
                  <textarea
                    rows={3}
                    value={confirmBody}
                    onChange={(e) => setConfirmBody(e.target.value)}
                    placeholder="Type message to send..."
                    className="w-full p-3 bg-[#070B12] border border-slate-700 rounded-xl text-sm text-white focus:border-sky-500 focus:outline-none"
                  />
                </div>
              )}
            </div>

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={onCancelConfirmation}
                className="h-11 px-4 rounded-xl border border-slate-700 text-slate-300 hover:text-white text-sm font-medium cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => onConfirmAction(confirmPhone, confirmBody)}
                className="h-11 px-5 rounded-xl bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold text-sm inline-flex items-center gap-2 cursor-pointer"
              >
                <Check className="w-4 h-4" />
                {pendingConfirmation.type === 'call' ? 'Confirm Call' : 'Confirm Send'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
