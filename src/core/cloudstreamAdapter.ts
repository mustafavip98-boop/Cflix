import {
  CloudStreamCompatibilityStatus,
  CloudStreamCs3Inspection,
  CloudStreamPluginEntry,
  MediaType,
  PluginCapabilityReport,
  PluginEndpoints,
  CatalogDescriptor,
} from './types';

export interface ParsedCloudStreamRepo {
  manifestId: string;
  name: string;
  description: string;
  version: string;
  manifestVersion: number;
  logo?: string;
  baseUrl: string;
  pluginLists: string[];
  capabilities: PluginCapabilityReport;
}

function resolveRepoRelativeUrl(raw: string, baseUrl: string): string {
  const trimmed = raw.trim();
  if (!trimmed) return '';
  if (trimmed.startsWith('//')) return `https:${trimmed}`;
  if (/^https?:\/\//i.test(trimmed) || trimmed.startsWith('/')) return trimmed;
  if (!baseUrl) return trimmed;
  return `${baseUrl.replace(/\/+$/, '')}/${trimmed.replace(/^\/+/, '')}`;
}

function resolveSafeOptionalUrl(raw: unknown, baseUrl: string): string | undefined {
  if (typeof raw !== 'string') return undefined;
  const trimmed = raw.trim();
  if (!trimmed || trimmed === 'null' || trimmed === 'undefined') return undefined;
  if (/^(javascript|data|vbscript):/i.test(trimmed)) return undefined;
  const resolved = resolveRepoRelativeUrl(trimmed, baseUrl);
  if (/^(javascript|data|vbscript):/i.test(resolved)) return undefined;
  return resolved;
}

function deriveBaseUrl(sourceUrl: string): string {
  const clean = sourceUrl.trim();
  if (clean.startsWith('local://')) return '';
  if (clean.startsWith('/')) {
    const idx = clean.lastIndexOf('/');
    return idx > 0 ? clean.slice(0, idx) : '';
  }
  try {
    const u = new URL(clean);
    const parts = u.pathname.split('/');
    parts.pop();
    return `${u.origin}${parts.join('/')}`.replace(/\/+$/, '');
  } catch {
    return '';
  }
}

/**
 * Detects whether a JSON payload matches the CloudStream Repository schema (`repo.json`):
 * - `pluginLists` array
 * - `manifestVersion` (number/string) or `name` / `description`
 */
export function isCloudStreamRepositoryPayload(json: unknown): boolean {
  if (!json || typeof json !== 'object' || Array.isArray(json)) return false;
  const obj = json as Record<string, unknown>;
  if (!Array.isArray(obj.pluginLists)) return false;

  const hasManifestVersion =
    typeof obj.manifestVersion === 'number' || typeof obj.manifestVersion === 'string';
  const hasNameOrDesc =
    typeof obj.name === 'string' || typeof obj.description === 'string';

  return hasManifestVersion || hasNameOrDesc;
}

export function parseCloudStreamRepositoryManifest(
  json: unknown,
  sourceUrl: string
): ParsedCloudStreamRepo {
  if (!isCloudStreamRepositoryPayload(json)) {
    throw new Error('ملف CloudStream Repository غير صالح (يفتقد pluginLists أو manifestVersion).');
  }
  const obj = json as Record<string, unknown>;
  const baseUrl = deriveBaseUrl(sourceUrl);
  const name =
    typeof obj.name === 'string' && obj.name.trim()
      ? obj.name.trim()
      : 'مستودع CloudStream';
  const description =
    typeof obj.description === 'string' && obj.description.trim()
      ? obj.description.trim()
      : 'مستودع إضافات CloudStream';
  const manifestVersion = Number(obj.manifestVersion ?? 1) || 1;
  const rawLists = Array.isArray(obj.pluginLists) ? obj.pluginLists : [];
  const pluginLists = rawLists
    .filter((u): u is string => typeof u === 'string' && Boolean(u.trim()))
    .map((u) => resolveRepoRelativeUrl(u, baseUrl))
    .filter(Boolean);

  return {
    manifestId: `cloudstream_repo:${sourceUrl}`,
    name,
    description,
    version: `v${manifestVersion}`,
    manifestVersion,
    logo: resolveSafeOptionalUrl(obj.iconUrl ?? obj.icon ?? obj.logo, baseUrl),
    baseUrl,
    pluginLists,
    capabilities: {
      protocol: 'cloudstream_repo',
      detectedFrom: sourceUrl,
      runnable: false,
      isMetadataOnly: false,
      supportsCatalog: false,
      supportsSearch: false,
      supportsMeta: false,
      supportsStream: false,
      supportsSubtitles: false,
      runtimeConstraint:
        'مستودع CloudStream: يتم تحميل قائمة الإضافات أولاً، ويتطلب تشغيل حزم .cs3 بيئة Android CloudStream (Dalvik DEX) ما لم توفر إضافة متوافقة نقاط HTTP.',
    },
  };
}

export function parseCloudStreamPluginsList(
  payload: unknown,
  listUrl: string
): CloudStreamPluginEntry[] {
  const baseUrl = deriveBaseUrl(listUrl);
  const rawArray = Array.isArray(payload)
    ? payload
    : payload &&
      typeof payload === 'object' &&
      Array.isArray((payload as Record<string, unknown>).plugins)
    ? ((payload as Record<string, unknown>).plugins as unknown[])
    : [];

  const entries: CloudStreamPluginEntry[] = [];

  for (let i = 0; i < rawArray.length; i++) {
    const row = rawArray[i];
    if (!row || typeof row !== 'object') continue;
    const rec = row as Record<string, unknown>;

    const rawUrl = typeof rec.url === 'string' ? rec.url.trim() : '';
    if (!rawUrl || /^(javascript|data|vbscript):/i.test(rawUrl)) continue;
    const resolvedUrl = resolveRepoRelativeUrl(rawUrl, baseUrl);
    if (/^(javascript|data|vbscript):/i.test(resolvedUrl)) continue;

    const internalName =
      typeof rec.internalName === 'string' && rec.internalName.trim()
        ? rec.internalName.trim()
        : typeof rec.id === 'string' && rec.id.trim()
        ? rec.id.trim()
        : `cs_plugin_${i}`;
    const name =
      typeof rec.name === 'string' && rec.name.trim()
        ? rec.name.trim()
        : internalName;
    const version =
      typeof rec.version === 'number' || typeof rec.version === 'string'
        ? String(rec.version)
        : '1';
    const authors = Array.isArray(rec.authors)
      ? rec.authors.map((a) => String(a).trim()).filter(Boolean)
      : [];
    const tvTypes = Array.isArray(rec.tvTypes)
      ? rec.tvTypes.map((t) => String(t).trim()).filter(Boolean)
      : [];
    const language =
      typeof rec.language === 'string' && rec.language.trim()
        ? rec.language.trim().toLowerCase()
        : 'ar';

    const rawDesc =
      typeof rec.description === 'string' && rec.description.trim()
        ? rec.description.trim()
        : '';

    const description =
      rawDesc ||
      (authors.length > 0
        ? `إضافة CloudStream (${internalName}) · المطور: ${authors.join('، ')}`
        : `إضافة CloudStream (${internalName})`);

    const isLikelyCs3 = /\.cs3(\?|#|$)/i.test(resolvedUrl);

    entries.push({
      id: `${internalName}::${version}`,
      internalName,
      name,
      description,
      version,
      apiVersion: typeof rec.apiVersion === 'number' ? rec.apiVersion : undefined,
      language,
      tvTypes,
      iconUrl: resolveSafeOptionalUrl(rec.iconUrl ?? rec.icon ?? rec.logo, baseUrl),
      url: resolvedUrl,
      repositoryUrl: resolveSafeOptionalUrl(rec.repositoryUrl, baseUrl),
      authors,
      fileSize: typeof rec.fileSize === 'number' ? rec.fileSize : undefined,
      statusCode: typeof rec.status === 'number' ? rec.status : undefined,
      sourceListUrl: listUrl,
      compatibilityStatus: 'unchecked',
      compatibilityReason: isLikelyCs3
        ? 'حزمة .cs3 — بانتظار فحص البنية الداخلية والتحقق من التوافق.'
        : 'بانتظار فحص مصدر الإضافة.',
      installed: false,
    });
  }

  return entries;
}

const TV_TYPE_LABELS: Record<string, string> = {
  Movie: 'أفلام',
  TvSeries: 'مسلسلات',
  Anime: 'أنمي',
  AnimeMovie: 'أفلام أنمي',
  OVA: 'OVA',
  Cartoon: 'كرتون',
  AsianDrama: 'دراما آسيوية',
  Live: 'بث مباشر',
  TvChannel: 'قنوات تلفزيونية',
  Documentary: 'وثائقي',
  NSFW: 'للكبار',
  Others: 'متنوع',
};

export function formatCloudStreamTvType(rawType: string): string {
  return TV_TYPE_LABELS[rawType] ?? rawType;
}

const LANGUAGE_LABELS: Record<string, string> = {
  ar: 'العربية',
  en: 'الإنجليزية',
  hi: 'الهندية',
  fr: 'الفرنسية',
  tr: 'التركية',
  es: 'الإسبانية',
  ja: 'اليابانية',
  ko: 'الكورية',
  multi: 'متعددة اللغات',
  none: 'بدون لغة محددة',
};

export function formatCloudStreamLanguage(lang: string): string {
  const lower = lang.trim().toLowerCase();
  const label = LANGUAGE_LABELS[lower];
  return label ? `${label} (${lower})` : lower.toUpperCase();
}

export function formatPluginFileSize(bytes?: number): string {
  if (!bytes || bytes <= 0) return 'غير محدد';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function mapTvTypesToMediaTypes(tvTypes: string[]): MediaType[] {
  const out = new Set<MediaType>();
  for (const t of tvTypes) {
    const lower = t.toLowerCase();
    if (lower.includes('series') || lower.includes('drama') || lower === 'anime') {
      out.add('series');
    } else {
      out.add('movie');
    }
  }
  return out.size > 0 ? Array.from(out) : ['movie', 'series'];
}

export function evaluateCloudStreamInspection(
  inspection: CloudStreamCs3Inspection,
  compatibleHttp?: {
    endpoints?: PluginEndpoints;
    catalogs?: CatalogDescriptor[];
    baseUrl?: string;
    inlinePayload?: unknown;
  }
): {
  compatibilityStatus: CloudStreamCompatibilityStatus;
  compatibilityReason: string;
  installed: boolean;
} {
  if (compatibleHttp) {
    return {
      compatibilityStatus: 'compatible_http',
      compatibilityReason: 'إضافة متوافقة توفر بيانات أو نقاط HTTP قابلة للتشغيل في المكتبة.',
      installed: true,
    };
  }

  if (inspection.hasClassesDex || (inspection.isZipArchive && !inspection.runtimeSupportedInWeb)) {
    return {
      compatibilityStatus: 'requires_android_cs_runtime',
      compatibilityReason: inspection.reason,
      installed: false,
    };
  }

  return {
    compatibilityStatus: 'invalid',
    compatibilityReason: inspection.reason || 'ملف الإضافة غير متوافق مع التشغيل.',
    installed: false,
  };
}
