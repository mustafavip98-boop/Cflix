import {
  AlertCircle,
  CheckCircle2,
  FolderOpen,
  Plus,
  RefreshCw,
  Trash2,
  Upload,
} from 'lucide-react';
import { ChangeEvent, FormEvent, useState } from 'react';
import { PluginConnectionStatus, PluginRecord, PluginResource } from '../core/types';
import { buildProxiedImageUrl, isLocalOrRelativeAsset } from '../engines/imageCache';
import {
  installPluginFromLocalFile,
  installPluginFromUrl,
  refreshLocalPlugin,
  removeLocalPlugin,
  toggleLocalPlugin,
} from '../engines/pluginManager';

interface PluginsViewProps {
  plugins: PluginRecord[];
  initialShowAddForm?: boolean;
  onPluginsChanged: () => Promise<void>;
  onOpenCloudStreamRepo: (repoId: string) => void;
}

const PROTOCOL_LABELS: Record<PluginRecord['protocol'], string> = {
  nuvio_addon: 'Nuvio Addon',
  nuvio_repo: 'Nuvio Repository',
  cloudstream_repo: 'CloudStream Repository',
  json: 'JSON Source',
};

const RESOURCE_LABELS: Record<PluginResource, string> = {
  catalog: 'الكتالوج',
  search: 'البحث',
  meta: 'التفاصيل',
  stream: 'البث',
  subtitles: 'الترجمات',
};

const STATUS_BADGES: Record<
  PluginConnectionStatus,
  { label: string; className: string }
> = {
  connected: {
    label: 'متصل',
    className: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  },
  metadata_only: {
    label: 'بيانات وصفية فقط',
    className: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  },
  partial: {
    label: 'متصل جزئياً',
    className: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  },
  repo_index: {
    label: 'فهرس مستودع',
    className: 'bg-sky-500/15 text-sky-300 border-sky-500/30',
  },
  error: {
    label: 'تعذر الاتصال',
    className: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
  },
};

