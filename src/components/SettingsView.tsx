import { ChevronDown, ChevronUp, Download, FolderArchive, Smartphone, Trash2, Tv, Wifi } from 'lucide-react';
import { useEffect, useState } from 'react';
import { BandwidthMode } from '../core/types';
import { clearCatalogCache } from '../engines/catalogEngine';
import { clearImageCache } from '../engines/imageCache';
import { DebugView } from './DebugView';

interface SettingsViewProps {
  bandwidthMode: BandwidthMode;
  tvMode: boolean;
  onChangeBandwidth: (mode: BandwidthMode) => void;
  onToggleTvMode: () => void;
  onRefreshLibrary: () => Promise<void>;
}

const BANDWIDTH_OPTIONS: Array<{
  mode: BandwidthMode;
  label: string;
  desc: string;
}> = [
  { mode: 'auto', label: 'تلقائي (ABR)', desc: 'يضبط الدقة تلقائياً حسب سرعة الاتصال الحالية.' },
  { mode: 'low', label: 'إنترنت ضعيف (360p)', desc: 'يقلل استهلاك البيانات ويحافظ على استقرار التشغيل.' },
  { mode: 'medium', label: 'متوسط (480p)', desc: 'توازن بين وضوح الصورة وسرعة التحميل.' },
  { mode: 'high', label: 'جودة عالية (720p+)', desc: 'أفضل جودة متاحة لاتصالات الألياف والواي فاي السريع.' },
];

