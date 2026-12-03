import {
  evaluateCloudStreamInspection,
  mapTvTypesToMediaTypes,
  parseCloudStreamPluginsList,
} from '../core/cloudstreamAdapter';
import {
  detectSourceProtocol,
  normalizeMediaItemRecord,
  parseCloudStreamRepoSource,
  parseJsonSource,
  parseNuvioAddonManifest,
  parseNuvioRepositoryManifest,
  resolvePluginBaseUrl,
} from '../core/protocols';
import {
  CatalogDescriptor,
  CloudStreamCs3Inspection,
  CloudStreamPluginEntry,
  PluginConnectionStatus,
  PluginRecord,
  PluginResource,
  ProtocolType,
  RepositorySubPlugin,
} from '../core/types';
import { pushDebugLog } from './debugLogger';

const PLUGINS_STORAGE_KEY = 'ciflix.plugins.v3';

export async function fetchExternalJsonStateless(url: string): Promise<{
  data: unknown;
  status: number;
  latencyMs: number;
}> {
  const trimmed = url.trim();
  const started = Date.now();

  if (trimmed.startsWith('/')) {
    const res = await fetch(trimmed);
    const latencyMs = Date.now() - started;
    if (!res.ok) {
      throw new Error(`الخادم أعاد رمز الحالة ${res.status}`);
    }
    const data = await res.json();
    return { data, status: res.status, latencyMs };
  }

  const proxyRes = await fetch('/api/proxy/fetch', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ url: trimmed }),
  });
  const payload = (await proxyRes.json().catch(() => ({}))) as {
    data?: unknown;
    status?: number;
    latencyMs?: number;
    error?: string;
  };
  if (!proxyRes.ok) {
    throw new Error(payload.error || `تعذر الاتصال بالرابط (${proxyRes.status})`);
  }
  return {
    data: payload.data,
    status: payload.status ?? 200,
    latencyMs: payload.latencyMs ?? Date.now() - started,
  };
}

export function loadLocalPlugins(): PluginRecord[] {
  try {
    const raw = window.localStorage.getItem(PLUGINS_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as PluginRecord[]) : [];
  } catch {
    return [];
  }
}

export function saveLocalPlugins(plugins: PluginRecord[]): void {
  try {
    window.localStorage.setItem(PLUGINS_STORAGE_KEY, JSON.stringify(plugins));
  } catch {
    // ignore storage quota
  }
}

export function updatePluginRuntimeStatus(
  pluginId: string,
  patch: Partial<
    Pick<
      PluginRecord,
      | 'connectionStatus'
      | 'verifiedCatalogCount'
      | 'verifiedItemCount'
      | 'lastError'
      | 'lastCheckedAt'
      | 'lastLatencyMs'
      | 'lastStatus'
    >
  >
): void {
  const current = loadLocalPlugins();
  let changed = false;
  const next = current.map((p) => {
    if (p.id !== pluginId) return p;
    changed = true;
    return { ...p, ...patch };
  });
  if (changed) {
    saveLocalPlugins(next);
  }
}

function countItemsInPayload(
  payload: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  baseUrl: string
): number {
  if (!payload || typeof payload !== 'object') return 0;
  const obj = Array.isArray(payload)
    ? { items: payload }
    : (payload as Record<string, unknown>);
  let count = 0;
  for (const key of ['items', 'results', 'metas', 'movies', 'series', 'shows']) {
    const arr = obj[key];
    if (!Array.isArray(arr)) continue;
    for (const row of arr) {
      if (
        normalizeMediaItemRecord(
          row,
          pluginId,
          pluginName,
          protocol,
          key === 'series' || key === 'shows' ? 'series' : 'movie',
          undefined,
          baseUrl
        )
      ) {
        count += 1;
      }
    }
  }
  return count;
}

