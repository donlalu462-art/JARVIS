import 'dotenv/config';
import express, { type Request, type Response } from 'express';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import JSZip from 'jszip';
import { GoogleGenAI, ThinkingLevel, Type } from '@google/genai';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ANDROID_DIR = path.resolve(__dirname, 'android');
const PORT = Number(process.env.PORT) || 3000;

const ai = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY || '',
  httpOptions: {
    headers: {
      'User-Agent': 'aistudio-build',
    },
  },
});

interface ChatHistoryEntry {
  role: 'user' | 'assistant';
  text: string;
}

interface DeviceContext {
  batteryLevel?: number;
  isCharging?: boolean;
  availableRamMb?: number;
  totalRamMb?: number;
  freeStorageGb?: number;
  networkType?: string;
  flashlightOn?: boolean;
  remindersCount?: number;
}

interface AndroidFileEntry {
  path: string;
  content: string;
  size: number;
}

function collectAndroidFiles(dir: string, baseDir: string = dir): AndroidFileEntry[] {
  if (!fs.existsSync(dir)) return [];
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const results: AndroidFileEntry[] = [];

  for (const entry of entries) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectAndroidFiles(fullPath, baseDir));
    } else if (entry.isFile()) {
      const relPath = path.relative(baseDir, fullPath).replace(/\\/g, '/');
      const content = fs.readFileSync(fullPath, 'utf8');
      results.push({
        path: relPath,
        content,
        size: Buffer.byteLength(content, 'utf8'),
      });
    }
  }

  return results.sort((a, b) => a.path.localeCompare(b.path));
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  app.get('/api/health', (_req: Request, res: Response) => {
    res.json({
      ok: true,
      model: 'gemini-4-hydrogen',
      apiConfigured: Boolean(process.env.GEMINI_API_KEY),
      appUrl: process.env.APP_URL || '',
    });
  });

  app.post('/api/jarvis/chat', async (req: Request, res: Response) => {
    try {
      const { message, language = 'hinglish', history = [], deviceContext = {} } = req.body as {
        message?: string;
        language?: 'hinglish' | 'hindi' | 'english';
        history?: ChatHistoryEntry[];
        deviceContext?: DeviceContext;
      };

      if (!message || typeof message !== 'string' || !message.trim()) {
        res.status(400).json({ error: 'Message is required.' });
        return;
      }

      if (!process.env.GEMINI_API_KEY) {
        res.status(503).json({
          error: 'GEMINI_API_KEY is not configured. Add it in Settings > Secrets.',
        });
        return;
      }

      const trimmedMessage = message.trim().slice(0, 2000);
      const safeHistory = Array.isArray(history) ? history.slice(-8) : [];

      const languageRule =
        language === 'hindi'
          ? 'Respond strictly in natural, conversational Hindi using Devanagari script (e.g., "जी सर, मैं आपकी मदद करने के लिए तैयार हूँ।"). Keep sentences clear for Android Hindi TTS.'
          : language === 'english'
            ? 'Respond strictly in clear, concise, polite English.'
            : 'Respond in natural Indian Hinglish using Latin script (e.g., "Ji bilkul, main abhi flashlight on kar raha hoon."). Keep pronunciation smooth for speech synthesis.';

      const systemInstruction = [
        'You are JARVIS, a lightweight, helpful Android personal AI assistant designed for a Realme C1 (2GB RAM, Android 9).',
        languageRule,
        'Keep replies concise (1 to 3 short sentences), natural for voice output, and NEVER use markdown formatting like **, ##, or bullet lists.',
        'Analyze the user request and set the appropriate intent:',
        '- FLASHLIGHT_ON / FLASHLIGHT_OFF: when user asks to turn torch/flashlight on or off.',
        '- OPEN_APP: when user asks to open a third-party app (WhatsApp, YouTube, Chrome, Instagram, Maps, Calculator, Clock, Play Store, etc.); set targetApp.',
        '- OPEN_SETTINGS / OPEN_CAMERA / OPEN_GALLERY: for system Settings, Camera, or Gallery/Photos.',
        '- PREPARE_CALL: when user wants to call someone or dial a number. Set contactName and/or phoneNumber. NEVER say the call has started—say you have prepared it and need confirmation.',
        '- PREPARE_SMS: when user wants to send a text/SMS. Set contactName, phoneNumber, and smsBody. NEVER say the SMS was sent—say you need confirmation first.',
        '- ADD_REMINDER: when user wants to create a reminder, alarm, or schedule entry. Set reminderTitle and reminderTime.',
        '- SHOW_DEVICE_INFO: when user asks about battery, RAM, storage, or phone status.',
        '- HANDS_FREE_ON / HANDS_FREE_OFF: when user asks to enable/disable hands-free continuous voice mode or switch back to screen touch mode.',
        '- CLEAR_HISTORY: when user asks to clear chat or conversation history.',
        '- NONE: for general Q&A, conversation, translations, or advice.',
        `Current device telemetry: Battery ${deviceContext.batteryLevel ?? 78}% (${deviceContext.isCharging ? 'Charging' : 'On battery'}), RAM ${deviceContext.availableRamMb ?? 740}MB free of ${deviceContext.totalRamMb ?? 2048}MB, Storage ${deviceContext.freeStorageGb ?? 5.4}GB free, Network ${deviceContext.networkType ?? 'Wi-Fi'}, Flashlight ${deviceContext.flashlightOn ? 'ON' : 'OFF'}, Saved reminders ${deviceContext.remindersCount ?? 0}.`,
      ].join('\n');

      const conversationText = safeHistory
        .map((item) => `${item.role === 'user' ? 'User' : 'JARVIS'}: ${item.text}`)
        .join('\n');

      const prompt = conversationText
        ? `Recent conversation:\n${conversationText}\n\nUser: ${trimmedMessage}`
        : trimmedMessage;

      const response = await ai.models.generateContent({
        model: 'gemini-4-hydrogen',
        contents: prompt,
        config: {
          systemInstruction,
          thinkingConfig: { thinkingLevel: ThinkingLevel.LOW },
          responseMimeType: 'application/json',
          responseSchema: {
            type: Type.OBJECT,
            properties: {
              reply: {
                type: Type.STRING,
                description: 'Voice-friendly conversational reply without markdown symbols.',
              },
              intent: {
                type: Type.STRING,
                description:
                  'One of: NONE, FLASHLIGHT_ON, FLASHLIGHT_OFF, OPEN_APP, OPEN_SETTINGS, OPEN_CAMERA, OPEN_GALLERY, PREPARE_CALL, PREPARE_SMS, ADD_REMINDER, SHOW_DEVICE_INFO, HANDS_FREE_ON, HANDS_FREE_OFF, CLEAR_HISTORY',
              },
              targetApp: {
                type: Type.STRING,
                description: 'App name if intent is OPEN_APP, otherwise empty string.',
              },
              contactName: {
                type: Type.STRING,
                description: 'Contact name if PREPARE_CALL or PREPARE_SMS, otherwise empty string.',
              },
              phoneNumber: {
                type: Type.STRING,
                description: 'Phone number if provided, otherwise empty string.',
              },
              smsBody: {
                type: Type.STRING,
                description: 'Message text if intent is PREPARE_SMS, otherwise empty string.',
              },
              reminderTitle: {
                type: Type.STRING,
                description: 'Reminder title if intent is ADD_REMINDER, otherwise empty string.',
              },
              reminderTime: {
                type: Type.STRING,
                description: 'Reminder time if intent is ADD_REMINDER, otherwise empty string.',
              },
            },
            required: ['reply', 'intent'],
          },
        },
      });

      const rawText = (response.text ?? '{}').trim();
      let parsed: Record<string, string> = {};
      try {
        parsed = JSON.parse(rawText) as Record<string, string>;
      } catch {
        parsed = { reply: rawText || 'Maaf kijiye, main samajh nahi paaya.', intent: 'NONE' };
      }

      res.json({
        reply: parsed.reply || 'Ji, main sun raha hoon.',
        intent: parsed.intent || 'NONE',
        actionParams: {
          targetApp: parsed.targetApp || '',
          contactName: parsed.contactName || '',
          phoneNumber: parsed.phoneNumber || '',
          smsBody: parsed.smsBody || '',
          reminderTitle: parsed.reminderTitle || '',
          reminderTime: parsed.reminderTime || '',
        },
        model: 'gemini-4-hydrogen',
      });
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Failed to contact Gemini backend.';
      const status =
        message.includes('API_KEY_INVALID') || message.includes('400')
          ? 400
          : message.includes('PERMISSION_DENIED') || message.includes('403')
            ? 403
            : message.includes('RESOURCE_EXHAUSTED') || message.includes('429')
              ? 429
              : 500;
      res.status(status).json({ error: message });
    }
  });

  app.get('/api/android-files', (_req: Request, res: Response) => {
    try {
      const files = collectAndroidFiles(ANDROID_DIR);
      res.json({ files });
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Failed to list Android project files.';
      res.status(500).json({ error: message });
    }
  });

  app.get('/api/android-project.zip', async (req: Request, res: Response) => {
    try {
      const files = collectAndroidFiles(ANDROID_DIR);
      if (files.length === 0) {
        res.status(404).json({ error: 'Android project directory not found.' });
        return;
      }

      const zip = new JSZip();
      const originUrl =
        process.env.APP_URL || `${req.protocol}://${req.get('host') || `localhost:${PORT}`}`;

      for (const file of files) {
        let content = file.content;
        if (file.path === 'app/build.gradle.kts' && originUrl.startsWith('http')) {
          content = content.replace(
            'https://YOUR_JARVIS_BACKEND_URL.run.app',
            originUrl.replace(/\/$/, '')
          );
        }
        zip.file(`JarvisAndroid/${file.path}`, content);
      }

      const zipBuffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 9 },
      });

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="jarvis-android-project.zip"');
      res.send(zipBuffer);
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Failed to generate Android ZIP.';
      res.status(500).json({ error: message });
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req: Request, res: Response) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`JARVIS server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer();
