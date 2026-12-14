import type { DeviceState, JarvisLanguage, JarvisResponsePayload } from '../types/jarvis';

function containsAny(text: string, keywords: string[]): boolean {
  return keywords.some((kw) => text.includes(kw));
}

function pick(lang: JarvisLanguage, hinglish: string, hindi: string, english: string): string {
  if (lang === 'hindi') return hindi;
  if (lang === 'english') return english;
  return hinglish;
}

export function runOfflineCommand(
  rawInput: string,
  language: JarvisLanguage,
  device: DeviceState
): JarvisResponsePayload {
  const text = rawInput.trim();
  const lower = text.toLowerCase();

  // 1. Flashlight
  if (containsAny(lower, ['torch', 'flashlight', 'flash light', 'टॉर्च', 'फ्लैशलाइट', 'light'])) {
    const turnOff = containsAny(lower, ['off', 'band', 'close', 'stop', 'बंद', 'ऑफ']);
    const turnOn = containsAny(lower, ['on', 'jalao', 'start', 'kholo', 'chalu', 'जलाओ', 'चालू', 'ऑन']);

    if (turnOff && !turnOn) {
      return {
        reply: pick(
          language,
          'Theek hai, main flashlight band kar raha hoon.',
          'ठीक है, मैं टॉर्च बंद कर रहा हूँ।',
          'Turning the flashlight off.'
        ),
        intent: 'FLASHLIGHT_OFF',
        actionParams: {},
        model: 'offline-engine',
      };
    }

    return {
      reply: pick(
        language,
        'Ji bilkul, flashlight on kar raha hoon.',
        'जी बिल्कुल, टॉर्च चालू कर रहा हूँ।',
        'Turning the flashlight on.'
      ),
      intent: 'FLASHLIGHT_ON',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 2. Call preparation
  if (containsAny(lower, ['call', 'phone lagao', 'dial', 'कॉल', 'फोन लगाओ'])) {
    const numberMatch = text.match(/\+?\d[\d\s-]{5,14}/)?.[0].replace(/[\s-]/g, '') ?? '';
    const cleanedName = text
      .replace(/(jarvis|please|ko|call|karo|lagao|dial|phone|कॉल|करो|को)/gi, '')
      .replace(numberMatch, '')
      .trim();

    return {
      reply: pick(
        language,
        'Maine call ready kar diya hai. Aage badhne ke liye kripya confirm karein.',
        'मैंने कॉल तैयार कर दिया है। आगे बढ़ने के लिए कृपया कन्फर्म करें।',
        'I have prepared the call. Please confirm before dialing.'
      ),
      intent: 'PREPARE_CALL',
      actionParams: {
        contactName: cleanedName || 'Selected Contact',
        phoneNumber: numberMatch,
      },
      model: 'offline-engine',
    };
  }

  // 3. SMS preparation
  if (containsAny(lower, ['sms', 'message bhejo', 'text bhejo', 'send message', 'मैसेज', 'संदेश'])) {
    const numberMatch = text.match(/\+?\d[\d\s-]{5,14}/)?.[0].replace(/[\s-]/g, '') ?? '';
    return {
      reply: pick(
        language,
        'SMS bhejne se pehle aapki confirmation zaroori hai. Details check karke confirm karein.',
        'मैसेज भेजने से पहले आपकी अनुमति ज़रूरी है। कृपया विवरण जांचकर कन्फर्म करें।',
        'Confirmation is required before sending an SMS. Please review and confirm.'
      ),
      intent: 'PREPARE_SMS',
      actionParams: {
        contactName: numberMatch || 'Recipient',
        phoneNumber: numberMatch,
        smsBody: text,
      },
      model: 'offline-engine',
    };
  }

  // 4. System Intents
  if (containsAny(lower, ['settings', 'setting', 'सेटिंग्स', 'सेटिंग'])) {
    return {
      reply: pick(language, 'Settings khol raha hoon.', 'सेटिंग्स खोल रहा हूँ।', 'Opening Settings.'),
      intent: 'OPEN_SETTINGS',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  if (containsAny(lower, ['camera', 'photo khicho', 'selfie', 'कैमरा'])) {
    return {
      reply: pick(language, 'Camera open kar raha hoon.', 'कैमरा खोल रहा हूँ।', 'Opening Camera.'),
      intent: 'OPEN_CAMERA',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  if (containsAny(lower, ['gallery', 'photos', 'तस्वीरें', 'गैलरी'])) {
    return {
      reply: pick(language, 'Gallery khol raha hoon.', 'गैलरी खोल रहा हूँ।', 'Opening Gallery.'),
      intent: 'OPEN_GALLERY',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 5. Installed Apps
  const appKeywords = [
    'whatsapp',
    'youtube',
    'chrome',
    'instagram',
    'maps',
    'calculator',
    'clock',
    'play store',
    'gmail',
  ];
  const matchedApp = appKeywords.find((app) => lower.includes(app));
  if (matchedApp || containsAny(lower, ['open ', 'kholo', 'launch', 'chalao', 'खोलो'])) {
    const appName =
      matchedApp?.replace(/^./, (c) => c.toUpperCase()) ||
      text.replace(/(jarvis|open|launch|app|kholo|chalao|खोलो)/gi, '').trim();
    if (appName) {
      return {
        reply: pick(
          language,
          `${appName} open kar raha hoon.`,
          `${appName} खोल रहा हूँ।`,
          `Opening ${appName}.`
        ),
        intent: 'OPEN_APP',
        actionParams: { targetApp: appName },
        model: 'offline-engine',
      };
    }
  }

  // 6. Reminders
  if (containsAny(lower, ['remind', 'reminder', 'alarm', 'schedule', 'yaad dilana', 'रिमाइंडर', 'याद'])) {
    const timeMatch = text.match(/\b(\d{1,2}(?::\d{2})?\s?(?:am|pm|baje|बजे)?)\b/i)?.[0] ?? 'Today';
    const title =
      text
        .replace(/(remind me|reminder|lagao|set|add|schedule|yaad dilana|at|on|ka|ki|के लिए|रिमाइंडर)/gi, '')
        .replace(timeMatch, '')
        .trim() || 'Daily Reminder';

    return {
      reply: pick(
        language,
        `Theek hai, '${title}' ka reminder (${timeMatch}) schedule mein add kar diya hai.`,
        `ठीक है, '${title}' का रिमाइंडर (${timeMatch}) शेड्यूल में जोड़ दिया गया है।`,
        `Added '${title}' reminder for ${timeMatch}.`
      ),
      intent: 'ADD_REMINDER',
      actionParams: { reminderTitle: title, reminderTime: timeMatch },
      model: 'offline-engine',
    };
  }

  // 7. Battery & Device Info
  if (containsAny(lower, ['battery', 'ram', 'storage', 'device', 'phone info', 'बैटरी', 'रैम', 'स्टोरेज'])) {
    const chargeText = device.isCharging ? 'Charging' : 'On battery';
    return {
      reply: pick(
        language,
        `Battery ${device.batteryLevel}% hai (${chargeText}). Free RAM ${device.availableRamMb} MB aur storage ${device.freeStorageGb.toFixed(1)} GB free hai.`,
        `बैटरी ${device.batteryLevel}% है। खाली रैम ${device.availableRamMb} MB और स्टोरेज ${device.freeStorageGb.toFixed(1)} GB उपलब्ध है।`,
        `Battery is ${device.batteryLevel}% (${chargeText}). ${device.availableRamMb} MB RAM and ${device.freeStorageGb.toFixed(1)} GB storage available.`
      ),
      intent: 'SHOW_DEVICE_INFO',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 8. Time & Date
  if (containsAny(lower, ['time', 'samay', 'kitne baje', 'date', 'tarikh', 'समय', 'तारीख', 'बजे'])) {
    const now = new Date();
    const timeStr = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    const dateStr = now.toLocaleDateString([], { day: '2-digit', month: 'short', year: 'numeric' });
    return {
      reply: pick(
        language,
        `Abhi ${timeStr} ho rahe hain, aur aaj ki tarikh ${dateStr} hai.`,
        `अभी ${timeStr} बज रहे हैं और आज की तारीख ${dateStr} है।`,
        `The time is ${timeStr} on ${dateStr}.`
      ),
      intent: 'NONE',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 9. Hands-Free & Screen Touch Mode
  if (containsAny(lower, ['hands free', 'hands-free', 'hand free', 'handfree', 'screen touch', 'touch mode', 'हैंड्स फ्री'])) {
    const turnOff = containsAny(lower, ['off', 'band', 'stop', 'touch', 'बंद', 'टच']);
    return {
      reply: turnOff
        ? pick(
            language,
            'Screen Touch mode active kar diya hai. Baat karne ke liye Arc Core tap ya hold karein.',
            'स्क्रीन टच मोड चालू कर दिया गया है। बोलने के लिए आर्क कोर को टैप या होल्ड करें।',
            'Switched to Screen Touch mode. Tap or hold the Arc Core to speak.'
          )
        : pick(
            language,
            'Hands-Free mode active kar diya hai. Main lagataar aapki aawaz sununga.',
            'हैंड्स-फ्री मोड चालू कर दिया गया है। अब मैं लगातार आपकी आवाज़ सुनूँगा।',
            'Hands-Free mode activated. I will listen continuously after every reply.'
          ),
      intent: turnOff ? 'HANDS_FREE_OFF' : 'HANDS_FREE_ON',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 10. Clear Chat
  if (containsAny(lower, ['clear chat', 'clear history', 'history saaf', 'चैट साफ'])) {
    return {
      reply: pick(
        language,
        'Chat history saaf kar di gayi hai.',
        'चैट इतिहास साफ़ कर दिया गया है।',
        'Conversation history cleared.'
      ),
      intent: 'CLEAR_HISTORY',
      actionParams: {},
      model: 'offline-engine',
    };
  }

  // 11. Greeting / Help
  return {
    reply: pick(
      language,
      "Abhi offline mode active hai. Basic commands jaise 'torch on', 'battery kitni hai', 'camera kholo', ya 'reminder lagao' try karein.",
      "अभी ऑफलाइन मोड सक्रिय है। कृपया 'टॉर्च चालू करो', 'बैटरी कितनी है', 'कैमरा खोलो' या 'रिमाइंडर लगाओ' बोलें।",
      "Offline mode is active. Try local commands like 'torch on', 'battery status', 'open camera', or 'set reminder'."
    ),
    intent: 'NONE',
    actionParams: {},
    model: 'offline-engine',
  };
}