export function SettingsView({
  bandwidthMode,
  tvMode,
  onChangeBandwidth,
  onToggleTvMode,
  onRefreshLibrary,
}: SettingsViewProps) {
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [cacheClearedMsg, setCacheClearedMsg] = useState<string | null>(null);
  const [apkInfo, setApkInfo] = useState<{
    available: boolean;
    sizeBytes: number;
    fileName: string;
    sha256?: string | null;
    relativePath?: string;
  } | null>(null);
  const [apkDownloading, setApkDownloading] = useState(false);
  const [apkProgress, setApkProgress] = useState<number | null>(null);
  const [apkVerifiedMsg, setApkVerifiedMsg] = useState<string | null>(null);
  const [apkError, setApkError] = useState<string | null>(null);
  const [zipInfo, setZipInfo] = useState<{
    available: boolean;
    fileName: string;
    sizeBytes: number;
    sha256: string;
    fileCount: number;
    downloadPath: string;
  } | null>(null);
  const [zipDownloading, setZipDownloading] = useState(false);
  const [zipProgress, setZipProgress] = useState<number | null>(null);
  const [zipVerifiedMsg, setZipVerifiedMsg] = useState<string | null>(null);
  const [zipError, setZipError] = useState<string | null>(null);

  useEffect(() => {
    fetch('/api/android/apk-info')
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (data && typeof data.available === 'boolean') {
          setApkInfo(data);
        }
      })
      .catch(() => {});

    fetch('/api/export/zip-info')
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (data && typeof data.available === 'boolean') {
          setZipInfo(data);
        }
      })
      .catch(() => {});
  }, []);

  const triggerBlobDownload = (blob: Blob, fileName: string) => {
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = objectUrl;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(objectUrl), 15_000);
  };

  const handleDownloadZip = async () => {
    if (zipDownloading) return;
    setZipDownloading(true);
    setZipProgress(0);
    setZipError(null);
    setZipVerifiedMsg(null);
    try {
      const targetPath = zipInfo?.downloadPath ?? '/download/CifliX-phase3-source.zip';
      const response = await fetch(targetPath, { credentials: 'same-origin' });
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const total = Number(response.headers.get('content-length') ?? 0);
      const reader = response.body?.getReader();
      let blob: Blob;
      if (!reader) {
        blob = await response.blob();
      } else {
        const chunks: Uint8Array[] = [];
        let received = 0;
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value) {
            chunks.push(value);
            received += value.byteLength;
            if (total > 0) {
              setZipProgress(Math.min(100, Math.round((received / total) * 100)));
            }
          }
        }
        blob = new Blob(chunks as BlobPart[], { type: 'application/zip' });
      }

      const expectedSha = response.headers.get('x-zip-sha256') ?? zipInfo?.sha256;
      if (window.crypto?.subtle && expectedSha) {
        const buf = await blob.arrayBuffer();
        const digest = await window.crypto.subtle.digest('SHA-256', buf);
        const actualHex = Array.from(new Uint8Array(digest))
          .map((b) => b.toString(16).padStart(2, '0'))
          .join('');
        if (actualHex !== expectedSha) {
          throw new Error('عدم تطابق بصمة SHA-256 للأرشيف.');
        }
        setZipVerifiedMsg(`تم التحقق من SHA-256: ${actualHex.slice(0, 16)}...`);
      }

      triggerBlobDownload(blob, zipInfo?.fileName ?? 'CifliX-phase3-source.zip');
      setZipProgress(100);
    } catch (err) {
      setZipError(
        err instanceof Error
          ? `تعذر تصدير الأرشيف (${err.message}).`
          : 'تعذر تصدير ملف ZIP.'
      );
    } finally {
      setZipDownloading(false);
    }
  };

  const handleDownloadApk = async () => {
    if (apkDownloading) return;
    setApkDownloading(true);
    setApkProgress(0);
    setApkError(null);
    setApkVerifiedMsg(null);
    try {
      const response = await fetch('/download/CifliX-stage1.apk', { credentials: 'same-origin' });
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const total = Number(response.headers.get('content-length') ?? 0);
      const reader = response.body?.getReader();
      let blob: Blob;
      if (!reader) {
        blob = await response.blob();
      } else {
        const chunks: Uint8Array[] = [];
        let received = 0;
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value) {
            chunks.push(value);
            received += value.byteLength;
            if (total > 0) {
              setApkProgress(Math.min(100, Math.round((received / total) * 100)));
            }
          }
        }
        blob = new Blob(chunks as BlobPart[], {
          type: 'application/vnd.android.package-archive',
        });
      }

      if (window.crypto?.subtle && apkInfo?.sha256) {
        const buf = await blob.arrayBuffer();
        const digest = await window.crypto.subtle.digest('SHA-256', buf);
        const actualHex = Array.from(new Uint8Array(digest))
          .map((b) => b.toString(16).padStart(2, '0'))
          .join('');
        if (actualHex !== apkInfo.sha256) {
          throw new Error('عدم تطابق بصمة SHA-256 للملف.');
        }
        setApkVerifiedMsg(`تم التحقق من SHA-256: ${actualHex.slice(0, 16)}...`);
      }

      triggerBlobDownload(blob, 'CifliX-stage1.apk');
      setApkProgress(100);
    } catch (err) {
      setApkError(
        err instanceof Error
          ? `تعذر تنزيل الحزمة (${err.message}).`
          : 'تعذر تنزيل ملف APK.'
      );
    } finally {
      setApkDownloading(false);
    }
  };

  const handleClearCache = async () => {
    clearCatalogCache();
    clearImageCache();
    setCacheClearedMsg('تم مسح الذاكرة المؤقتة وتحديث المكتبة.');
    await onRefreshLibrary();
  };

  const sizeMb = apkInfo?.sizeBytes
    ? (apkInfo.sizeBytes / (1024 * 1024)).toFixed(1)
    : null;
  const zipSizeLabel = zipInfo?.sizeBytes
    ? zipInfo.sizeBytes >= 1024 * 1024
      ? `${(zipInfo.sizeBytes / (1024 * 1024)).toFixed(2)} MB`
      : `${Math.max(1, Math.round(zipInfo.sizeBytes / 1024))} KB`
    : null;

  return (
    <div className="mx-auto max-w-[1040px] space-y-8 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      <div className="space-y-1">
        <h1 className="font-display text-2xl font-bold text-white sm:text-3xl">
          الإعدادات
        </h1>
        <p className="text-sm text-zinc-400">
          تخصيص جودة التشغيل ووضع التلفزيون وإدارة الذاكرة المؤقتة محلياً.
        </p>
      </div>

      {/* Full Project Source ZIP Export (Phase 2 + GitHub Actions) */}
      <section className="rounded-2xl border border-emerald-500/35 bg-zinc-950 p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 text-emerald-400">
              <FolderArchive className="h-5 w-5" />
              <h2 className="font-display text-lg font-bold text-white">
                تصدير المشروع كاملاً إلى ZIP (المرحلة الثالثة + GitHub Actions)
              </h2>
            </div>
            <p className="text-xs leading-relaxed text-zinc-400">
              {zipInfo?.available
                ? `جاهز للتنزيل (${zipSizeLabel} • ${zipInfo.fileCount} ملفاً) — يشمل كود Android الكامل وتعديلات المرحلة الثالثة وملف البناء التلقائي (.github/workflows/android-apk.yml).`
                : 'جاري تجهيز أرشيف المشروع...'}
            </p>
            {zipInfo?.sha256 && (
              <p className="break-all font-mono text-[11px] text-emerald-300/90">
                SHA-256: {zipInfo.sha256}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              disabled={zipDownloading || zipInfo?.available === false}
              onClick={handleDownloadZip}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2.5 text-xs font-bold text-black transition-colors hover:bg-emerald-400 disabled:opacity-50"
            >
              <Download className="h-4 w-4" />
              <span>
                {zipDownloading
                  ? `جاري التصدير ${zipProgress ?? 0}%`
                  : `تنزيل ${zipInfo?.fileName ?? 'CifliX-phase3-source.zip'}${zipSizeLabel ? ` (${zipSizeLabel})` : ''}`}
              </span>
            </button>
          </div>
        </div>

        {zipDownloading && zipProgress !== null && (
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-zinc-800">
            <div
              className="h-full bg-emerald-500 transition-all"
              style={{ width: `${zipProgress}%` }}
            />
          </div>
        )}

        {zipVerifiedMsg && <p className="text-xs text-emerald-400">{zipVerifiedMsg}</p>}
        {zipError && <p className="text-xs text-red-400">{zipError}</p>}
      </section>

      {/* Native Android APK Download */}
      <section className="rounded-2xl border border-amber-500/35 bg-zinc-950 p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 text-amber-400">
              <Smartphone className="h-5 w-5" />
              <h2 className="font-display text-lg font-bold text-white">
                تطبيق Android الأصلي — المرحلة الأولى (CifliX-stage1.apk)
              </h2>
            </div>
            <p className="text-xs leading-relaxed text-zinc-400">
              {apkInfo?.available
                ? `حزمة Android 16 الأصلية جاهزة (${sizeMb} MB) • ${apkInfo.relativePath ?? 'android/app/build/outputs/apk/debug/app-debug.apk'}`
                : 'الحزمة قيد التحقق من الخادم المحلي...'}
            </p>
            {apkInfo?.sha256 && (
              <p className="break-all font-mono text-[11px] text-amber-300/90">
                SHA-256: {apkInfo.sha256}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              disabled={apkDownloading || apkInfo?.available === false}
              onClick={handleDownloadApk}
              className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-4 py-2.5 text-xs font-bold text-black transition-colors hover:bg-amber-400 disabled:opacity-50"
            >
              <Download className="h-4 w-4" />
              <span>
                {apkDownloading
                  ? `جاري التنزيل ${apkProgress ?? 0}%`
                  : `تنزيل CifliX-stage1.apk${sizeMb ? ` (${sizeMb} MB)` : ''}`}
              </span>
            </button>
          </div>
        </div>

        {apkDownloading && apkProgress !== null && (
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-zinc-800">
            <div
              className="h-full bg-amber-500 transition-all"
              style={{ width: `${apkProgress}%` }}
            />
          </div>
        )}

        {apkVerifiedMsg && <p className="text-xs text-emerald-400">{apkVerifiedMsg}</p>}
        {apkError && <p className="text-xs text-red-400">{apkError}</p>}
      </section>

      {/* Quality / Bandwidth Profile */}
      <section className="rounded-2xl border border-white/10 bg-zinc-950 p-6 space-y-4">
        <div className="flex items-center gap-2 text-white">
          <Wifi className="h-5 w-5 text-amber-400" />
          <h2 className="font-display text-lg font-bold">جودة البث وسرعة الإنترنت</h2>
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          {BANDWIDTH_OPTIONS.map((opt) => {
            const active = bandwidthMode === opt.mode;
            return (
              <button
                key={opt.mode}
                type="button"
                onClick={() => onChangeBandwidth(opt.mode)}
                className={`rounded-xl border p-4 text-right transition-colors ${
                  active
                    ? 'border-amber-400 bg-amber-500/15'
                    : 'border-white/10 bg-black hover:border-white/30'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="text-sm font-bold text-white">{opt.label}</span>
                  {active && (
                    <span className="text-xs font-semibold text-amber-400">مفعل</span>
                  )}
                </div>
                <p className="mt-1 text-xs text-zinc-400">{opt.desc}</p>
              </button>
            );
          })}
        </div>
      </section>

      {/* TV Mode + Local Cache */}
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div className="rounded-2xl border border-white/10 bg-zinc-950 p-6 flex flex-col justify-between space-y-4">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 text-white">
              <Tv className="h-5 w-5 text-amber-400" />
              <h2 className="font-display text-base font-bold">وضع التلفزيون (D-Pad)</h2>
            </div>
            <p className="text-xs leading-relaxed text-zinc-400">
              يبرز التركيز البصري عند التنقل بأسهم لوحة المفاتيح أو جهاز التحكم عن بُعد.
            </p>
          </div>
          <button
            type="button"
            onClick={onToggleTvMode}
            className={`w-full rounded-xl border px-4 py-2.5 text-xs font-bold transition-colors ${
              tvMode
                ? 'border-amber-400 bg-amber-500 text-black'
                : 'border-white/15 bg-black text-zinc-200 hover:border-white/35'
            }`}
          >
            {tvMode ? 'إيقاف وضع التلفزيون' : 'تفعيل وضع التلفزيون'}
          </button>
        </div>

        <div className="rounded-2xl border border-white/10 bg-zinc-950 p-6 flex flex-col justify-between space-y-4">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 text-white">
              <Trash2 className="h-5 w-5 text-amber-400" />
              <h2 className="font-display text-base font-bold">الذاكرة المؤقتة</h2>
            </div>
            <p className="text-xs leading-relaxed text-zinc-400">
              إعادة تحميل قوائم الكتالوج والصور المخزنة مؤقتاً من الإضافات المفعلة.
            </p>
          </div>
          <div className="space-y-2">
            <button
              type="button"
              onClick={handleClearCache}
              className="w-full rounded-xl border border-white/15 bg-black px-4 py-2.5 text-xs font-bold text-zinc-200 transition-colors hover:border-amber-400"
            >
              مسح الذاكرة المؤقتة وتحديث المكتبة
            </button>
            {cacheClearedMsg && (
              <p className="text-xs text-emerald-400">{cacheClearedMsg}</p>
            )}
          </div>
        </div>
      </section>

      {/* Collapsible Advanced Settings & Diagnostics */}
      <section className="rounded-2xl border border-white/10 bg-zinc-950 overflow-hidden">
        <button
          type="button"
          onClick={() => setShowAdvanced((v) => !v)}
          className="flex w-full items-center justify-between px-6 py-4 text-right text-sm font-bold text-zinc-200 hover:bg-white/[0.02]"
        >
          <span>الإعدادات المتقدمة وسجل الفحص المحلي</span>
          {showAdvanced ? (
            <ChevronUp className="h-4 w-4 text-zinc-400" />
          ) : (
            <ChevronDown className="h-4 w-4 text-zinc-400" />
          )}
        </button>

        {showAdvanced && (
          <div className="border-t border-white/10 bg-black/50 p-2">
            <DebugView />
          </div>
        )}
      </section>
    </div>
  );
}
