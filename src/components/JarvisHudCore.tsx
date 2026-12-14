import React, { useRef } from 'react';
import { Mic, MicOff, Radio, Sparkles, Volume2 } from 'lucide-react';
import type { InteractionMode, JarvisLanguage } from '../types/jarvis';

interface JarvisHudCoreProps {
  interactionMode: InteractionMode;
  isListening: boolean;
  isSpeaking: boolean;
  isThinking: boolean;
  isOnlineMode: boolean;
  language: JarvisLanguage;
  partialTranscript: string;
  onCoreTap: () => void;
  onHoldStart: () => void;
  onHoldEnd: () => void;
  onDoubleTapInterrupt: () => void;
}

export function JarvisHudCore({
  interactionMode,
  isListening,
  isSpeaking,
  isThinking,
  isOnlineMode,
  language,
  partialTranscript,
  onCoreTap,
  onHoldStart,
  onHoldEnd,
  onDoubleTapInterrupt,
}: JarvisHudCoreProps) {
  const isHandsFree = interactionMode === 'hands_free';
  const active = isListening || isThinking || isSpeaking;

  const accentStroke =
    isHandsFree && !isThinking
      ? '#10B981'
      : !isOnlineMode && !active
        ? '#F59E0B'
        : '#38BDF8';
  const secondaryStroke =
    isHandsFree && !isThinking
      ? '#059669'
      : !isOnlineMode && !active
        ? '#D97706'
        : '#0284C7';

  const holdTimerRef = useRef<number | null>(null);
  const isHoldingRef = useRef(false);
  const lastTapRef = useRef(0);

  const handlePointerDown = () => {
    if (isHandsFree) return;
    isHoldingRef.current = false;
    holdTimerRef.current = window.setTimeout(() => {
      isHoldingRef.current = true;
      onHoldStart();
    }, 260);
  };

  const handlePointerUp = () => {
    if (holdTimerRef.current !== null) {
      window.clearTimeout(holdTimerRef.current);
      holdTimerRef.current = null;
    }
    if (isHandsFree) {
      onCoreTap();
      return;
    }
    if (isHoldingRef.current) {
      isHoldingRef.current = false;
      onHoldEnd();
      return;
    }

    const now = Date.now();
    if (now - lastTapRef.current < 280) {
      lastTapRef.current = 0;
      onDoubleTapInterrupt();
    } else {
      lastTapRef.current = now;
      onCoreTap();
    }
  };

  const handlePointerCancel = () => {
    if (holdTimerRef.current !== null) {
      window.clearTimeout(holdTimerRef.current);
      holdTimerRef.current = null;
    }
    if (isHoldingRef.current) {
      isHoldingRef.current = false;
      onHoldEnd();
    }
  };

  const statusText = isHandsFree
    ? isListening
      ? 'Hands-Free · Listening Continuously'
      : isSpeaking
        ? 'Hands-Free · Speaking Reply'
        : isThinking
          ? 'Hands-Free · Processing AI'
          : 'Hands-Free · Auto-Listen Armed'
    : isListening
      ? 'Screen Touch · Listening Now'
      : isThinking
        ? 'Processing · Generating Response'
        : isSpeaking
          ? 'Speaking · Double-Tap Core to Interrupt'
          : isOnlineMode
            ? 'Screen Touch · Tap or Hold Core to Talk'
            : 'Offline Engine · Tap or Hold Core';

  const languageLabel =
    language === 'hindi' ? 'हिन्दी (hi-IN)' : language === 'english' ? 'English (en-IN)' : 'Hinglish (en-IN)';

  return (
    <div className="relative px-5 py-5 border-b border-slate-800/80 bg-[#070B12] jarvis-grid-bg overflow-hidden select-none">
      {/* Precision corner reticles */}
      <span aria-hidden="true" className="absolute top-3 left-3 w-3 h-3 border-t border-l border-sky-500/45" />
      <span aria-hidden="true" className="absolute top-3 right-3 w-3 h-3 border-t border-r border-sky-500/45" />
      <span aria-hidden="true" className="absolute bottom-3 left-3 w-3 h-3 border-b border-l border-sky-500/45" />
      <span aria-hidden="true" className="absolute bottom-3 right-3 w-3 h-3 border-b border-r border-sky-500/45" />

      <div className="flex flex-col sm:flex-row items-center gap-6 max-w-2xl mx-auto">
        {/* Interactive Arc Reactor Voice Core (Tap, Hold-to-Talk, Double-Tap) */}
        <button
          type="button"
          onPointerDown={handlePointerDown}
          onPointerUp={handlePointerUp}
          onPointerCancel={handlePointerCancel}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              onCoreTap();
            }
          }}
          aria-label={isListening ? 'Stop voice capture' : 'Tap or hold JARVIS core to speak'}
          className="relative w-36 h-36 shrink-0 flex items-center justify-center rounded-full cursor-pointer group touch-none focus-visible:outline-2 focus-visible:outline-sky-400"
        >
          <svg viewBox="0 0 160 160" className="w-full h-full" aria-hidden="true">
            <circle
              cx="80"
              cy="80"
              r="74"
              fill="none"
              stroke="rgba(56, 189, 248, 0.16)"
              strokeWidth="1"
              strokeDasharray="2 6"
            />

            <g className={active ? 'animate-jarvis-orbit-cw-fast' : 'animate-jarvis-orbit-cw'}>
              <circle
                cx="80"
                cy="80"
                r="66"
                fill="none"
                stroke={accentStroke}
                strokeOpacity={active ? 0.9 : 0.48}
                strokeWidth="2.5"
                strokeDasharray="48 16 14 16 64 20"
                strokeLinecap="round"
              />
            </g>

            <g className={active ? 'animate-jarvis-orbit-ccw-fast' : 'animate-jarvis-orbit-ccw'}>
              <circle
                cx="80"
                cy="80"
                r="53"
                fill="none"
                stroke={secondaryStroke}
                strokeOpacity={active ? 0.95 : 0.6}
                strokeWidth="2"
                strokeDasharray="26 12 8 12"
                strokeLinecap="round"
              />
            </g>

            <circle
              cx="80"
              cy="80"
              r="38"
              fill="rgba(14, 21, 32, 0.92)"
              stroke={accentStroke}
              strokeOpacity={active ? 0.95 : 0.42}
              strokeWidth="1.5"
            />
          </svg>

          <div
            className={`absolute inset-0 m-auto w-16 h-16 rounded-full flex items-center justify-center transition-transform duration-200 group-hover:scale-105 group-active:scale-95 ${
              isListening
                ? isHandsFree
                  ? 'bg-emerald-500/25 text-emerald-200 animate-jarvis-ring'
                  : 'bg-sky-500/25 text-sky-200 animate-jarvis-ring'
                : isThinking
                  ? 'bg-sky-500/20 text-sky-300'
                  : isSpeaking
                    ? 'bg-sky-500/20 text-sky-300'
                    : isHandsFree
                      ? 'bg-[#0E1520] text-emerald-400'
                      : 'bg-[#0E1520] text-sky-400 group-hover:text-sky-300'
            }`}
          >
            {isListening ? (
              <Mic className="w-6 h-6" />
            ) : isThinking ? (
              <Sparkles className="w-6 h-6" />
            ) : isSpeaking ? (
              <Volume2 className="w-6 h-6" />
            ) : isHandsFree ? (
              <Radio className="w-6 h-6" />
            ) : (
              <MicOff className="w-6 h-6" />
            )}
          </div>
        </button>

        {/* Core Status & Gesture Guide */}
        <div className="flex-1 min-w-0 text-center sm:text-left space-y-2">
          <div className="flex flex-wrap items-center justify-center sm:justify-start gap-2 text-xs text-slate-400 font-mono tabular-nums">
            <span className={isOnlineMode ? 'text-emerald-400' : 'text-amber-400'}>
              {isOnlineMode ? '● Online Gemini' : '▲ Offline Local'}
            </span>
            <span aria-hidden="true">·</span>
            <span className={isHandsFree ? 'text-emerald-400' : 'text-sky-400'}>
              {isHandsFree ? 'Hands-Free Loop' : 'Screen Touch'}
            </span>
            <span aria-hidden="true">·</span>
            <span>{languageLabel}</span>
          </div>

          <h2 className="font-display text-lg sm:text-xl font-semibold text-slate-100 tracking-wide">
            {statusText}
          </h2>

          <p className="text-sm text-slate-400 leading-relaxed min-h-[22px]">
            {partialTranscript
              ? `“${partialTranscript}”`
              : isHandsFree
                ? 'Speak freely without touching the screen. Tap the Arc Core anytime to pause Hands-Free.'
                : 'Tap to toggle mic · Hold to talk · Double-tap to interrupt speech · Swipe tabs on touchscreens.'}
          </p>
        </div>
      </div>
    </div>
  );
}

