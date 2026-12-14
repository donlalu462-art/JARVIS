import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Download } from 'lucide-react';
import { AssistantWorkspace } from './components/AssistantWorkspace';
import { ScheduleWorkspace } from './components/ScheduleWorkspace';
import { AndroidSourceExplorer } from './components/AndroidSourceExplorer';
import { PhoneInstallGuide } from './components/PhoneInstallGuide';
import { runOfflineCommand } from './utils/offlineEngine';
import type {
  AndroidProjectFile,
  ChatMessage,
  DeviceState,
  InteractionMode,
  JarvisIntent,
  JarvisLanguage,
  JarvisResponsePayload,
  PendingConfirmation,
  ReminderItem,
} from './types/jarvis';

type ActiveView = 'assistant' | 'schedule' | 'source' | 'install';

const VIEW_ORDER: ActiveView[] = ['assistant', 'schedule', 'source', 'install'];

interface BrowserSpeechRecognitionEvent {
  resultIndex: number;
  results: {
    length: number;
    [index: number]: {
      isFinal: boolean;
      [altIndex: number]: { transcript: string };
    };
  };
}

interface BrowserSpeechRecognition {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: BrowserSpeechRecognitionEvent) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

const STORAGE_REMINDERS_KEY = 'jarvis_reminders_v1';

const INITIAL_MESSAGES: ChatMessage[] = [
  {
    id: 'init-1',
    isUser: false,
    text: 'Namaste! Main JARVIS hoon. Screen Touch ya Hands-Free mode chunein aur Hindi ya Hinglish mein baat karein.',
    timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
    isOfflineReply: false,
  },
];

