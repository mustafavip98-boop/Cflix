import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  CheckSquare,
  Cpu,
  Download,
  RefreshCw,
  Search,
  ShieldAlert,
  Square,
  Trash2,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  formatCloudStreamLanguage,
  formatCloudStreamTvType,
  formatPluginFileSize,
} from '../core/cloudstreamAdapter';
import { CloudStreamPluginEntry, PluginRecord } from '../core/types';
import { buildProxiedImageUrl, isLocalOrRelativeAsset } from '../engines/imageCache';
import {
  inspectAndInstallCloudStreamPlugins,
  uninstallCloudStreamPlugin,
} from '../engines/pluginManager';

interface CloudStreamRepoViewProps {
  repo: PluginRecord;
  onBack: () => void;
  onRepoUpdated: () => Promise<void>;
}

function CsImage({
  src,
  alt,
  fallbackText,
  className,
}: {
  src?: string;
  alt: string;
  fallbackText: string;
  className: string;
}) {
  const [imgSrc, setImgSrc] = useState(src);
  const [triedProxy, setTriedProxy] = useState(false);
  const [failed, setFailed] = useState(false);

  if (!imgSrc || failed) {
    return (
      <div
        className={`flex shrink-0 items-center justify-center rounded-xl border border-white/10 bg-black font-display text-sm font-bold text-amber-400 ${className}`}
      >
        {fallbackText}
      </div>
    );
  }

  return (
    <img
      src={imgSrc}
      alt={alt}
      referrerPolicy="no-referrer"
      onError={() => {
        if (!triedProxy && !isLocalOrRelativeAsset(imgSrc)) {
          setTriedProxy(true);
          setImgSrc(buildProxiedImageUrl(imgSrc));
          return;
        }
        setFailed(true);
      }}
      className={`shrink-0 rounded-xl border border-white/10 bg-black object-contain p-1 ${className}`}
    />
  );
}