async function hydrateRepositorySubPlugins(
  subPlugins: RepositorySubPlugin[],
  repoName: string,
  repoId: string
): Promise<RepositorySubPlugin[]> {
  const settled = await Promise.allSettled(
    subPlugins.map(async (sub): Promise<RepositorySubPlugin> => {
      if (sub.protocol === 'script_blocked' || !sub.manifestUrl) {
        return sub;
      }
      // Always inspect manifestUrl when provided so repository links get full real catalogs & endpoints
      try {
        const res = await fetchExternalJsonStateless(sub.manifestUrl);
        const subProto = detectSourceProtocol(res.data);
        if (subProto === 'json') {
          const parsed = parseJsonSource(res.data, sub.manifestUrl);
          return {
            ...sub,
            name: parsed.name || sub.name,
            description: parsed.description || sub.description,
            version: parsed.version || sub.version,
            logo: parsed.logo || sub.logo,
            baseUrl: parsed.baseUrl || resolvePluginBaseUrl(sub.manifestUrl),
            protocol: 'json',
            catalogs: parsed.catalogs,
            endpoints: parsed.endpoints,
            supportsStream: parsed.capabilities.supportsStream,
            supportsCatalog: parsed.capabilities.supportsCatalog,
            isMetadataOnly: parsed.capabilities.isMetadataOnly,
          };
        }
        const parsed = parseNuvioAddonManifest(res.data, sub.manifestUrl);
        return {
          ...sub,
          name: parsed.name || sub.name,
          description: parsed.description || sub.description,
          version: parsed.version || sub.version,
          logo: parsed.logo || sub.logo,
          baseUrl: parsed.baseUrl || resolvePluginBaseUrl(sub.manifestUrl),
          protocol: 'nuvio_addon',
          catalogs: parsed.catalogs,
          endpoints: parsed.endpoints,
          supportsStream: parsed.capabilities.supportsStream,
          supportsCatalog: parsed.capabilities.supportsCatalog,
          isMetadataOnly: parsed.capabilities.isMetadataOnly,
        };
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'تعذر قراءة ملف الإضافة الفرعية';
        pushDebugLog({
          pluginId: repoId,
          pluginName: `${repoName} / ${sub.name}`,
          protocol: 'nuvio_repo',
          stage: 'manifest',
          success: false,
          latencyMs: 0,
          message: `تعذر جلب إضافة المستودع الفرعية: ${msg}`,
        });
        return {
          ...sub,
          error: msg,
        };
      }
    })
  );

  return settled.map((r, idx) =>
    r.status === 'fulfilled' ? r.value : subPlugins[idx]
  );
}

async function hydrateCloudStreamPluginLists(
  listUrls: string[],
  repoName: string,
  repoId: string
): Promise<{ plugins: CloudStreamPluginEntry[]; errors: string[] }> {
  const plugins: CloudStreamPluginEntry[] = [];
  const errors: string[] = [];

  if (listUrls.length === 0) {
    errors.push('لم يعلن المستودع عن أي روابط قوائم إضافات (pluginLists).');
    return { plugins, errors };
  }

  const settled = await Promise.allSettled(
    listUrls.map(async (listUrl) => {
      const res = await fetchExternalJsonStateless(listUrl);
      const parsed = parseCloudStreamPluginsList(res.data, listUrl);
      return { listUrl, res, parsed };
    })
  );

  for (let i = 0; i < settled.length; i++) {
    const r = settled[i];
    const targetUrl = listUrls[i];
    if (r.status === 'fulfilled') {
      plugins.push(...r.value.parsed);
      pushDebugLog({
        pluginId: repoId,
        pluginName: repoName,
        protocol: 'cloudstream_repo',
        stage: 'manifest',
        success: true,
        statusCode: r.value.res.status,
        latencyMs: r.value.res.latencyMs,
        itemCount: r.value.parsed.length,
        message: `تمت قراءة قائمة CloudStream (${r.value.parsed.length} إضافة) من ${targetUrl}`,
      });
    } else {
      const msg = r.reason instanceof Error ? r.reason.message : 'تعذر جلب plugins.json';
      errors.push(`${targetUrl}: ${msg}`);
      pushDebugLog({
        pluginId: repoId,
        pluginName: repoName,
        protocol: 'cloudstream_repo',
        stage: 'manifest',
        success: false,
        latencyMs: 0,
        message: `فشل تحميل قائمة CloudStream (${targetUrl}): ${msg}`,
      });
    }
  }

  const deduped = plugins.filter(
    (p, idx, arr) => arr.findIndex((x) => x.id === p.id && x.url === p.url) === idx
  );

  return { plugins: deduped, errors };
}