export default function App() {
  const [activeView, setActiveView] = useState<ActiveView>('assistant');
  const [language, setLanguage] = useState<JarvisLanguage>('hinglish');
  const [interactionMode, setInteractionMode] = useState<InteractionMode>('touch');
  const [isOnlineMode, setIsOnlineMode] = useState<boolean>(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );
  const [isTtsMuted, setIsTtsMuted] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>(INITIAL_MESSAGES);
  const [isThinking, setIsThinking] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [partialTranscript, setPartialTranscript] = useState('');
  const [noticeBanner, setNoticeBanner] = useState<string | null>(null);
  const [pendingConfirmation, setPendingConfirmation] = useState<PendingConfirmation | null>(null);

  const [device, setDevice] = useState<DeviceState>({
    batteryLevel: 78,
    isCharging: false,
    availableRamMb: 742,
    totalRamMb: 2048,
    freeStorageGb: 5.4,
    totalStorageGb: 16,
    flashlightSupported: true,
    flashlightOn: false,
    lastLaunchedApp: null,
  });

  const [reminders, setReminders] = useState<ReminderItem[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_REMINDERS_KEY);
      if (saved) return JSON.parse(saved) as ReminderItem[];
    } catch {
      // Ignore storage errors
    }
    return [
      { id: 'rem-1', title: 'Morning Walk & Hydration', timeLabel: '07:00 AM', isDone: false },
      { id: 'rem-2', title: 'Check Battery Saver Mode', timeLabel: '09:30 PM', isDone: false },
    ];
  });

  const [androidFiles, setAndroidFiles] = useState<AndroidProjectFile[]>([]);
  const [filesLoading, setFilesLoading] = useState(true);
  const [filesError, setFilesError] = useState<string | null>(null);
  const [backendStatus, setBackendStatus] = useState({ appUrl: '', apiConfigured: true });

  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);
  const interactionModeRef = useRef<InteractionMode>(interactionMode);
  const pendingConfirmRef = useRef<PendingConfirmation | null>(pendingConfirmation);
  const touchSwipeStartX = useRef<number | null>(null);
  const retryTimeoutRef = useRef<number | null>(null);
  const startSpeechRef = useRef<() => void>(() => {});

  useEffect(() => {
    interactionModeRef.current = interactionMode;
  }, [interactionMode]);

  useEffect(() => {
    pendingConfirmRef.current = pendingConfirmation;
  }, [pendingConfirmation]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_REMINDERS_KEY, JSON.stringify(reminders));
    } catch {
      // Ignore storage quota issues
    }
  }, [reminders]);

  useEffect(() => {
    const handleOnline = () => setIsOnlineMode(true);
    const handleOffline = () => setIsOnlineMode(false);
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  useEffect(() => {
    fetch('/api/health')
      .then((res) => res.json())
      .then((data: { appUrl?: string; apiConfigured?: boolean }) => {
        setBackendStatus({
          appUrl: data.appUrl || '',
          apiConfigured: Boolean(data.apiConfigured),
        });
      })
      .catch(() => {
        // Keep defaults
      });

    fetch('/api/android-files')
      .then((res) => {
        if (!res.ok) throw new Error('Failed to load Android project files.');
        return res.json();
      })
      .then((data: { files: AndroidProjectFile[] }) => {
        setAndroidFiles(data.files || []);
        setFilesLoading(false);
      })
      .catch((err: unknown) => {
        setFilesError(err instanceof Error ? err.message : 'Unable to load Android files.');
        setFilesLoading(false);
      });
  }, []);

  const stopListeningSafe = useCallback(() => {
    if (retryTimeoutRef.current !== null) {
      window.clearTimeout(retryTimeoutRef.current);
      retryTimeoutRef.current = null;
    }
    if (recognitionRef.current) {
      try {
        recognitionRef.current.stop();
      } catch {
        // Ignore stop errors
      }
      recognitionRef.current = null;
    }
    setIsListening(false);
    setPartialTranscript('');
  }, []);

  const scheduleHandsFreeListen = useCallback((delayMs: number) => {
    if (retryTimeoutRef.current !== null) {
      window.clearTimeout(retryTimeoutRef.current);
    }
    retryTimeoutRef.current = window.setTimeout(() => {
      retryTimeoutRef.current = null;
      if (interactionModeRef.current === 'hands_free' && !pendingConfirmRef.current) {
        startSpeechRef.current();
      }
    }, delayMs);
  }, []);

  const speakText = useCallback(
    (text: string, lang: JarvisLanguage, onComplete?: () => void) => {
      if (isTtsMuted || typeof window === 'undefined' || !('speechSynthesis' in window)) {
        setIsSpeaking(false);
        onComplete?.();
        return;
      }
      try {
        window.speechSynthesis.cancel();
        const utterance = new SpeechSynthesisUtterance(text.replace(/[*_`#]/g, ''));
        utterance.lang = lang === 'english' ? 'en-IN' : 'hi-IN';
        utterance.rate = 1.0;
        utterance.onstart = () => setIsSpeaking(true);
        utterance.onend = () => {
          setIsSpeaking(false);
          onComplete?.();
        };
        utterance.onerror = () => {
          setIsSpeaking(false);
          onComplete?.();
        };
        setIsSpeaking(true);
        window.speechSynthesis.speak(utterance);
      } catch {
        setIsSpeaking(false);
        onComplete?.();
      }
    },
    [isTtsMuted]
  );

  const appendMessage = useCallback(
    (isUser: boolean, text: string, isOfflineReply: boolean, intentBadge?: JarvisIntent) => {
      const next: ChatMessage = {
        id: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
        isUser,
        text,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        isOfflineReply,
        intentBadge,
      };
      setMessages((prev) => [...prev, next].slice(-60));
    },
    []
  );

  const applyJarvisIntent = useCallback(
    (payload: JarvisResponsePayload, isOffline: boolean) => {
      let replyText = payload.reply;
      const params = payload.actionParams || {};
      let nextMode = interactionModeRef.current;

      switch (payload.intent) {
        case 'FLASHLIGHT_ON':
          if (!device.flashlightSupported) {
            replyText = 'Is device par flashlight hardware supported nahi hai.';
            setNoticeBanner('Flashlight unsupported on this device configuration.');
          } else {
            setDevice((prev) => ({ ...prev, flashlightOn: true }));
          }
          break;

        case 'FLASHLIGHT_OFF':
          setDevice((prev) => ({ ...prev, flashlightOn: false }));
          break;

        case 'OPEN_SETTINGS':
          setDevice((prev) => ({ ...prev, lastLaunchedApp: 'Settings' }));
          break;

        case 'OPEN_CAMERA':
          setDevice((prev) => ({ ...prev, lastLaunchedApp: 'Camera' }));
          break;

        case 'OPEN_GALLERY':
          setDevice((prev) => ({ ...prev, lastLaunchedApp: 'Gallery' }));
          break;

        case 'OPEN_APP':
          if (params.targetApp) {
            setDevice((prev) => ({ ...prev, lastLaunchedApp: params.targetApp || null }));
          }
          break;

        case 'PREPARE_CALL':
          stopListeningSafe();
          setPendingConfirmation({
            type: 'call',
            contactName: params.contactName || 'Selected Contact',
            phoneNumber: params.phoneNumber || '',
            smsBody: '',
          });
          break;

        case 'PREPARE_SMS':
          stopListeningSafe();
          setPendingConfirmation({
            type: 'sms',
            contactName: params.contactName || 'SMS Recipient',
            phoneNumber: params.phoneNumber || '',
            smsBody: params.smsBody || '',
          });
          break;

        case 'ADD_REMINDER': {
          const title = params.reminderTitle?.trim() || 'Daily Reminder';
          const timeLabel = params.reminderTime?.trim() || 'Today';
          setReminders((prev) => [
            { id: `rem-${Date.now()}`, title, timeLabel, isDone: false },
            ...prev,
          ]);
          break;
        }

        case 'HANDS_FREE_ON':
          nextMode = 'hands_free';
          interactionModeRef.current = 'hands_free';
          setInteractionMode('hands_free');
          break;

        case 'HANDS_FREE_OFF':
          nextMode = 'touch';
          interactionModeRef.current = 'touch';
          setInteractionMode('touch');
          stopListeningSafe();
          break;

        case 'CLEAR_HISTORY':
          setMessages([
            {
              id: `clr-${Date.now()}`,
              isUser: false,
              text: 'Chat history saaf kar di gayi hai. Main nayi baat-cheet ke liye ready hoon.',
              timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
              isOfflineReply: true,
            },
          ]);
          return;

        default:
          break;
      }

      appendMessage(false, replyText, isOffline, payload.intent);
      speakText(replyText, language, () => {
        if (nextMode === 'hands_free' && !pendingConfirmRef.current) {
          scheduleHandsFreeListen(420);
        }
      });
    },
    [
      appendMessage,
      device.flashlightSupported,
      language,
      scheduleHandsFreeListen,
      speakText,
      stopListeningSafe,
    ]
  );

  const handleSendMessage = useCallback(
    async (rawText: string) => {
      const text = rawText.trim();
      if (!text || isThinking) return;

      appendMessage(true, text, false);
      setIsThinking(true);

      if (!isOnlineMode) {
        const offlineRes = runOfflineCommand(text, language, device);
        applyJarvisIntent(offlineRes, true);
        setIsThinking(false);
        return;
      }

      try {
        const res = await fetch('/api/jarvis/chat', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            message: text,
            language,
            history: messages.slice(-8).map((m) => ({
              role: m.isUser ? 'user' : 'assistant',
              text: m.text,
            })),
            deviceContext: {
              batteryLevel: device.batteryLevel,
              isCharging: device.isCharging,
              availableRamMb: device.availableRamMb,
              totalRamMb: device.totalRamMb,
              freeStorageGb: device.freeStorageGb,
              networkType: 'Wi-Fi',
              flashlightOn: device.flashlightOn,
              remindersCount: reminders.length,
            },
          }),
        });

        const data = (await res.json()) as JarvisResponsePayload & { error?: string };
        if (!res.ok) {
          throw new Error(data.error || `Backend error (${res.status})`);
        }
        applyJarvisIntent(data, false);
      } catch (err: unknown) {
        const errMsg = err instanceof Error ? err.message : 'Online AI unreachable';
        setNoticeBanner(`${errMsg} — Switched to Offline Local Command Engine.`);
        const fallback = runOfflineCommand(text, language, device);
        applyJarvisIntent(fallback, true);
      } finally {
        setIsThinking(false);
      }
    },
    [
      appendMessage,
      applyJarvisIntent,
      device,
      isOnlineMode,
      isThinking,
      language,
      messages,
      reminders.length,
    ]
  );

  const startSpeechCapture = useCallback(() => {
    const SpeechCtor =
      (window as unknown as { SpeechRecognition?: new () => BrowserSpeechRecognition }).SpeechRecognition ||
      (window as unknown as { webkitSpeechRecognition?: new () => BrowserSpeechRecognition })
        .webkitSpeechRecognition;

    if (!SpeechCtor) {
      if (interactionModeRef.current === 'hands_free') {
        interactionModeRef.current = 'touch';
        setInteractionMode('touch');
      }
      setNoticeBanner(
        'Voice input is not supported in this browser. On Android 9+, native SpeechRecognizer works out of the box—you can type below to test.'
      );
      return;
    }

    stopListeningSafe();
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      setIsSpeaking(false);
    }

    try {
      const recognition = new SpeechCtor();
      recognition.lang = language === 'hindi' ? 'hi-IN' : 'en-IN';
      recognition.interimResults = true;
      recognition.maxAlternatives = 1;

      let receivedFinal = false;

      recognition.onresult = (event) => {
        let transcript = '';
        let isFinal = false;
        for (let i = event.resultIndex; i < event.results.length; i++) {
          transcript += event.results[i][0].transcript;
          if (event.results[i].isFinal) isFinal = true;
        }
        setPartialTranscript(transcript);
        if (isFinal && transcript.trim()) {
          receivedFinal = true;
          setIsListening(false);
          setPartialTranscript('');
          handleSendMessage(transcript.trim());
        }
      };

      recognition.onerror = (ev) => {
        setIsListening(false);
        setPartialTranscript('');
        if (ev.error === 'not-allowed' || ev.error === 'service-not-allowed') {
          interactionModeRef.current = 'touch';
          setInteractionMode('touch');
          setNoticeBanner(
            'Microphone permission denied. Switched to Screen Touch mode—you can continue typing commands.'
          );
        } else if (
          interactionModeRef.current === 'hands_free' &&
          (ev.error === 'no-speech' || ev.error === 'aborted')
        ) {
          scheduleHandsFreeListen(650);
        } else {
          setNoticeBanner(`Voice input error (${ev.error}). Try speaking clearly or typing below.`);
        }
      };

      recognition.onend = () => {
        setIsListening(false);
        if (!receivedFinal && interactionModeRef.current === 'hands_free' && !pendingConfirmRef.current) {
          scheduleHandsFreeListen(650);
        }
      };

      recognitionRef.current = recognition;
      setIsListening(true);
      recognition.start();
    } catch {
      setIsListening(false);
      setNoticeBanner('Unable to start microphone. Use text input below.');
    }
  }, [handleSendMessage, language, scheduleHandsFreeListen, stopListeningSafe]);

  useEffect(() => {
    startSpeechRef.current = startSpeechCapture;
  }, [startSpeechCapture]);

  const handleMicTap = () => {
    if (isListening) {
      stopListeningSafe();
      if (interactionMode === 'hands_free') {
        setInteractionMode('touch');
      }
      return;
    }
    startSpeechCapture();
  };

  const handleInteractionModeChange = (mode: InteractionMode) => {
    setInteractionMode(mode);
    interactionModeRef.current = mode;
    if (mode === 'hands_free') {
      startSpeechCapture();
    } else {
      stopListeningSafe();
    }
  };

  const handleHoldStart = () => {
    if (!isListening) {
      startSpeechCapture();
    }
  };

  const handleHoldEnd = () => {
    if (recognitionRef.current && isListening) {
      try {
        recognitionRef.current.stop();
      } catch {
        // Ignore stop errors
      }
    }
  };

  const handleDoubleTapInterrupt = () => {
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      setIsSpeaking(false);
    }
    startSpeechCapture();
  };

  const handleSystemIntent = (target: string) => {
    if (target === 'phone') {
      stopListeningSafe();
      setPendingConfirmation({
        type: 'call',
        contactName: 'Phone Dialer',
        phoneNumber: '',
        smsBody: '',
      });
      return;
    }
    if (target === 'messages') {
      stopListeningSafe();
      setPendingConfirmation({
        type: 'sms',
        contactName: 'Messages',
        phoneNumber: '',
        smsBody: '',
      });
      return;
    }
    const label = target.charAt(0).toUpperCase() + target.slice(1);
    setDevice((prev) => ({ ...prev, lastLaunchedApp: label }));
    appendMessage(false, `${label} Android intent trigger kiya gaya.`, true, 'OPEN_APP');
  };

  const handleConfirmAction = (phoneNumber: string, smsBody: string) => {
    if (!pendingConfirmation) return;
    const isCall = pendingConfirmation.type === 'call';
    setPendingConfirmation(null);

    const msg = isCall
      ? phoneNumber.trim()
        ? `Confirmed: Initiating safe call to ${phoneNumber.trim()}.`
        : 'Confirmed: Opening Android Phone Dialer.'
      : phoneNumber.trim()
        ? `Confirmed: Sending SMS to ${phoneNumber.trim()}: "${smsBody.trim()}"`
        : 'Confirmed: Opening Android Messages composer.';

    appendMessage(false, msg, true, isCall ? 'PREPARE_CALL' : 'PREPARE_SMS');
    speakText(msg, language);
  };

  const handleMainTouchStart = (e: React.TouchEvent<HTMLElement>) => {
    if (e.touches.length === 1) {
      touchSwipeStartX.current = e.touches[0].clientX;
    }
  };

  const handleMainTouchEnd = (e: React.TouchEvent<HTMLElement>) => {
    if (touchSwipeStartX.current === null || e.changedTouches.length === 0) return;
    const deltaX = e.changedTouches[0].clientX - touchSwipeStartX.current;
    touchSwipeStartX.current = null;
    if (Math.abs(deltaX) < 90) return;
    const idx = VIEW_ORDER.indexOf(activeView);
    if (deltaX < 0 && idx < VIEW_ORDER.length - 1) {
      setActiveView(VIEW_ORDER[idx + 1]);
    } else if (deltaX > 0 && idx > 0) {
      setActiveView(VIEW_ORDER[idx - 1]);
    }
  };

  return (
    <div id="top" className="min-h-screen bg-[#06090F] text-slate-100 flex flex-col">
      {/* Strict 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-30 bg-[#06090F]/90 backdrop-blur-md border-b border-slate-800/80">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Single-line Brand Wordmark */}
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveView('assistant');
            }}
            className="font-display text-lg font-bold tracking-tight text-slate-100 whitespace-nowrap shrink-0"
          >
            JARVIS Android
          </a>

          {/* Zone 2: Clean Single-Line Navigation Links */}
          <nav
            aria-label="Primary navigation"
            className="flex items-center gap-5 sm:gap-7 overflow-x-auto text-sm font-medium"
          >
            {(
              [
                { id: 'assistant', label: 'Assistant' },
                { id: 'schedule', label: 'Schedule' },
                { id: 'source', label: 'Android Source' },
                { id: 'install', label: 'Phone Install' },
              ] as const
            ).map((tab) => {
              const active = activeView === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setActiveView(tab.id)}
                  className={`py-1 whitespace-nowrap shrink-0 transition-colors border-b-2 cursor-pointer ${
                    active
                      ? 'text-sky-400 border-sky-400'
                      : 'text-slate-400 border-transparent hover:text-slate-100'
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: Single Primary Action CTA */}
          <div className="shrink-0 hidden sm:block">
            <a
              href="/api/android-project.zip"
              className="h-10 px-4 rounded-xl bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold text-xs inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-3.5 h-3.5" />
              Download ZIP
            </a>
          </div>
        </div>
      </header>

      {/* Main Content Container with Screen Touch Swipe Navigation */}
      <main
        onTouchStart={handleMainTouchStart}
        onTouchEnd={handleMainTouchEnd}
        className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6"
      >
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-semibold text-slate-100">
              {activeView === 'assistant' && 'Hindi & Hinglish Personal AI Console'}
              {activeView === 'schedule' && 'Daily Reminders & Schedule'}
              {activeView === 'source' && 'Native Kotlin & Jetpack Compose Source'}
              {activeView === 'install' && 'Realme C1 Phone-Only Deployment'}
            </h1>
            <p className="mt-1 text-sm text-slate-400">
              Native Android 9 (API 28) · Hands-Free &amp; Screen Touch · Realme C1 2GB RAM · Secure Gemini Backend
            </p>
          </div>

          <a
            href="/api/android-project.zip"
            className="sm:hidden h-11 px-4 rounded-xl bg-sky-500 text-slate-950 font-semibold text-xs inline-flex items-center justify-center gap-2"
          >
            <Download className="w-4 h-4" />
            Download Android Project ZIP
          </a>
        </div>

        {activeView === 'assistant' && (
          <AssistantWorkspace
            language={language}
            onLanguageChange={setLanguage}
            interactionMode={interactionMode}
            onInteractionModeChange={handleInteractionModeChange}
            isOnlineMode={isOnlineMode}
            onToggleOnlineMode={setIsOnlineMode}
            isTtsMuted={isTtsMuted}
            onToggleTtsMute={() => {
              if (!isTtsMuted && 'speechSynthesis' in window) {
                window.speechSynthesis.cancel();
                setIsSpeaking(false);
              }
              setIsTtsMuted((prev) => !prev);
            }}
            messages={messages}
            isThinking={isThinking}
            isListening={isListening}
            isSpeaking={isSpeaking}
            partialTranscript={partialTranscript}
            noticeBanner={noticeBanner}
            onDismissNotice={() => setNoticeBanner(null)}
            onMicTap={handleMicTap}
            onHoldStart={handleHoldStart}
            onHoldEnd={handleHoldEnd}
            onDoubleTapInterrupt={handleDoubleTapInterrupt}
            onSendMessage={handleSendMessage}
            onClearChat={() => {
              if ('speechSynthesis' in window) {
                window.speechSynthesis.cancel();
                setIsSpeaking(false);
              }
              setMessages([
                {
                  id: `clr-${Date.now()}`,
                  isUser: false,
                  text: 'Chat history saaf ho gayi hai. Main nayi baat-cheet ke liye ready hoon.',
                  timestamp: new Date().toLocaleTimeString([], {
                    hour: '2-digit',
                    minute: '2-digit',
                  }),
                  isOfflineReply: true,
                },
              ]);
            }}
            device={device}
            onToggleFlashlight={() => {
              if (!device.flashlightSupported) {
                setNoticeBanner(
                  'Flashlight unsupported: This simulated device has no camera flash module.'
                );
                return;
              }
              setDevice((prev) => ({ ...prev, flashlightOn: !prev.flashlightOn }));
            }}
            onToggleFlashlightSupport={() =>
              setDevice((prev) => ({
                ...prev,
                flashlightSupported: !prev.flashlightSupported,
                flashlightOn: !prev.flashlightSupported ? prev.flashlightOn : false,
              }))
            }
            onToggleCharging={() =>
              setDevice((prev) => ({ ...prev, isCharging: !prev.isCharging }))
            }
            onSystemIntent={handleSystemIntent}
            pendingConfirmation={pendingConfirmation}
            onCancelConfirmation={() => {
              setPendingConfirmation(null);
              appendMessage(false, 'Action cancel kar diya gaya hai.', true);
            }}
            onConfirmAction={handleConfirmAction}
          />
        )}

        {activeView === 'schedule' && (
          <ScheduleWorkspace
            reminders={reminders}
            onAddReminder={(title, timeLabel) =>
              setReminders((prev) => [
                { id: `rem-${Date.now()}`, title, timeLabel, isDone: false },
                ...prev,
              ])
            }
            onToggleReminder={(id) =>
              setReminders((prev) =>
                prev.map((item) => (item.id === id ? { ...item, isDone: !item.isDone } : item))
              )
            }
            onDeleteReminder={(id) =>
              setReminders((prev) => prev.filter((item) => item.id !== id))
            }
          />
        )}

        {activeView === 'source' && (
          <AndroidSourceExplorer
            files={androidFiles}
            isLoading={filesLoading}
            error={filesError}
          />
        )}

        {activeView === 'install' && (
          <PhoneInstallGuide
            backendUrl={backendStatus.appUrl}
            apiConfigured={backendStatus.apiConfigured}
          />
        )}
      </main>
    </div>
  );
}
