import React, { useState } from 'react';
import { Check, CheckCircle2, Copy, Download, ShieldCheck, Smartphone, Terminal } from 'lucide-react';

interface PhoneInstallGuideProps {
  backendUrl: string;
  apiConfigured: boolean;
}

const WORKFLOW_YAML = `name: Build JARVIS APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4
      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: 8.7
      - name: Build Debug APK
        run: gradle assembleDebug --no-daemon
      - name: Prepare Direct APK File
        run: cp app/build/outputs/apk/debug/app-debug.apk JARVIS-RealmeC1.apk
      - name: Publish Direct APK to GitHub Releases
        uses: softprops/action-gh-release@v2
        with:
          tag_name: jarvis-latest
          name: JARVIS Realme C1 APK
          files: JARVIS-RealmeC1.apk
      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: jarvis-realme-c1-debug-apk
          path: JARVIS-RealmeC1.apk`;

export function PhoneInstallGuide({ backendUrl, apiConfigured }: PhoneInstallGuideProps) {
  const effectiveUrl = backendUrl || window.location.origin;
  const [copiedWorkflow, setCopiedWorkflow] = useState(false);

  const handleCopyWorkflow = async () => {
    try {
      await navigator.clipboard.writeText(WORKFLOW_YAML);
      setCopiedWorkflow(true);
      window.setTimeout(() => setCopiedWorkflow(false), 2000);
    } catch {
      // Clipboard fallback ignored if blocked
    }
  };

  return (
    <div className="space-y-6">
      <section className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 md:p-8 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div className="space-y-2 max-w-2xl">
          <h2 className="font-display text-2xl font-semibold text-slate-100">
            GitHub se Direct APK Download (Realme C1)
          </h2>
          <p className="text-sm text-slate-300 leading-relaxed">
            This project is tuned for Android 9 (API 28) with 2GB RAM and 16GB storage. Upload the project to your GitHub repo and GitHub Actions automatically builds a direct <code className="font-mono text-sky-300">JARVIS-RealmeC1.apk</code> in Releases—no laptop needed.
          </p>
          <p className="text-xs text-slate-400 font-mono tabular-nums pt-1">
            Wired Backend Endpoint: {effectiveUrl}/api/jarvis/chat ·{' '}
            {apiConfigured ? 'Gemini Backend Ready' : 'Configure GEMINI_API_KEY in Secrets'}
          </p>
        </div>

        <a
          href="/api/android-project.zip"
          className="h-12 px-6 rounded-xl bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold text-sm inline-flex items-center justify-center gap-2 whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          Download Project ZIP
        </a>
      </section>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Method 1: GitHub Cloud APK Build + Direct Release APK */}
        <article className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 space-y-5">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-sky-500/15 border border-sky-500/30 flex items-center justify-center text-sky-400">
              <Smartphone className="w-5 h-5" />
            </div>
            <div>
              <h3 className="font-display text-lg font-semibold text-slate-100">
                01. GitHub se APK Banaye aur Download Karein
              </h3>
              <p className="text-xs text-slate-400">Direct .apk download from GitHub Releases (~3 mins)</p>
            </div>
          </div>

          <ol className="space-y-3 text-sm text-slate-300 leading-relaxed list-decimal list-inside">
            <li>
              Upar <strong className="text-white">Download Project ZIP</strong> par tap karein aur ZArchiver/Files se <code className="font-mono text-sky-300">JarvisAndroid</code> folder extract karein.
            </li>
            <li>
              GitHub par ek naya repository banayein aur <code className="font-mono text-sky-300">JarvisAndroid</code> ke andar ki saari files push/upload karein (dhyan rakhein <code className="font-mono text-sky-300">.github/workflows/build-apk.yml</code> repo root mein ho).
            </li>
            <li>
              Repo ke <strong className="text-white">Actions</strong> tab mein jayein aur <strong className="text-white">Build JARVIS APK</strong> workflow ko run hone dein (~3 minute).
            </li>
            <li>
              Build green tick hone ke baad repo ke <strong className="text-white">Releases</strong> section mein jayein aur seedha <code className="font-mono text-sky-300">JARVIS-RealmeC1.apk</code> par tap karke download karein (ya Actions Artifacts se download karke unzip karein).
            </li>
            <li>
              Phone mein downloaded <code className="font-mono text-sky-300">JARVIS-RealmeC1.apk</code> tap karein, &quot;Install unknown apps&quot; allow karein, aur install complete karein.
            </li>
          </ol>

          <div className="rounded-xl bg-[#070B12] border border-slate-800 p-4 space-y-2.5">
            <div className="flex items-center justify-between gap-3">
              <p className="text-xs text-slate-300 font-medium">
                Mobile Chrome mein <code className="font-mono text-sky-300">.github</code> folder hide ho toh GitHub par <strong className="text-white">Add file → Create new file</strong> mein <code className="font-mono text-sky-300">.github/workflows/build-apk.yml</code> banakar paste karein:
              </p>
              <button
                type="button"
                onClick={handleCopyWorkflow}
                className="h-9 px-3 rounded-lg border border-slate-700 bg-slate-900 hover:border-sky-500/50 text-slate-200 text-xs inline-flex items-center gap-1.5 shrink-0 cursor-pointer"
              >
                {copiedWorkflow ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5 text-sky-400" />}
                {copiedWorkflow ? 'Copied' : 'Copy YAML'}
              </button>
            </div>
          </div>
        </article>

        {/* Method 2: Termux Git Push or Direct On-Device Build */}
        <article className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 space-y-5">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-sky-500/15 border border-sky-500/30 flex items-center justify-center text-sky-400">
              <Terminal className="w-5 h-5" />
            </div>
            <div>
              <h3 className="font-display text-lg font-semibold text-slate-100">
                02. Phone Termux se GitHub Push ya Local Build
              </h3>
              <p className="text-xs text-slate-400">Includes hidden .github workflow automatically</p>
            </div>
          </div>

          <ol className="space-y-3 text-sm text-slate-300 leading-relaxed list-decimal list-inside">
            <li>
              <strong className="text-white">Fastest GitHub Push (Termux):</strong> Hidden <code className="font-mono text-sky-300">.github</code> folder ke saath upload karne ke liye:
              <pre className="mt-2 p-3 rounded-xl bg-[#070B12] border border-slate-800 font-mono text-xs text-sky-300 overflow-x-auto">
{`pkg install git -y
cd ~/storage/downloads/JarvisAndroid
git init && git add -A && git commit -m "JARVIS APK"
git branch -M main
git remote add origin https://github.com/<USER>/<REPO>.git
git push -u origin main`}
              </pre>
            </li>
            <li>
              <strong className="text-white">Offline Local APK Build (No GitHub):</strong>
              <pre className="mt-2 p-3 rounded-xl bg-[#070B12] border border-slate-800 font-mono text-xs text-sky-300 overflow-x-auto">
{`pkg update && pkg install openjdk-17 gradle
gradle assembleDebug --no-daemon`}
              </pre>
            </li>
            <li>
              Local build output: <code className="font-mono text-sky-300">app/build/outputs/apk/debug/app-debug.apk</code>
            </li>
          </ol>
        </article>
      </div>

      {/* Security & Lightweight Engineering Summary */}
      <section className="bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="space-y-1.5">
          <div className="inline-flex items-center gap-2 text-sm font-semibold text-slate-100">
            <ShieldCheck className="w-4 h-4 text-sky-400" />
            Zero Keys in APK
          </div>
          <p className="text-xs text-slate-400 leading-relaxed">
            Gemini API keys remain strictly on the Express backend. The Android app sends HTTPS requests to <code className="font-mono text-slate-300">/api/jarvis/chat</code>.
          </p>
        </div>

        <div className="space-y-1.5">
          <div className="inline-flex items-center gap-2 text-sm font-semibold text-slate-100">
            <CheckCircle2 className="w-4 h-4 text-sky-400" />
            Call & SMS Safety Lock
          </div>
          <p className="text-xs text-slate-400 leading-relaxed">
            Voice and AI intents only open a confirmation dialog. Calls and SMS messages never execute automatically without explicit approval.
          </p>
        </div>

        <div className="space-y-1.5">
          <div className="inline-flex items-center gap-2 text-sm font-semibold text-slate-100">
            <Smartphone className="w-4 h-4 text-sky-400" />
            Tuned for 2GB RAM
          </div>
          <p className="text-xs text-slate-400 leading-relaxed">
            Uses <code className="font-mono text-slate-300">HttpURLConnection</code>, vector drawables, R8 shrinking, ABI filters, and capped 60-message memory lists.
          </p>
        </div>
      </section>
    </div>
  );
}
