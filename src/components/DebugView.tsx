import { RefreshCw, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { DebugLogEntry } from '../core/types';
import { clearDebugLogs, readDebugLogs } from '../engines/debugLogger';

export function DebugView() {
  const [logs, setLogs] = useState<DebugLogEntry[]>(() => readDebugLogs());

  const handleRefresh = () => {
    setLogs(readDebugLogs());
  };

  const handleClear = () => {
    clearDebugLogs();
    setLogs([]);
  };

  return (
    <div className="mx-auto max-w-[1440px] space-y-6 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="font-display text-2xl font-bold text-white sm:text-3xl">
            وحدة التشخيص التقني (المحلية)
          </h1>
          <p className="text-sm text-zinc-400">
            سجل محلي على جهازك يعرض تحليل Nuvio Manifest وJSON وجلب الكتالوجات واستخراج الروابط وفحصها دون إرسال أي بيانات لخادم مركزي.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleRefresh}
            className="inline-flex items-center gap-1.5 rounded-xl border border-white/15 bg-zinc-950 px-4 py-2 text-xs font-semibold text-zinc-200 hover:border-amber-400"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            <span>تحديث السجل</span>
          </button>
          <button
            type="button"
            onClick={handleClear}
            className="inline-flex items-center gap-1.5 rounded-xl border border-rose-500/30 bg-zinc-950 px-4 py-2 text-xs font-semibold text-rose-300 hover:bg-rose-950/30"
          >
            <Trash2 className="h-3.5 w-3.5" />
            <span>مسح السجل</span>
          </button>
        </div>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-white/10 bg-zinc-950">
        <table className="w-full text-right text-xs">
          <thead className="border-b border-white/10 bg-black text-zinc-400">
            <tr>
              <th className="px-4 py-3 font-semibold">الوقت</th>
              <th className="px-4 py-3 font-semibold">الإضافة</th>
              <th className="px-4 py-3 font-semibold">النوع</th>
              <th className="px-4 py-3 font-semibold">المرحلة</th>
              <th className="px-4 py-3 font-semibold">الحالة</th>
              <th className="px-4 py-3 font-semibold">الزمن</th>
              <th className="px-4 py-3 font-semibold">التفاصيل والنتيجة</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-white/10">
            {logs.length === 0 ? (
              <tr>
                <td colSpan={7} className="px-4 py-10 text-center text-zinc-500">
                  لا توجد عمليات مسجلة بعد. أضف مصدر Nuvio أو JSON لمراقبة الخطوات هنا.
                </td>
              </tr>
            ) : (
              logs.map((log) => (
                <tr key={log.id} className="hover:bg-white/[0.02]">
                  <td className="whitespace-nowrap px-4 py-3 font-mono tabular-nums text-zinc-400">
                    {new Date(log.timestamp).toLocaleTimeString('ar-EG')}
                  </td>
                  <td className="px-4 py-3 font-semibold text-zinc-100">
                    {log.pluginName}
                  </td>
                  <td className="px-4 py-3 font-mono text-amber-400">{log.protocol}</td>
                  <td className="px-4 py-3 font-mono text-zinc-300">{log.stage}</td>
                  <td className="px-4 py-3 tabular-nums">
                    <span
                      className={
                        log.success ? 'text-emerald-400 font-semibold' : 'text-rose-400 font-semibold'
                      }
                    >
                      {log.success ? 'نجاح' : 'فشل'}
                      {log.statusCode ? ` (${log.statusCode})` : ''}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 font-mono tabular-nums text-zinc-300">
                    {log.latencyMs}ms
                  </td>
                  <td className="px-4 py-3 text-zinc-300">
                    <p>{log.message}</p>
                    {log.details && (
                      <p className="mt-1 text-[11px] text-zinc-500">{log.details}</p>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