function recomputeCloudStreamRepoAggregates(record: PluginRecord): PluginRecord {
  if (record.protocol !== 'cloudstream_repo') return record;
  const list = record.cloudstreamPlugins ?? [];
  const installedCompatible = list.filter(
    (p) => p.installed && p.compatibilityStatus === 'compatible_http'
  );

  const aggregatedCatalogs: CatalogDescriptor[] = [];
  let hasSearch = false;
  let hasMeta = false;
  let hasStream = false;

  for (const p of installedCompatible) {
    for (const c of p.compatibleCatalogs ?? []) {
      aggregatedCatalogs.push({
        ...c,
        id: `${p.id}:${c.id}`,
        name: c.name || p.name,
      });
    }
    if (p.compatibleEndpoints?.search) hasSearch = true;
    if (p.compatibleEndpoints?.meta) hasMeta = true;
    if (p.compatibleEndpoints?.stream) hasStream = true;
  }

  const resources: PluginResource[] = [];
  if (aggregatedCatalogs.length > 0 || installedCompatible.length > 0) {
    resources.push('catalog');
  }
  if (hasSearch) resources.push('search');
  if (hasMeta) resources.push('meta');
  if (hasStream) resources.push('stream');

  const dexBlockedCount = list.filter(
    (p) => p.compatibilityStatus === 'requires_android_cs_runtime'
  ).length;

  let connectionStatus: PluginConnectionStatus = record.connectionStatus;
  if (list.length === 0 && (record.cloudstreamListErrors?.length ?? 0) > 0) {
    connectionStatus = 'error';
  } else if (installedCompatible.length > 0) {
    connectionStatus = 'connected';
  } else {
    connectionStatus = 'repo_index';
  }

  const runtimeConstraint =
    installedCompatible.length > 0
      ? undefined
      : dexBlockedCount > 0
      ? `تم فحص ${dexBlockedCount} إضافة: حزم .cs3 مترجمة لبيئة Android Dalvik DEX ولا يمكن تشغيلها في المتصفح.`
      : `مستودع CloudStream مقروء (${list.length} إضافة متاحة). اختر الإضافات لفحص التوافق.`;

  return {
    ...record,
    resources,
    catalogs: aggregatedCatalogs,
    connectionStatus,
    capabilities: {
      ...record.capabilities,
      protocol: 'cloudstream_repo',
      runnable: installedCompatible.length > 0,
      isMetadataOnly: installedCompatible.length > 0 && !hasStream,
      supportsCatalog: aggregatedCatalogs.length > 0 || installedCompatible.length > 0,
      supportsSearch: hasSearch,
      supportsMeta: hasMeta,
      supportsStream: hasStream,
      runtimeConstraint,
    },
  };
}

/**
 * Never treats manifest parsing alone as full plugin verification.
 * Verifies real catalog endpoints or inline media records before assigning final status.
 */