function CompatibilityBadge({ entry }: { entry: CloudStreamPluginEntry }) {
  if (entry.compatibilityStatus === 'compatible_http' && entry.installed) {
    return (
      <span className="inline-flex items-center gap-1 rounded-lg border border-emerald-500/35 bg-emerald-500/15 px-2.5 py-1 text-xs font-semibold text-emerald-300">
        <CheckCircle2 className="h-3.5 w-3.5" />
        <span>متوافق ومثبّت</span>
      </span>
    );
  }
  if (entry.compatibilityStatus === 'requires_android_cs_runtime') {
    return (
      <span className="inline-flex items-center gap-1 rounded-lg border border-amber-500/35 bg-amber-500/15 px-2.5 py-1 text-xs font-semibold text-amber-300">
        <Cpu className="h-3.5 w-3.5" />
        <span>يتطلب بيئة Android / CloudStream (.cs3)</span>
      </span>
    );
  }
  if (entry.compatibilityStatus === 'invalid') {
    return (
      <span className="inline-flex items-center gap-1 rounded-lg border border-rose-500/35 bg-rose-500/15 px-2.5 py-1 text-xs font-semibold text-rose-300">
        <AlertCircle className="h-3.5 w-3.5" />
        <span>غير متوافق / خطأ</span>
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1 rounded-lg border border-white/15 bg-zinc-900 px-2.5 py-1 text-xs font-medium text-zinc-300">
      <span>متاح للفحص (.cs3)</span>
    </span>
  );
}

export function CloudStreamRepoView({
  repo,
  onBack,
  onRepoUpdated,
}: CloudStreamRepoViewProps) {
  const plugins = useMemo(() => repo.cloudstreamPlugins ?? [], [repo.cloudstreamPlugins]);

  const [query, setQuery] = useState('');
  const [langFilter, setLangFilter] = useState('all');
  const [typeFilter, setTypeFilter] = useState('all');
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set());
  const [inspecting, setInspecting] = useState(false);
  const [singleBusyId, setSingleBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{
    type: 'ok' | 'warn' | 'err';
    text: string;
  } | null>(null);

  const languages = useMemo(() => {
    const set = new Set<string>();
    for (const p of plugins) set.add(p.language);
    return Array.from(set).sort();
  }, [plugins]);

  const tvTypes = useMemo(() => {
    const set = new Set<string>();
    for (const p of plugins) {
      for (const t of p.tvTypes) set.add(t);
    }
    return Array.from(set).sort();
  }, [plugins]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return plugins.filter((p) => {
      if (langFilter !== 'all' && p.language !== langFilter) return false;
      if (typeFilter !== 'all' && !p.tvTypes.includes(typeFilter)) return false;
      if (q) {
        const hay = `${p.name} ${p.internalName} ${p.description} ${p.language}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [plugins, query, langFilter, typeFilter]);

  const installedCount = useMemo(
    () =>
      plugins.filter(
        (p) => p.installed && p.compatibilityStatus === 'compatible_http'
      ).length,
    [plugins]
  );

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const allVisibleSelected =
    filtered.length > 0 && filtered.every((p) => selectedIds.has(p.id));

  const toggleSelectAllVisible = () => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (allVisibleSelected) {
        for (const p of filtered) next.delete(p.id);
      } else {
        for (const p of filtered) next.add(p.id);
      }
      return next;
    });
  };

  const runInspection = async (ids: string[], singleId?: string) => {
    if (ids.length === 0) return;
    if (singleId) setSingleBusyId(singleId);
    else setInspecting(true);
    setFeedback(null);

    try {
      const summary = await inspectAndInstallCloudStreamPlugins(repo.id, ids);
      await onRepoUpdated();

      if (summary.compatibleCount > 0 && summary.androidRuntimeRequiredCount === 0) {
        setFeedback({
          type: 'ok',
          text: `تم تثبيت وتفعيل ${summary.compatibleCount} إضافة متوافقة وتحديث المكتبة تلقائياً.`,
        });
      } else if (summary.androidRuntimeRequiredCount > 0) {
        setFeedback({
          type: 'warn',
          text: `تم فحص ${summary.checkedCount} إضافة: ${summary.androidRuntimeRequiredCount} إضافة بصيغة .cs3 (Android Dalvik DEX) تتطلب بيئة تشغيل CloudStream على Android ولا يمكن تشغيلها في المتصفح؛ لذلك لم تُعرض كإضافات عاملة.${
            summary.compatibleCount > 0
              ? ` وتم تثبيت ${summary.compatibleCount} إضافة متوافقة عبر HTTP.`
              : ''
          }`,
        });
      } else {
        setFeedback({
          type: 'err',
          text: `تعذر تثبيت الإضافات المحددة (${summary.invalidCount} غير متوافقة أو فشل تحميلها).`,
        });
      }
    } catch (err) {
      setFeedback({
        type: 'err',
        text: err instanceof Error ? err.message : 'فشل فحص الإضافات.',
      });
    } finally {
      setInspecting(false);
      setSingleBusyId(null);
    }
  };

  const handleUninstall = async (pluginId: string) => {
    setSingleBusyId(pluginId);
    try {
      await uninstallCloudStreamPlugin(repo.id, pluginId);
      await onRepoUpdated();
      setFeedback({ type: 'ok', text: 'تمت إزالة الإضافة من المكتبة.' });
    } finally {
      setSingleBusyId(null);
    }
  };

  return (
    <div className="mx-auto max-w-[1440px] space-y-6 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      {/* Back Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-2 rounded-xl border border-white/15 bg-zinc-950 px-4 py-2 text-sm font-semibold text-zinc-200 transition-colors hover:border-amber-400 hover:text-white"
        >
          <ArrowRight className="h-4 w-4" />
          <span>العودة إلى الإضافات</span>
        </button>

        <div className="text-xs text-zinc-400 tabular-nums">
          إصدار المخطط: v{repo.cloudstreamManifestVersion ?? 1} · قوائم الإضافات:{' '}
          {repo.cloudstreamPluginLists?.length ?? 0} · المثبّت العامل: {installedCount}
        </div>
      </div>

      {/* Repository Summary Card */}
      <div className="rounded-2xl border border-white/10 bg-zinc-950 p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="flex items-start gap-4 min-w-0">
            <CsImage
              src={repo.logo}
              alt={repo.name}
              fallbackText="CS"
              className="h-16 w-16"
            />
            <div className="space-y-1 min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <h1 className="font-display text-2xl font-bold text-white">
                  {repo.name}
                </h1>
                <span className="rounded-lg border border-sky-500/30 bg-sky-500/15 px-2.5 py-0.5 text-xs font-semibold text-sky-300">
                  CloudStream Repository
                </span>
              </div>
              <p className="text-sm text-zinc-400">{repo.description}</p>
              <p dir="ltr" className="truncate text-xs text-zinc-500">
                {repo.url}
              </p>
            </div>
          </div>

          <div className="rounded-xl border border-white/10 bg-black px-4 py-2.5 text-center">
            <div className="text-xl font-bold text-amber-400 tabular-nums">
              {plugins.length}
            </div>
            <div className="text-xs text-zinc-400">إضافة في المستودع</div>
          </div>
        </div>

        {/* Honest Runtime Compatibility Box */}
        <div className="flex items-start gap-3 rounded-xl border border-amber-500/25 bg-amber-950/20 p-4 text-xs leading-relaxed text-amber-200/90">
          <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
          <div className="space-y-1">
            <p className="font-semibold text-amber-300">
              فحص توافق بيئة التشغيل لإضافات CloudStream
            </p>
            <p>
              يقرأ CifliX ملف المستودع <code dir="ltr">repo.json</code> وقوائم{' '}
              <code dir="ltr">plugins.json</code> بالكامل. عند اختيار أي إضافة، يفحص النظام ملف{' '}
              <code dir="ltr">.cs3</code> فعلياً للتحقق مما إذا كانت إضافة متوافقة عبر HTTP أو حزمة{' '}
              Kotlin/Dalvik (<code dir="ltr">classes.dex</code>) تتطلب بيئة تشغيل CloudStream على Android، ولا يعرض أي إضافة غير متوافقة على أنها تعمل.
            </p>
          </div>
        </div>

        {repo.cloudstreamListErrors && repo.cloudstreamListErrors.length > 0 && (
          <div className="rounded-xl border border-rose-500/30 bg-rose-950/30 p-3 text-xs text-rose-200">
            تعذر قراءة بعض قوائم الإضافات: {repo.cloudstreamListErrors.join(' | ')}
          </div>
        )}
      </div>

      {/* Filter & Bulk Action Toolbar */}
      <div className="flex flex-col gap-3 rounded-2xl border border-white/10 bg-zinc-950 p-4 lg:flex-row lg:items-center lg:justify-between">
        <div className="flex flex-1 flex-wrap items-center gap-3">
          <div className="relative flex-1 min-w-[210px]">
            <Search className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-zinc-500" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="ابحث باسم الإضافة أو المعرّف..."
              className="w-full rounded-xl border border-white/15 bg-black py-2 pr-9 pl-3 text-sm text-white placeholder:text-zinc-600 focus:border-amber-400 focus:outline-none"
            />
          </div>

          <select
            aria-label="تصفية حسب اللغة"
            value={langFilter}
            onChange={(e) => setLangFilter(e.target.value)}
            className="rounded-xl border border-white/15 bg-black px-3 py-2 text-xs font-medium text-zinc-200 focus:border-amber-400 focus:outline-none"
          >
            <option value="all">كل اللغات ({languages.length})</option>
            {languages.map((lang) => (
              <option key={lang} value={lang}>
                {formatCloudStreamLanguage(lang)}
              </option>
            ))}
          </select>

          <select
            aria-label="تصفية حسب نوع المحتوى"
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
            className="rounded-xl border border-white/15 bg-black px-3 py-2 text-xs font-medium text-zinc-200 focus:border-amber-400 focus:outline-none"
          >
            <option value="all">كل الأنواع</option>
            {tvTypes.map((t) => (
              <option key={t} value={t}>
                {formatCloudStreamTvType(t)} ({t})
              </option>
            ))}
          </select>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={toggleSelectAllVisible}
            className="inline-flex items-center gap-1.5 rounded-xl border border-white/15 bg-black px-3.5 py-2 text-xs font-semibold text-zinc-200 hover:border-white/35"
          >
            {allVisibleSelected ? (
              <CheckSquare className="h-4 w-4 text-amber-400" />
            ) : (
              <Square className="h-4 w-4 text-zinc-400" />
            )}
            <span>{allVisibleSelected ? 'إلغاء تحديد الظاهر' : `تحديد الظاهر (${filtered.length})`}</span>
          </button>

          <button
            type="button"
            disabled={selectedIds.size === 0 || inspecting}
            onClick={() => runInspection(Array.from(selectedIds))}
            className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-4 py-2 text-xs font-bold text-black transition-colors hover:bg-amber-400 disabled:opacity-45"
          >
            {inspecting ? (
              <RefreshCw className="h-4 w-4 animate-spin" />
            ) : (
              <Download className="h-4 w-4" />
            )}
            <span>
              {inspecting
                ? 'جاري فحص التوافق...'
                : `فحص وتثبيت المحدد (${selectedIds.size})`}
            </span>
          </button>
        </div>
      </div>

      {feedback && (
        <div
          className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm ${
            feedback.type === 'ok'
              ? 'border-emerald-500/40 bg-emerald-950/30 text-emerald-200'
              : feedback.type === 'warn'
              ? 'border-amber-500/40 bg-amber-950/30 text-amber-200'
              : 'border-rose-500/40 bg-rose-950/30 text-rose-200'
          }`}
        >
          {feedback.type === 'ok' ? (
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
          ) : (
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          )}
          <span>{feedback.text}</span>
        </div>
      )}

      {/* Plugins Grid */}
      {filtered.length === 0 ? (
        <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center text-sm text-zinc-400">
          لا توجد إضافات مطابقة لخيارات البحث أو التصفية الحالية.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {filtered.map((entry) => {
            const isSelected = selectedIds.has(entry.id);
            const isBusy = singleBusyId === entry.id;
            return (
              <div
                key={`${entry.id}_${entry.url}`}
                className={`rounded-2xl border bg-zinc-950 p-5 space-y-4 transition-colors ${
                  isSelected ? 'border-amber-500/50' : 'border-white/10'
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-start gap-3 min-w-0">
                    <button
                      type="button"
                      onClick={() => toggleSelect(entry.id)}
                      aria-label={`تحديد ${entry.name}`}
                      className="mt-1 shrink-0 text-zinc-400 hover:text-amber-400"
                    >
                      {isSelected ? (
                        <CheckSquare className="h-5 w-5 text-amber-400" />
                      ) : (
                        <Square className="h-5 w-5" />
                      )}
                    </button>

                    <CsImage
                      src={entry.iconUrl}
                      alt={entry.name}
                      fallbackText={entry.name.slice(0, 2).toUpperCase()}
                      className="h-12 w-12"
                    />

                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="truncate text-base font-bold text-white">
                          {entry.name}
                        </h2>
                        <span className="rounded bg-black px-2 py-0.5 text-[11px] font-medium text-zinc-400 border border-white/10 tabular-nums">
                          v{entry.version}
                        </span>
                      </div>
                      <p className="line-clamp-2 text-xs text-zinc-400">
                        {entry.description}
                      </p>
                    </div>
                  </div>

                  <CompatibilityBadge entry={entry} />
                </div>

                {/* Metadata Specs Row */}
                <div className="grid grid-cols-2 gap-2 border-t border-white/10 pt-3 text-xs text-zinc-300 sm:grid-cols-3">
                  <div>
                    <span className="text-zinc-500">اللغة: </span>
                    <span>{formatCloudStreamLanguage(entry.language)}</span>
                  </div>
                  <div className="tabular-nums">
                    <span className="text-zinc-500">الحجم: </span>
                    <span>{formatPluginFileSize(entry.cs3Inspection?.actualSizeBytes ?? entry.fileSize)}</span>
                  </div>
                  <div className="col-span-2 sm:col-span-1">
                    <span className="text-zinc-500">المعرّف: </span>
                    <span dir="ltr" className="text-zinc-400">
                      {entry.internalName}
                    </span>
                  </div>
                </div>

                {/* tvTypes Content Types */}
                {entry.tvTypes.length > 0 && (
                  <div className="flex flex-wrap items-center gap-1.5 text-xs">
                    <span className="text-zinc-500 ml-1">نوع المحتوى:</span>
                    {entry.tvTypes.map((t) => (
                      <span
                        key={t}
                        className="rounded-md border border-white/10 bg-black px-2 py-0.5 text-[11px] text-zinc-300"
                      >
                        {formatCloudStreamTvType(t)}
                      </span>
                    ))}
                  </div>
                )}

                {/* Honest .cs3 / Runtime Inspection Diagnostic */}
                {(entry.cs3Inspection || entry.compatibilityStatus !== 'unchecked') && (
                  <div
                    className={`rounded-xl border p-3 text-xs space-y-1 ${
                      entry.compatibilityStatus === 'compatible_http'
                        ? 'border-emerald-500/30 bg-emerald-950/20 text-emerald-200'
                        : entry.compatibilityStatus === 'requires_android_cs_runtime'
                        ? 'border-amber-500/30 bg-amber-950/20 text-amber-200'
                        : 'border-rose-500/30 bg-rose-950/20 text-rose-200'
                    }`}
                  >
                    <p className="leading-relaxed">{entry.compatibilityReason}</p>
                    {entry.cs3Inspection?.pluginClassName && (
                      <p dir="ltr" className="text-[11px] text-zinc-400">
                        Class: {entry.cs3Inspection.pluginClassName}
                        {entry.cs3Inspection.dexMagic
                          ? ` · DEX: ${entry.cs3Inspection.dexMagic}`
                          : ''}
                        {entry.cs3Inspection.entries.length > 0
                          ? ` · Archive: [${entry.cs3Inspection.entries.join(', ')}]`
                          : ''}
                      </p>
                    )}
                  </div>
                )}

                {/* Actions */}
                <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                  <span dir="ltr" className="max-w-[60%] truncate text-[11px] text-zinc-500">
                    {entry.url}
                  </span>

                  <div className="flex items-center gap-2">
                    {entry.installed && entry.compatibilityStatus === 'compatible_http' ? (
                      <button
                        type="button"
                        disabled={isBusy}
                        onClick={() => handleUninstall(entry.id)}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/30 bg-black px-3 py-1.5 text-xs font-medium text-rose-300 hover:bg-rose-950/40 disabled:opacity-50"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        <span>إزالة</span>
                      </button>
                    ) : (
                      <button
                        type="button"
                        disabled={isBusy || inspecting}
                        onClick={() => runInspection([entry.id], entry.id)}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-amber-500/40 bg-black px-3 py-1.5 text-xs font-semibold text-amber-300 hover:bg-amber-500/15 disabled:opacity-50"
                      >
                        {isBusy ? (
                          <RefreshCw className="h-3.5 w-3.5 animate-spin" />
                        ) : (
                          <Download className="h-3.5 w-3.5" />
                        )}
                        <span>
                          {entry.compatibilityStatus === 'unchecked'
                            ? 'فحص وتثبيت'
                            : 'إعادة الفحص'}
                        </span>
                      </button>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