function PluginLogo({ plugin }: { plugin: PluginRecord }) {
  const [src, setSrc] = useState(plugin.logo);
  const [triedProxy, setTriedProxy] = useState(false);
  const [failed, setFailed] = useState(false);

  const initials =
    plugin.protocol === 'cloudstream_repo'
      ? 'CS'
      : plugin.protocol === 'nuvio_repo'
      ? 'NR'
      : plugin.protocol === 'nuvio_addon'
      ? 'NA'
      : 'JS';

  if (!src || failed) {
    return (
      <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-white/10 bg-black font-display text-base font-bold text-amber-400">
        {initials}
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={plugin.name}
      referrerPolicy="no-referrer"
      onError={() => {
        if (!triedProxy && !isLocalOrRelativeAsset(src)) {
          setTriedProxy(true);
          setSrc(buildProxiedImageUrl(src));
          return;
        }
        setFailed(true);
      }}
      className="h-12 w-12 shrink-0 rounded-xl border border-white/10 object-contain bg-black p-1"
    />
  );
}

export function PluginsView({
  plugins,
  initialShowAddForm = false,
  onPluginsChanged,
  onOpenCloudStreamRepo,
}: PluginsViewProps) {
  const [showAddForm, setShowAddForm] = useState(initialShowAddForm || plugins.length === 0);
  const [url, setUrl] = useState('');
  const [name, setName] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [actionMsg, setActionMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(
    null
  );

  const handleInstallUrl = async (e: FormEvent) => {
    e.preventDefault();
    if (!url.trim()) return;
    setSubmitting(true);
    setActionMsg(null);
    try {
      const added = await installPluginFromUrl(url.trim(), name.trim() || undefined);
      setUrl('');
      setName('');
      setShowAddForm(false);
      if (added.protocol === 'cloudstream_repo') {
        const count = added.cloudstreamPlugins?.length ?? 0;
        setActionMsg({
          type: added.connectionStatus === 'error' ? 'err' : 'ok',
          text:
            added.connectionStatus === 'error'
              ? `تم اكتشاف مستودع CloudStream "${added.name}" لكن تعذر جلب قوائم الإضافات.`
              : `تمت قراءة مستودع CloudStream "${added.name}" بنجاح (${count} إضافة متاحة).`,
        });
        await onPluginsChanged();
        if (count > 0) {
          onOpenCloudStreamRepo(added.id);
        }
        return;
      }

      if (added.connectionStatus === 'error') {
        setActionMsg({
          type: 'err',
          text: `تم حفظ "${added.name}" لكن تعذر جلب محتواه (${added.lastError ?? 'خطأ اتصال'}).`,
        });
      } else {
        setActionMsg({
          type: 'ok',
          text: `تمت إضافة "${added.name}" بنجاح (${added.verifiedCatalogCount} كتالوج عامل).`,
        });
      }
      await onPluginsChanged();
    } catch (err) {
      setActionMsg({
        type: 'err',
        text: err instanceof Error ? err.message : 'تعذر الاتصال بالمصدر.',
      });
    } finally {
      setSubmitting(false);
    }
  };

  const handleFileImport = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setSubmitting(true);
    setActionMsg(null);
    try {
      const text = await file.text();
      const added = await installPluginFromLocalFile(file.name, text);
      setShowAddForm(false);
      setActionMsg({
        type: 'ok',
        text:
          added.protocol === 'cloudstream_repo'
            ? `تم استيراد مستودع CloudStream "${added.name}" (${added.cloudstreamPlugins?.length ?? 0} إضافة متاحة).`
            : `تم استيراد "${added.name}" وتحديث المكتبة تلقائياً.`,
      });
      await onPluginsChanged();
      if (added.protocol === 'cloudstream_repo' && (added.cloudstreamPlugins?.length ?? 0) > 0) {
        onOpenCloudStreamRepo(added.id);
      }
    } catch (err) {
      setActionMsg({
        type: 'err',
        text: err instanceof Error ? err.message : 'تعذر قراءة الملف المحلي.',
      });
    } finally {
      setSubmitting(false);
      e.target.value = '';
    }
  };

  const handleRefresh = async (plg: PluginRecord) => {
    setBusyId(plg.id);
    setActionMsg(null);
    try {
      await refreshLocalPlugin(plg);
      setActionMsg({ type: 'ok', text: `تم تحديث "${plg.name}".` });
      await onPluginsChanged();
    } catch (err) {
      setActionMsg({
        type: 'err',
        text: err instanceof Error ? err.message : 'تعذر تحديث الإضافة.',
      });
    } finally {
      setBusyId(null);
    }
  };

  const handleToggle = async (id: string) => {
    toggleLocalPlugin(id);
    await onPluginsChanged();
  };

  const handleDelete = async (id: string) => {
    removeLocalPlugin(id);
    await onPluginsChanged();
  };

  return (
    <div className="mx-auto max-w-[1440px] space-y-8 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="font-display text-2xl font-bold text-white sm:text-3xl">
            الإضافات والمصادر
          </h1>
          <p className="text-sm text-zinc-400">
            {(() => {
              const activeCount = plugins.filter((p) => p.enabled).length;
              if (activeCount <= 0) {
                return 'أضف رابط Nuvio Addon أو Repository أو CloudStream Repository أو مصدر JSON لتظهر الأعمال تلقائياً في المكتبة.';
              }
              const countLabel =
                activeCount === 1
                  ? 'مصدر واحد نشط'
                  : activeCount === 2
                  ? 'مصدران نشطان'
                  : `${activeCount} مصادر نشطة`;
              return `${countLabel} · إدارة مصادر Nuvio و CloudStream و JSON`;
            })()}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {plugins.length > 0 && (
            <button
              type="button"
              disabled={submitting || busyId !== null}
              onClick={async () => {
                setSubmitting(true);
                setActionMsg(null);
                try {
                  await onPluginsChanged();
                  setActionMsg({ type: 'ok', text: 'تم تحديث المصادر والمكتبة بنجاح.' });
                } finally {
                  setSubmitting(false);
                }
              }}
              className="inline-flex items-center gap-2 rounded-xl border border-amber-400/40 bg-[#14110A] px-4 py-3 text-sm font-bold text-[#F6C453] transition-colors hover:brightness-110 disabled:opacity-50 whitespace-nowrap"
            >
              <RefreshCw className={`h-4 w-4 ${submitting ? 'animate-spin' : ''}`} />
              <span>تحديث المصادر</span>
            </button>
          )}
          <button
            type="button"
            onClick={() => setShowAddForm((v) => !v)}
            className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-5 py-3 text-sm font-bold text-black transition-colors hover:bg-amber-400 whitespace-nowrap"
          >
            <Plus className="h-4 w-4" />
            <span>{showAddForm ? 'إغلاق' : 'إضافة مصدر'}</span>
          </button>
        </div>
      </div>

      {/* Add Source URL Form */}
      {showAddForm && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <form
            onSubmit={handleInstallUrl}
            className="lg:col-span-2 rounded-2xl border border-amber-500/30 bg-zinc-950 p-6 space-y-4"
          >
            <h2 className="font-display text-lg font-bold text-white">
              إضافة رابط مصدر جديد
            </h2>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="sm:col-span-2">
                <label htmlFor="plugin-url" className="mb-1.5 block text-xs text-zinc-400">
                  رابط المصدر (Nuvio أو CloudStream repo.json أو JSON)
                </label>
                <input
                  id="plugin-url"
                  type="text"
                  required
                  dir="ltr"
                  value={url}
                  onChange={(e) => setUrl(e.target.value)}
                  placeholder="https://example.com/manifest.json"
                  className="w-full rounded-xl border border-white/15 bg-black px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-amber-400 focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="plugin-name" className="mb-1.5 block text-xs text-zinc-400">
                  اسم مخصص (اختياري)
                </label>
                <input
                  id="plugin-name"
                  type="text"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="اسم اختياري"
                  className="w-full rounded-xl border border-white/15 bg-black px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-amber-400 focus:outline-none"
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-5 py-2.5 text-sm font-bold text-black hover:bg-amber-400 disabled:opacity-50"
            >
              <Plus className="h-4 w-4" />
              <span>{submitting ? 'جاري الفحص والربط...' : 'إضافة المصدر'}</span>
            </button>
          </form>

          <div className="rounded-2xl border border-white/10 bg-zinc-950 p-6 flex flex-col justify-between space-y-4">
            <div className="space-y-1.5">
              <h2 className="font-display text-lg font-bold text-white">
                استيراد ملف محلي
              </h2>
              <p className="text-xs leading-relaxed text-zinc-400">
                يمكنك اختيار ملف JSON متوافق من جهازك مباشرة.
              </p>
            </div>
            <label className="flex cursor-pointer flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-white/25 bg-black p-6 text-center transition-colors hover:border-amber-400">
              <Upload className="h-6 w-6 text-amber-400" />
              <span className="text-xs font-semibold text-zinc-200">
                اختيار ملف JSON
              </span>
              <input
                type="file"
                accept=".json,application/json"
                onChange={handleFileImport}
                className="hidden"
              />
            </label>
          </div>
        </div>
      )}

      {actionMsg && (
        <div
          className={`flex items-center gap-2.5 rounded-xl border px-4 py-3 text-sm ${
            actionMsg.type === 'ok'
              ? 'border-emerald-500/40 bg-emerald-950/30 text-emerald-200'
              : 'border-rose-500/40 bg-rose-950/30 text-rose-200'
          }`}
        >
          {actionMsg.type === 'ok' ? (
            <CheckCircle2 className="h-4 w-4 shrink-0" />
          ) : (
            <AlertCircle className="h-4 w-4 shrink-0" />
          )}
          <span>{actionMsg.text}</span>
        </div>
      )}

      {/* Clean Plugin Cards */}
      {plugins.length === 0 ? (
        <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center text-sm text-zinc-400">
          لا توجد إضافات مضافة بعد. اضغط «إضافة مصدر» أعلاه للبدء.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {plugins.map((plg) => {
            const status = STATUS_BADGES[plg.connectionStatus] ?? STATUS_BADGES.connected;
            const catalogCount = plg.verifiedCatalogCount || plg.catalogs.length;
            const isCsRepo = plg.protocol === 'cloudstream_repo';
            const csAvailableCount = plg.cloudstreamPlugins?.length ?? 0;
            const csInstalledCount = (plg.cloudstreamPlugins ?? []).filter(
              (c) => c.installed && c.compatibilityStatus === 'compatible_http'
            ).length;

            return (
              <div
                key={plg.id}
                className="rounded-2xl border border-white/10 bg-zinc-950 p-5 space-y-4"
              >
                <div className="flex items-start justify-between gap-4">
                  <div className="flex items-start gap-3 min-w-0">
                    <PluginLogo plugin={plg} />
                    <div className="min-w-0 space-y-1">
                      <h3 className="truncate text-base font-bold text-white">
                        {plg.name}
                      </h3>
                      <p className="text-xs text-zinc-400">
                        {PROTOCOL_LABELS[plg.protocol]}
                      </p>
                      <p className="line-clamp-2 text-xs text-zinc-400">
                        {plg.description}
                      </p>
                    </div>
                  </div>

                  <span
                    className={`shrink-0 rounded-lg border px-2.5 py-1 text-xs font-semibold ${status.className}`}
                  >
                    {status.label}
                  </span>
                </div>

                {isCsRepo ? (
                  <div className="flex flex-wrap items-center gap-x-4 gap-y-1 border-t border-white/10 pt-3 text-xs text-zinc-300">
                    <span className="tabular-nums">
                      <strong className="text-zinc-400">الإضافات المتاحة:</strong>{' '}
                      {csAvailableCount}
                    </span>
                    <span className="tabular-nums">
                      <strong className="text-zinc-400">المثبّت العامل:</strong>{' '}
                      {csInstalledCount}
                    </span>
                    <span className="tabular-nums">
                      <strong className="text-zinc-400">قوائم المستودع:</strong>{' '}
                      {plg.cloudstreamPluginLists?.length ?? 0}
                    </span>
                  </div>
                ) : (
                  <div className="flex flex-wrap items-center gap-x-4 gap-y-1 border-t border-white/10 pt-3 text-xs text-zinc-300">
                    <span className="tabular-nums">
                      <strong className="text-zinc-400">الكتالوجات:</strong> {catalogCount}
                    </span>
                    <span>
                      <strong className="text-zinc-400">الموارد:</strong>{' '}
                      {plg.resources.length > 0
                        ? plg.resources.map((r) => RESOURCE_LABELS[r]).join(' · ')
                        : 'غير محددة'}
                    </span>
                  </div>
                )}

                {isCsRepo && plg.capabilities.runtimeConstraint && (
                  <p className="text-xs text-amber-300/90">
                    {plg.capabilities.runtimeConstraint}
                  </p>
                )}

                {plg.connectionStatus === 'error' && plg.lastError && (
                  <p className="text-xs text-rose-300">{plg.lastError}</p>
                )}

                <div className="flex flex-wrap items-center gap-2 pt-1">
                  {isCsRepo && (
                    <button
                      type="button"
                      onClick={() => onOpenCloudStreamRepo(plg.id)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-amber-500 px-3 py-1.5 text-xs font-bold text-black hover:bg-amber-400"
                    >
                      <FolderOpen className="h-3.5 w-3.5" />
                      <span>عرض الإضافات ({csAvailableCount})</span>
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => handleRefresh(plg)}
                    disabled={busyId === plg.id}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-black px-3 py-1.5 text-xs font-medium text-zinc-200 hover:border-white/35 disabled:opacity-50"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${busyId === plg.id ? 'animate-spin' : ''}`} />
                    <span>تحديث</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => handleToggle(plg.id)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-black px-3 py-1.5 text-xs font-medium text-zinc-200 hover:border-amber-400"
                  >
                    <span>{plg.enabled ? 'تعطيل' : 'تفعيل'}</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => handleDelete(plg.id)}
                    aria-label={`حذف ${plg.name}`}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/30 bg-black px-3 py-1.5 text-xs font-medium text-rose-300 hover:bg-rose-950/40"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    <span>حذف</span>
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
