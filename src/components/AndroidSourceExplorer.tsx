import React, { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Search } from 'lucide-react';
import type { AndroidProjectFile } from '../types/jarvis';

interface AndroidSourceExplorerProps {
  files: AndroidProjectFile[];
  isLoading: boolean;
  error: string | null;
}

export function AndroidSourceExplorer({
  files,
  isLoading,
  error,
}: AndroidSourceExplorerProps) {
  const [selectedPath, setSelectedPath] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState('');
  const [copied, setCopied] = useState(false);

  const filteredFiles = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return files;
    return files.filter((f) => f.path.toLowerCase().includes(q));
  }, [files, searchQuery]);

  const activeFile = useMemo(() => {
    if (selectedPath) {
      const found = files.find((f) => f.path === selectedPath);
      if (found) return found;
    }
    return (
      files.find((f) => f.path.endsWith('MainActivity.kt')) ||
      files[0] ||
      null
    );
  }, [files, selectedPath]);

  const handleCopy = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Fallback ignored if clipboard blocked
    }
  };

  if (isLoading) {
    return (
      <div className="bg-[#0E1520] border border-slate-800 rounded-2xl p-8 text-sm text-slate-400">
        Loading native Android Kotlin & Gradle project files...
      </div>
    );
  }

  if (error) {
    return (
      <div className="bg-[#0E1520] border border-red-500/40 rounded-2xl p-8 text-sm text-red-300">
        {error}
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
      {/* File Tree */}
      <aside className="lg:col-span-4 bg-[#0E1520] border border-slate-800/90 rounded-2xl p-4 flex flex-col gap-3 max-h-[680px]">
        <div className="flex items-center justify-between px-1">
          <h2 className="font-display text-base font-semibold text-slate-100">
            Android Project Tree
          </h2>
          <span className="text-xs text-slate-400 tabular-nums">{files.length} files</span>
        </div>

        <div className="relative">
          <Search className="w-4 h-4 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Filter Kotlin, Gradle, Manifest..."
            className="w-full h-10 pl-9 pr-3 bg-[#070B12] border border-slate-800 focus:border-sky-500 rounded-xl text-xs text-slate-100 placeholder:text-slate-500 focus:outline-none"
          />
        </div>

        <div className="flex-1 overflow-y-auto space-y-1 pr-1">
          {filteredFiles.map((file) => {
            const isSelected = activeFile?.path === file.path;
            const shortName = file.path.split('/').pop() || file.path;
            const folder = file.path.includes('/')
              ? file.path.slice(0, file.path.lastIndexOf('/'))
              : 'root';

            return (
              <button
                key={file.path}
                type="button"
                onClick={() => setSelectedPath(file.path)}
                className={`w-full text-left px-3 py-2.5 rounded-xl border transition-colors cursor-pointer ${
                  isSelected
                    ? 'bg-sky-500/12 border-sky-500/40 text-sky-200'
                    : 'bg-transparent border-transparent hover:bg-[#131C2B] text-slate-300'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-2 text-xs font-medium truncate">
                    <FileCode2 className="w-3.5 h-3.5 text-sky-400 shrink-0" />
                    <span className="truncate">{shortName}</span>
                  </span>
                  <span className="text-[11px] text-slate-500 font-mono tabular-nums shrink-0">
                    {(file.size / 1024).toFixed(1)} KB
                  </span>
                </div>
                <p className="text-[11px] text-slate-500 truncate mt-0.5 pl-5">{folder}</p>
              </button>
            );
          })}
        </div>
      </aside>

      {/* Code Viewer */}
      <section className="lg:col-span-8 bg-[#0E1520] border border-slate-800/90 rounded-2xl overflow-hidden flex flex-col max-h-[680px]">
        {activeFile ? (
          <>
            <div className="px-5 py-3.5 border-b border-slate-800 flex flex-wrap items-center justify-between gap-3">
              <div className="min-w-0">
                <p className="font-mono text-xs text-slate-100 truncate">{activeFile.path}</p>
                <p className="text-xs text-slate-400 tabular-nums mt-0.5">
                  {activeFile.content.split('\n').length} lines ·{' '}
                  {(activeFile.size / 1024).toFixed(1)} KB
                </p>
              </div>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleCopy}
                  className="h-9 px-3 rounded-lg bg-[#070B12] border border-slate-800 hover:border-slate-700 text-xs font-medium text-slate-200 inline-flex items-center gap-1.5 cursor-pointer"
                >
                  {copied ? (
                    <>
                      <Check className="w-3.5 h-3.5 text-emerald-400" />
                      Copied
                    </>
                  ) : (
                    <>
                      <Copy className="w-3.5 h-3.5 text-slate-400" />
                      Copy File
                    </>
                  )}
                </button>

                <a
                  href="/api/android-project.zip"
                  className="h-9 px-3 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-semibold inline-flex items-center gap-1.5"
                >
                  <Download className="w-3.5 h-3.5" />
                  Download ZIP
                </a>
              </div>
            </div>

            <pre className="flex-1 overflow-auto p-5 text-xs leading-relaxed font-mono text-slate-200 bg-[#070B12]">
              <code>{activeFile.content}</code>
            </pre>
          </>
        ) : (
          <div className="p-8 text-sm text-slate-400">Select a file to inspect source code.</div>
        )}
      </section>
    </div>
  );
}
