import React, { useState } from 'react';
import { Bell, CalendarClock, Plus, Trash2 } from 'lucide-react';
import type { ReminderItem } from '../types/jarvis';

interface ScheduleWorkspaceProps {
  reminders: ReminderItem[];
  onAddReminder: (title: string, timeLabel: string) => void;
  onToggleReminder: (id: string) => void;
  onDeleteReminder: (id: string) => void;
}

export function ScheduleWorkspace({
  reminders,
  onAddReminder,
  onToggleReminder,
  onDeleteReminder,
}: ScheduleWorkspaceProps) {
  const [title, setTitle] = useState('');
  const [timeLabel, setTimeLabel] = useState('08:00 AM');

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    onAddReminder(title.trim(), timeLabel.trim() || 'Today');
    setTitle('');
  };

  const pendingCount = reminders.filter((r) => !r.isDone).length;

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <section className="lg:col-span-5 bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 space-y-5 h-fit">
        <div>
          <h2 className="font-display text-xl font-semibold text-slate-100">
            Add Daily Reminder
          </h2>
          <p className="mt-1 text-sm text-slate-400">
            Create reminders manually or speak commands like &ldquo;Subah 7 baje gym ka reminder lagao&rdquo;.
          </p>
        </div>

        <form onSubmit={handleAdd} className="space-y-4">
          <div>
            <label htmlFor="reminder-title" className="block text-xs text-slate-400 mb-1.5">
              Reminder Title
            </label>
            <input
              id="reminder-title"
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g., Morning Medicine / Client Call"
              className="w-full h-11 px-4 bg-[#070B12] border border-slate-800 focus:border-sky-500 rounded-xl text-sm text-slate-100 placeholder:text-slate-500 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="reminder-time" className="block text-xs text-slate-400 mb-1.5">
              Schedule Time
            </label>
            <input
              id="reminder-time"
              type="text"
              value={timeLabel}
              onChange={(e) => setTimeLabel(e.target.value)}
              placeholder="e.g., 08:30 AM"
              className="w-full h-11 px-4 bg-[#070B12] border border-slate-800 focus:border-sky-500 rounded-xl text-sm text-slate-100 placeholder:text-slate-500 focus:outline-none tabular-nums"
            />
          </div>

          <button
            type="submit"
            disabled={!title.trim()}
            className="w-full h-11 px-5 rounded-xl bg-sky-500 hover:bg-sky-400 disabled:bg-slate-800 disabled:text-slate-500 text-slate-950 font-semibold text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            Save to Schedule
          </button>
        </form>
      </section>

      <section className="lg:col-span-7 bg-[#0E1520] border border-slate-800/90 rounded-2xl p-6 space-y-4">
        <div className="flex items-center justify-between border-b border-slate-800/80 pb-4">
          <div className="flex items-center gap-2.5">
            <CalendarClock className="w-5 h-5 text-sky-400" />
            <h2 className="font-display text-xl font-semibold text-slate-100">
              Daily Schedule
            </h2>
          </div>
          <span className="text-xs text-slate-400 tabular-nums">
            {pendingCount} active · {reminders.length} total
          </span>
        </div>

        {reminders.length === 0 ? (
          <div className="py-12 text-center space-y-2">
            <Bell className="w-8 h-8 text-slate-600 mx-auto" />
            <p className="text-sm text-slate-400">
              No reminders scheduled yet. Add one on the left or ask JARVIS by voice.
            </p>
          </div>
        ) : (
          <ul className="divide-y divide-slate-800/70">
            {reminders.map((item) => (
              <li
                key={item.id}
                className="py-3.5 flex items-center justify-between gap-4"
              >
                <label className="flex items-center gap-3.5 flex-1 min-w-0 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={item.isDone}
                    onChange={() => onToggleReminder(item.id)}
                    className="w-5 h-5 accent-sky-500 rounded cursor-pointer shrink-0"
                  />
                  <div className="min-w-0">
                    <p
                      className={`text-sm font-medium truncate ${
                        item.isDone ? 'line-through text-slate-500' : 'text-slate-100'
                      }`}
                    >
                      {item.title}
                    </p>
                    <p className="text-xs text-sky-400 tabular-nums mt-0.5">
                      {item.timeLabel}
                    </p>
                  </div>
                </label>

                <button
                  type="button"
                  onClick={() => onDeleteReminder(item.id)}
                  aria-label={`Delete ${item.title}`}
                  className="min-w-[44px] min-h-[44px] flex items-center justify-center text-slate-400 hover:text-red-400 rounded-lg transition-colors cursor-pointer"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