interface TelemetryArcGaugeProps {
  label: string;
  valueText: string;
  unit: string;
  percent: number;
  tone?: 'sky' | 'emerald' | 'amber';
}

export function TelemetryArcGauge({
  label,
  valueText,
  unit,
  percent,
  tone = 'sky',
}: TelemetryArcGaugeProps) {
  const clamped = Math.max(0, Math.min(100, percent));
  const radius = 26;
  const circumference = 2 * Math.PI * radius;
  const dashOffset = circumference * (1 - clamped / 100);

  const strokeColor =
    tone === 'emerald' ? '#10B981' : tone === 'amber' ? '#F59E0B' : '#38BDF8';

  return (
    <div className="flex flex-col items-center p-3 bg-[#070B12] border border-slate-800/80 rounded-xl">
      <div className="relative w-16 h-16 flex items-center justify-center">
        <svg viewBox="0 0 64 64" className="w-full h-full -rotate-90" aria-hidden="true">
          <circle
            cx="32"
            cy="32"
            r={radius}
            fill="none"
            stroke="rgba(51, 65, 85, 0.55)"
            strokeWidth="4.5"
          />
          <circle
            cx="32"
            cy="32"
            r={radius}
            fill="none"
            stroke={strokeColor}
            strokeWidth="4.5"
            strokeLinecap="round"
            strokeDasharray={circumference}
            strokeDashoffset={dashOffset}
          />
        </svg>
        <div className="absolute inset-0 flex flex-col items-center justify-center">
          <span className="font-mono text-xs font-semibold text-slate-100 tabular-nums leading-none">
            {valueText}
          </span>
          <span className="font-mono text-[10px] text-slate-400 uppercase mt-0.5">
            {unit}
          </span>
        </div>
      </div>
      <span className="mt-2 text-xs text-slate-400 font-medium">{label}</span>
    </div>
  );
}
