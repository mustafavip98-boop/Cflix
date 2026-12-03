import { DebugLogEntry } from '../core/types';
import { redactSensitiveData } from '../core/resolver';

const DEBUG_LOGS_KEY = 'ciflix.debug.logs.v2';
const MAX_LOGS = 150;

export function readDebugLogs(): DebugLogEntry[] {
  try {
    const raw = window.localStorage.getItem(DEBUG_LOGS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as DebugLogEntry[]) : [];
  } catch {
    return [];
  }
}

export function pushDebugLog(
  entry: Omit<DebugLogEntry, 'id' | 'timestamp'>
): DebugLogEntry {
  const full: DebugLogEntry = {
    ...entry,
    id: `dbg_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    timestamp: new Date().toISOString(),
    message: redactSensitiveData(entry.message),
    details: entry.details ? redactSensitiveData(entry.details) : undefined,
  };
  try {
    const next = [full, ...readDebugLogs()].slice(0, MAX_LOGS);
    window.localStorage.setItem(DEBUG_LOGS_KEY, JSON.stringify(next));
  } catch {
    // ignore quota
  }
  return full;
}

export function clearDebugLogs(): void {
  try {
    window.localStorage.removeItem(DEBUG_LOGS_KEY);
  } catch {
    // ignore
  }
}