async function verifyPluginRealCatalogs(
  record: PluginRecord
): Promise<{
  connectionStatus: PluginConnectionStatus;
  verifiedCatalogCount: number;
  verifiedItemCount: number;
  lastError?: string;
}> {
  if (record.protocol === 'cloudstream_repo') {
    const listCount = record.cloudstreamPlugins?.length ?? 0;
    const listErrors = record.cloudstreamListErrors ?? [];
    if (listCount === 0 && listErrors.length > 0) {
      return {
        connectionStatus: 'error',
        verifiedCatalogCount: 0,
        verifiedItemCount: 0,
        lastError: listErrors[0],
      };
    }

    const compatible = (record.cloudstreamPlugins ?? []).filter(
      (p) => p.installed && p.compatibilityStatus === 'compatible_http'
    );
    if (compatible.length === 0) {
      return {
        connectionStatus: 'repo_index',
        verifiedCatalogCount: 0,
        verifiedItemCount: 0,
        lastError: listErrors[0],
      };
    }

    let verifiedCatalogs = 0;
    let verifiedItems = 0;
    for (const p of compatible) {
      if (p.compatibleInlinePayload) {
        const cnt = countItemsInPayload(
          p.compatibleInlinePayload,
          record.id,
          p.name,
          'cloudstream_repo',
          p.compatibleBaseUrl || record.baseUrl
        );
        if (cnt > 0) {
          verifiedCatalogs += 1;
          verifiedItems += cnt;
        }
      }
      for (const c of p.compatibleCatalogs ?? []) {
        if (!c.endpoint) continue;
        try {
          const res = await fetchExternalJsonStateless(c.endpoint);
          verifiedCatalogs += 1;
          verifiedItems += countItemsInPayload(
            res.data,
            record.id,
            p.name,
            'cloudstream_repo',
            p.compatibleBaseUrl || record.baseUrl
          );
        } catch {
          // isolate catalog check failure
        }
      }
    }
    return {
      connectionStatus: verifiedCatalogs > 0 ? 'connected' : 'repo_index',
      verifiedCatalogCount: verifiedCatalogs,
      verifiedItemCount: verifiedItems,
    };
  }

  let verifiedCatalogs = 0;
  let verifiedItems = 0;
  let failedEndpoints = 0;
  let firstError: string | undefined;

  if (record.inlinePayload) {
    const inlineCount = countItemsInPayload(
      record.inlinePayload,
      record.id,
      record.name,
      record.protocol,
      record.baseUrl
    );
    if (inlineCount > 0) {
      verifiedCatalogs += Math.max(1, record.catalogs.length);
      verifiedItems += inlineCount;
    }
  }

  const probeTargets: Array<{ url: string; baseUrl: string }> = [];
  if (record.endpoints.movies) {
    probeTargets.push({ url: record.endpoints.movies, baseUrl: record.baseUrl });
  }
  if (record.endpoints.series) {
    probeTargets.push({ url: record.endpoints.series, baseUrl: record.baseUrl });
  }
  if (record.endpoints.catalog) {
    probeTargets.push({
      url: record.endpoints.catalog
        .replaceAll('{type}', 'movie')
        .replaceAll('{page}', '1')
        .replaceAll('{skip}', '0'),
      baseUrl: record.baseUrl,
    });
  }
  for (const cat of record.catalogs) {
    if (cat.endpoint) {
      probeTargets.push({ url: cat.endpoint, baseUrl: record.baseUrl });
    }
  }
  for (const sub of record.subPlugins ?? []) {
    if (sub.protocol === 'script_blocked') continue;
    const subBase = sub.baseUrl || record.baseUrl;
    if (sub.endpoints.movies) probeTargets.push({ url: sub.endpoints.movies, baseUrl: subBase });
    if (sub.endpoints.series) probeTargets.push({ url: sub.endpoints.series, baseUrl: subBase });
    for (const c of sub.catalogs) {
      if (c.endpoint) probeTargets.push({ url: c.endpoint, baseUrl: subBase });
    }
  }

  const unique = probeTargets.filter(
    (t, idx, arr) => arr.findIndex((x) => x.url === t.url) === idx
  );

  if (unique.length > 0) {
    const settled = await Promise.allSettled(
      unique.slice(0, 6).map(async (target) => {
        const res = await fetchExternalJsonStateless(target.url);
        return countItemsInPayload(
          res.data,
          record.id,
          record.name,
          record.protocol,
          target.baseUrl
        );
      })
    );

    for (const result of settled) {
      if (result.status === 'fulfilled') {
        verifiedCatalogs += 1;
        verifiedItems += result.value;
      } else {
        failedEndpoints += 1;
        if (!firstError) {
          firstError =
            result.reason instanceof Error
              ? result.reason.message
              : 'تعذر جلب أحد الكتالوجات.';
        }
      }
    }
  }

  let connectionStatus: PluginConnectionStatus = 'connected';
  if (verifiedCatalogs === 0 && failedEndpoints > 0) {
    connectionStatus = 'error';
  } else if (
    failedEndpoints > 0 ||
    (record.subPlugins?.some((s) => Boolean(s.error)) ?? false)
  ) {
    connectionStatus = 'partial';
  } else if (record.capabilities.isMetadataOnly) {
    connectionStatus = 'metadata_only';
  } else if (verifiedCatalogs === 0 && !record.capabilities.supportsStream) {
    connectionStatus = 'error';
    firstError = 'لم يعثر على أي كتالوج أو مصدر بث عامل في هذه الإضافة.';
  }

  return {
    connectionStatus,
    verifiedCatalogCount: verifiedCatalogs,
    verifiedItemCount: verifiedItems,
    lastError: firstError,
  };
}

async function buildPluginRecordFromJson(
  json: unknown,
  url: string,
  status: number,
  latencyMs: number,
  customName?: string,
  previousRecord?: PluginRecord
): Promise<PluginRecord> {
  const protocol = detectSourceProtocol(json);
  const parsed =
    protocol === 'cloudstream_repo'
      ? parseCloudStreamRepoSource(json, url)
      : protocol === 'nuvio_repo'
      ? parseNuvioRepositoryManifest(json, url)
      : protocol === 'nuvio_addon'
      ? parseNuvioAddonManifest(json, url)
      : parseJsonSource(json, url);

  const id =
    previousRecord?.id ?? `plg_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
  const shouldCacheInline = Boolean(parsed.inlineItems && parsed.inlineItems.length > 0);

  let subPlugins = parsed.subPlugins;
  let aggregatedCatalogs: CatalogDescriptor[] = [...parsed.catalogs];
  let capabilities = { ...parsed.capabilities };
  let resources = [...parsed.resources];

  let cloudstreamPlugins: CloudStreamPluginEntry[] | undefined;
  let cloudstreamListErrors: string[] | undefined;

  if (protocol === 'cloudstream_repo') {
    const hydrated = await hydrateCloudStreamPluginLists(
      parsed.cloudstreamPluginLists ?? [],
      customName?.trim() || parsed.name,
      id
    );
    const prevById = new Map(
      (previousRecord?.cloudstreamPlugins ?? []).map((p) => [`${p.id}::${p.url}`, p])
    );
    cloudstreamPlugins = hydrated.plugins.map((entry) => {
      const prev = prevById.get(`${entry.id}::${entry.url}`);
      if (!prev) return entry;
      return {
        ...entry,
        compatibilityStatus: prev.compatibilityStatus,
        compatibilityReason: prev.compatibilityReason,
        cs3Inspection: prev.cs3Inspection,
        installed: prev.installed,
        compatibleEndpoints: prev.compatibleEndpoints,
        compatibleCatalogs: prev.compatibleCatalogs,
        compatibleBaseUrl: prev.compatibleBaseUrl,
        compatibleInlinePayload: prev.compatibleInlinePayload,
      };
    });
    cloudstreamListErrors = hydrated.errors.length > 0 ? hydrated.errors : undefined;
  } else if (protocol === 'nuvio_repo' && subPlugins && subPlugins.length > 0) {
    subPlugins = await hydrateRepositorySubPlugins(
      subPlugins,
      customName?.trim() || parsed.name,
      id
    );
    const allCats: CatalogDescriptor[] = [];
    for (const s of subPlugins) {
      for (const c of s.catalogs) {
        allCats.push({
          ...c,
          id: `${s.id}:${c.id}`,
          name: c.name || s.name,
        });
      }
    }
    if (allCats.length > 0) aggregatedCatalogs = allCats;

    const anyStream = subPlugins.some((s) => s.supportsStream && !s.isMetadataOnly);
    const anyCatalog = subPlugins.some((s) => s.supportsCatalog);
    const anySearch = subPlugins.some(
      (s) => Boolean(s.endpoints.search || s.catalogs.some((c) => c.supportsSearch))
    );
    const anyMeta = subPlugins.some((s) => Boolean(s.endpoints.meta));

    resources = [];
    if (anyCatalog) resources.push('catalog');
    if (anySearch) resources.push('search');
    if (anyMeta) resources.push('meta');
    if (anyStream) resources.push('stream');

    capabilities = {
      ...capabilities,
      runnable: anyCatalog || anyStream,
      isMetadataOnly: anyCatalog && !anyStream,
      supportsCatalog: anyCatalog,
      supportsSearch: anySearch,
      supportsMeta: anyMeta,
      supportsStream: anyStream,
    };
  }

  let draft: PluginRecord = {
    id,
    manifestId: parsed.manifestId,
    name: customName?.trim() || parsed.name,
    description: parsed.description,
    version: parsed.version,
    logo: parsed.logo,
    url,
    baseUrl: parsed.baseUrl,
    protocol: parsed.protocol,
    enabled: previousRecord?.enabled ?? true,
    resources,
    types: parsed.types,
    catalogs: aggregatedCatalogs,
    endpoints: parsed.endpoints,
    subPlugins,
    cloudstreamManifestVersion: parsed.cloudstreamManifestVersion,
    cloudstreamPluginLists: parsed.cloudstreamPluginLists,
    cloudstreamPlugins,
    cloudstreamListErrors,
    capabilities,
    connectionStatus:
      protocol === 'cloudstream_repo'
        ? 'repo_index'
        : capabilities.isMetadataOnly
        ? 'metadata_only'
        : 'connected',
    verifiedCatalogCount: 0,
    verifiedItemCount: 0,
    inlinePayload: shouldCacheInline ? json : undefined,
    lastCheckedAt: new Date().toISOString(),
    lastLatencyMs: latencyMs,
    lastStatus: status,
  };

  if (protocol === 'cloudstream_repo') {
    draft = recomputeCloudStreamRepoAggregates(draft);
  }

  const verification = await verifyPluginRealCatalogs(draft);
  return {
    ...draft,
    connectionStatus: verification.connectionStatus,
    verifiedCatalogCount: verification.verifiedCatalogCount,
    verifiedItemCount: verification.verifiedItemCount,
    lastError: verification.lastError,
  };
}

export async function installPluginFromUrl(
  url: string,
  customName?: string
): Promise<PluginRecord> {
  const cleanUrl = url.trim();
  if (!cleanUrl) {
    throw new Error('يرجى إدخال رابط Nuvio Addon أو Repository أو CloudStream أو JSON.');
  }

  let fetched: { data: unknown; status: number; latencyMs: number };
  try {
    fetched = await fetchExternalJsonStateless(cleanUrl);
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'فشل الاتصال بالرابط.';
    pushDebugLog({
      pluginId: 'pending',
      pluginName: customName || cleanUrl,
      protocol: 'nuvio_addon',
      stage: 'manifest',
      success: false,
      latencyMs: 0,
      message: `فشل جلب المصدر: ${msg}`,
    });
    throw err;
  }

  const existingAll = loadLocalPlugins();
  const prev = existingAll.find((p) => p.url === cleanUrl);
  const record = await buildPluginRecordFromJson(
    fetched.data,
    cleanUrl,
    fetched.status,
    fetched.latencyMs,
    customName,
    prev
  );

  const existing = existingAll.filter((p) => p.url !== cleanUrl);
  saveLocalPlugins([record, ...existing]);

  pushDebugLog({
    pluginId: record.id,
    pluginName: record.name,
    protocol: record.protocol,
    stage: 'manifest',
    success: record.connectionStatus !== 'error',
    statusCode: fetched.status,
    latencyMs: fetched.latencyMs,
    itemCount:
      record.protocol === 'cloudstream_repo'
        ? record.cloudstreamPlugins?.length ?? 0
        : record.verifiedItemCount,
    message:
      record.protocol === 'cloudstream_repo'
        ? `تم التعرف على مستودع CloudStream (${record.cloudstreamPlugins?.length ?? 0} إضافة متاحة في القائمة)`
        : `تم فحص وتفعيل (${record.protocol}) · الكتالوجات العاملة: ${record.verifiedCatalogCount} · العناصر: ${record.verifiedItemCount}`,
    details: record.lastError || record.capabilities.runtimeConstraint,
  });

  return record;
}

export interface CloudStreamBatchInspectSummary {
  updatedRecord: PluginRecord;
  checkedCount: number;
  compatibleCount: number;
  androidRuntimeRequiredCount: number;
  invalidCount: number;
}

/**
 * Inspects selected CloudStream plugins via backend `/api/cloudstream/inspect-cs3`.
 * Honestly classifies compiled `.cs3` Dalvik/DEX plugins as requiring Android CloudStream runtime
 * (never faking execution or library items), while enabling any genuinely HTTP-compatible plugins.
 */
export async function inspectAndInstallCloudStreamPlugins(
  repoId: string,
  pluginIds: string[]
): Promise<CloudStreamBatchInspectSummary> {
  const all = loadLocalPlugins();
  const repo = all.find((p) => p.id === repoId && p.protocol === 'cloudstream_repo');
  if (!repo || !repo.cloudstreamPlugins) {
    throw new Error('لم يتم العثور على مستودع CloudStream المطلوب.');
  }

  const targetIds = new Set(pluginIds);
  const targets = repo.cloudstreamPlugins.filter((p) => targetIds.has(p.id));
  if (targets.length === 0) {
    throw new Error('يرجى تحديد إضافة واحدة على الأقل للفحص.');
  }

  const results = new Map<string, CloudStreamPluginEntry>();

  await Promise.allSettled(
    targets.map(async (entry) => {
      try {
        const res = await fetch('/api/cloudstream/inspect-cs3', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ url: entry.url }),
        });
        const payload = (await res.json().catch(() => ({}))) as {
          inspection?: CloudStreamCs3Inspection;
          jsonPayload?: unknown;
          error?: string;
        };

        if (!res.ok || !payload.inspection) {
          throw new Error(payload.error || `تعذر فحص الإضافة (${res.status})`);
        }

        let compatibleHttp:
          | {
              endpoints?: PluginRecord['endpoints'];
              catalogs?: CatalogDescriptor[];
              baseUrl?: string;
              inlinePayload?: unknown;
            }
          | undefined;

        if (payload.inspection.runtimeSupportedInWeb && payload.jsonPayload) {
          const proto = detectSourceProtocol(payload.jsonPayload);
          if (proto === 'nuvio_addon') {
            const parsed = parseNuvioAddonManifest(payload.jsonPayload, entry.url);
            if (parsed.capabilities.supportsCatalog || parsed.capabilities.supportsStream) {
              compatibleHttp = {
                endpoints: parsed.endpoints,
                catalogs: parsed.catalogs,
                baseUrl: parsed.baseUrl,
                inlinePayload: parsed.inlineItems ? payload.jsonPayload : undefined,
              };
            }
          } else if (proto === 'json') {
            const parsed = parseJsonSource(payload.jsonPayload, entry.url);
            if (parsed.capabilities.supportsCatalog || parsed.capabilities.supportsStream) {
              compatibleHttp = {
                endpoints: parsed.endpoints,
                catalogs: parsed.catalogs,
                baseUrl: parsed.baseUrl,
                inlinePayload: parsed.inlineItems ? payload.jsonPayload : undefined,
              };
            }
          }
        }

        const evaluated = evaluateCloudStreamInspection(payload.inspection, compatibleHttp);
        const updatedEntry: CloudStreamPluginEntry = {
          ...entry,
          cs3Inspection: payload.inspection,
          compatibilityStatus: evaluated.compatibilityStatus,
          compatibilityReason: evaluated.compatibilityReason,
          installed: evaluated.installed,
          compatibleEndpoints: compatibleHttp?.endpoints,
          compatibleCatalogs: compatibleHttp?.catalogs,
          compatibleBaseUrl: compatibleHttp?.baseUrl,
          compatibleInlinePayload: compatibleHttp?.inlinePayload,
        };
        results.set(entry.id, updatedEntry);

        pushDebugLog({
          pluginId: repo.id,
          pluginName: `${repo.name} · ${entry.name}`,
          protocol: 'cloudstream_repo',
          stage: 'manifest',
          success: evaluated.compatibilityStatus === 'compatible_http',
          latencyMs: 0,
          message:
            evaluated.compatibilityStatus === 'compatible_http'
              ? `تم تثبيت وتفعيل إضافة متوافقة (${entry.name})`
              : `فحص .cs3 (${entry.name}): ${evaluated.compatibilityReason}`,
          details: payload.inspection.pluginClassName
            ? `Class: ${payload.inspection.pluginClassName} · Types: ${mapTvTypesToMediaTypes(entry.tvTypes).join(',')}`
            : undefined,
        });
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'فشل فحص ملف الإضافة.';
        results.set(entry.id, {
          ...entry,
          compatibilityStatus: 'invalid',
          compatibilityReason: msg,
          installed: false,
        });
      }
    })
  );

  const mergedPlugins = repo.cloudstreamPlugins.map((p) => results.get(p.id) ?? p);
  let updatedRecord = recomputeCloudStreamRepoAggregates({
    ...repo,
    cloudstreamPlugins: mergedPlugins,
    lastCheckedAt: new Date().toISOString(),
  });
  const verification = await verifyPluginRealCatalogs(updatedRecord);
  updatedRecord = {
    ...updatedRecord,
    connectionStatus: verification.connectionStatus,
    verifiedCatalogCount: verification.verifiedCatalogCount,
    verifiedItemCount: verification.verifiedItemCount,
    lastError: verification.lastError,
  };

  saveLocalPlugins(all.map((p) => (p.id === repo.id ? updatedRecord : p)));

  let compatibleCount = 0;
  let androidRuntimeRequiredCount = 0;
  let invalidCount = 0;
  for (const r of results.values()) {
    if (r.compatibilityStatus === 'compatible_http') compatibleCount += 1;
    else if (r.compatibilityStatus === 'requires_android_cs_runtime')
      androidRuntimeRequiredCount += 1;
    else invalidCount += 1;
  }

  return {
    updatedRecord,
    checkedCount: results.size,
    compatibleCount,
    androidRuntimeRequiredCount,
    invalidCount,
  };
}

export async function uninstallCloudStreamPlugin(
  repoId: string,
  pluginId: string
): Promise<PluginRecord> {
  const all = loadLocalPlugins();
  const repo = all.find((p) => p.id === repoId && p.protocol === 'cloudstream_repo');
  if (!repo || !repo.cloudstreamPlugins) {
    throw new Error('لم يتم العثور على مستودع CloudStream.');
  }
  const merged = repo.cloudstreamPlugins.map((p) =>
    p.id === pluginId ? { ...p, installed: false } : p
  );
  let updated = recomputeCloudStreamRepoAggregates({
    ...repo,
    cloudstreamPlugins: merged,
  });
  const verification = await verifyPluginRealCatalogs(updated);
  updated = {
    ...updated,
    connectionStatus: verification.connectionStatus,
    verifiedCatalogCount: verification.verifiedCatalogCount,
    verifiedItemCount: verification.verifiedItemCount,
  };
  saveLocalPlugins(all.map((p) => (p.id === repo.id ? updated : p)));
  return updated;
}

export async function installPluginFromLocalFile(
  fileName: string,
  rawText: string,
  customName?: string
): Promise<PluginRecord> {
  let json: unknown;
  try {
    json = JSON.parse(rawText);
  } catch {
    throw new Error('الملف المستورد ليس بصيغة JSON صالحة.');
  }

  const record = await buildPluginRecordFromJson(
    json,
    `local://${fileName}`,
    200,
    1,
    customName
  );
  record.inlinePayload = json;

  const existing = loadLocalPlugins();
  saveLocalPlugins([record, ...existing]);

  pushDebugLog({
    pluginId: record.id,
    pluginName: record.name,
    protocol: record.protocol,
    stage: 'manifest',
    success: true,
    statusCode: 200,
    latencyMs: 1,
    itemCount:
      record.protocol === 'cloudstream_repo'
        ? record.cloudstreamPlugins?.length ?? 0
        : record.verifiedItemCount,
    message: `تم استيراد الملف المحلي (${fileName}) كـ ${record.protocol}`,
    details: record.capabilities.runtimeConstraint,
  });

  return record;
}

export function toggleLocalPlugin(pluginId: string): PluginRecord[] {
  const next = loadLocalPlugins().map((p) =>
    p.id === pluginId ? { ...p, enabled: !p.enabled } : p
  );
  saveLocalPlugins(next);
  return next;
}

export function removeLocalPlugin(pluginId: string): PluginRecord[] {
  const next = loadLocalPlugins().filter((p) => p.id !== pluginId);
  saveLocalPlugins(next);
  return next;
}

export async function refreshLocalPlugin(plugin: PluginRecord): Promise<PluginRecord> {
  if (plugin.url.startsWith('local://')) return plugin;
  return installPluginFromUrl(plugin.url, plugin.name);
}
