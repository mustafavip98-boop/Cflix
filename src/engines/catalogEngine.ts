import {
  normalizeMediaItemRecord,
  parseJsonSource,
  parseNuvioAddonManifest,
} from '../core/protocols';
import { deduplicateMediaItems } from '../core/resolver';
import {
  MediaItem,
  MediaType,
  PluginRecord,
  ProtocolType,
} from '../core/types';
import { pushDebugLog } from './debugLogger';
import {
  fetchExternalJsonStateless,
  updatePluginRuntimeStatus,
} from './pluginManager';

const CATALOG_CACHE_KEY = 'ciflix.catalog.cache.v1';
const CATALOG_CACHE_TTL_MS = 5 * 60 * 1000;

export interface CatalogCursor {
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  baseUrl: string;
  templateOrBaseUrl: string;
  type: MediaType;
  catalogName: string;
  nextPage: number;
  nextSkip: number;
  nextPageUrl?: string;
}

export interface CatalogLoadResult {
  items: MediaItem[];
  hasMore: boolean;
  nextCursors: CatalogCursor[];
}

interface CatalogCachePayload {
  savedAt: number;
  signature: string;
  result: CatalogLoadResult;
}

function buildPluginsSignature(plugins: PluginRecord[]): string {
  return plugins
    .filter((p) => p.enabled)
    .map((p) => {
      const csCount = (p.cloudstreamPlugins ?? []).filter((cp) => cp.installed).length;
      return `${p.id}:${p.url}:${p.verifiedCatalogCount}:${csCount}:${p.lastCheckedAt ?? ''}`;
    })
    .join('|');
}

export function clearCatalogCache(): void {
  try {
    window.localStorage.removeItem(CATALOG_CACHE_KEY);
  } catch {
    // ignore
  }
}

function readCachedCatalog(signature: string): CatalogLoadResult | null {
  try {
    const raw = window.localStorage.getItem(CATALOG_CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as CatalogCachePayload;
    if (
      parsed.signature !== signature ||
      Date.now() - parsed.savedAt > CATALOG_CACHE_TTL_MS
    ) {
      return null;
    }
    return parsed.result;
  } catch {
    return null;
  }
}

function writeCachedCatalog(signature: string, result: CatalogLoadResult): void {
  try {
    const payload: CatalogCachePayload = {
      savedAt: Date.now(),
      signature,
      result,
    };
    window.localStorage.setItem(CATALOG_CACHE_KEY, JSON.stringify(payload));
  } catch {
    // ignore storage quota
  }
}

function extractItemsAndPagination(
  payload: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  baseUrl: string,
  fallbackType: MediaType = 'movie',
  catalogTag?: string
): { items: MediaItem[]; hasMore: boolean; nextPageUrl?: string } {
  if (!payload) return { items: [], hasMore: false };
  const obj = Array.isArray(payload)
    ? { items: payload }
    : typeof payload === 'object'
    ? (payload as Record<string, unknown>)
    : null;
  if (!obj) return { items: [], hasMore: false };

  const results: MediaItem[] = [];
  const collect = (arr: unknown, typeHint: MediaType) => {
    if (!Array.isArray(arr)) return;
    for (const raw of arr) {
      const normalized = normalizeMediaItemRecord(
        raw,
        pluginId,
        pluginName,
        protocol,
        typeHint,
        catalogTag,
        baseUrl
      );
      if (normalized) results.push(normalized);
    }
  };

  collect(obj.items, fallbackType);
  collect(obj.results, fallbackType);
  collect(obj.metas, fallbackType);
  collect(obj.movies, 'movie');
  collect(obj.series, 'series');
  collect(obj.shows, 'series');

  const hasMore = Boolean(
    obj.hasMore === true ||
      typeof obj.nextPage === 'string' ||
      typeof obj.nextUrl === 'string'
  );
  const nextPageUrl =
    typeof obj.nextUrl === 'string'
      ? obj.nextUrl
      : typeof obj.nextPage === 'string' && obj.nextPage.startsWith('http')
      ? obj.nextPage
      : undefined;

  return { items: results, hasMore, nextPageUrl };
}

function interpolateCatalogPageUrl(
  rawUrl: string,
  page: number,
  skip: number,
  type: MediaType
): string {
  if (
    rawUrl.includes('{page}') ||
    rawUrl.includes('{skip}') ||
    rawUrl.includes('{type}')
  ) {
    return rawUrl
      .replaceAll('{page}', String(page))
      .replaceAll('{skip}', String(skip))
      .replaceAll('{type}', encodeURIComponent(type));
  }
  if (page <= 1 && skip === 0) return rawUrl;
  const sep = rawUrl.includes('?') ? '&' : '?';
  return `${rawUrl}${sep}page=${page}&skip=${skip}`;
}

interface CatalogTarget {
  url: string;
  baseUrl: string;
  type: MediaType;
  name: string;
}

function collectAllTargetsForPlugin(plugin: PluginRecord): CatalogTarget[] {
  const targets: CatalogTarget[] = [];

  if (plugin.protocol === 'cloudstream_repo' && plugin.cloudstreamPlugins) {
    for (const cs of plugin.cloudstreamPlugins) {
      if (!cs.installed || cs.compatibilityStatus !== 'compatible_http') continue;
      const csBase = cs.compatibleBaseUrl || plugin.baseUrl;
      if (cs.compatibleEndpoints?.movies) {
        targets.push({
          url: cs.compatibleEndpoints.movies,
          baseUrl: csBase,
          type: 'movie',
          name: `${cs.name} — أفلام`,
        });
      }
      if (cs.compatibleEndpoints?.series) {
        targets.push({
          url: cs.compatibleEndpoints.series,
          baseUrl: csBase,
          type: 'series',
          name: `${cs.name} — مسلسلات`,
        });
      }
      if (cs.compatibleEndpoints?.catalog) {
        targets.push({
          url: cs.compatibleEndpoints.catalog,
          baseUrl: csBase,
          type: 'movie',
          name: cs.name,
        });
      }
      for (const cat of cs.compatibleCatalogs ?? []) {
        if (cat.endpoint) {
          targets.push({
            url: cat.endpoint,
            baseUrl: csBase,
            type: cat.type === 'series' ? 'series' : 'movie',
            name: cat.name || cs.name,
          });
        }
      }
    }
  } else if (plugin.protocol === 'nuvio_repo' && plugin.subPlugins) {
    for (const sub of plugin.subPlugins) {
      if (sub.protocol === 'script_blocked' || !sub.supportsCatalog) continue;
      const subBase = sub.baseUrl || plugin.baseUrl;
      if (sub.endpoints.movies) {
        targets.push({
          url: sub.endpoints.movies,
          baseUrl: subBase,
          type: 'movie',
          name: `${sub.name} — أفلام`,
        });
      }
      if (sub.endpoints.series) {
        targets.push({
          url: sub.endpoints.series,
          baseUrl: subBase,
          type: 'series',
          name: `${sub.name} — مسلسلات`,
        });
      }
      if (sub.endpoints.catalog) {
        targets.push({
          url: sub.endpoints.catalog,
          baseUrl: subBase,
          type: 'movie',
          name: sub.name,
        });
      }
      for (const cat of sub.catalogs) {
        if (cat.endpoint) {
          targets.push({
            url: cat.endpoint,
            baseUrl: subBase,
            type: cat.type === 'series' ? 'series' : 'movie',
            name: cat.name,
          });
        }
      }
    }
  } else {
    if (plugin.endpoints.movies) {
      targets.push({
        url: plugin.endpoints.movies,
        baseUrl: plugin.baseUrl,
        type: 'movie',
        name: 'الأفلام',
      });
    }
    if (plugin.endpoints.series) {
      targets.push({
        url: plugin.endpoints.series,
        baseUrl: plugin.baseUrl,
        type: 'series',
        name: 'المسلسلات',
      });
    }
    if (plugin.endpoints.catalog) {
      targets.push({
        url: plugin.endpoints.catalog,
        baseUrl: plugin.baseUrl,
        type: 'movie',
        name: 'الكتالوج العام',
      });
    }
    for (const cat of plugin.catalogs) {
      if (cat.endpoint) {
        targets.push({
          url: cat.endpoint,
          baseUrl: plugin.baseUrl,
          type: cat.type === 'series' ? 'series' : 'movie',
          name: cat.name,
        });
      }
    }
  }

  return targets.filter(
    (t, idx, arr) => arr.findIndex((x) => x.url === t.url) === idx
  );
}

async function fetchCatalogForSinglePlugin(
  plugin: PluginRecord
): Promise<{ items: MediaItem[]; cursors: CatalogCursor[] }> {
  if (!plugin.enabled || !plugin.capabilities.supportsCatalog) {
    return { items: [], cursors: [] };
  }

  const collected: MediaItem[] = [];
  const cursors: CatalogCursor[] = [];

  // 1. Inline items for JSON, Nuvio Addons, or compatible CloudStream HTTP plugins
  if (plugin.protocol === 'cloudstream_repo' && plugin.cloudstreamPlugins) {
    for (const cs of plugin.cloudstreamPlugins) {
      if (!cs.installed || cs.compatibilityStatus !== 'compatible_http' || !cs.compatibleInlinePayload) {
        continue;
      }
      const parsed = parseJsonSource(cs.compatibleInlinePayload, cs.url);
      for (const it of parsed.inlineItems ?? []) {
        collected.push({
          ...it,
          pluginId: plugin.id,
          pluginName: `${plugin.name} · ${cs.name}`,
          protocol: 'cloudstream_repo',
        });
      }
    }
  } else if (plugin.inlinePayload) {
    const parsed =
      plugin.protocol === 'nuvio_addon'
        ? parseNuvioAddonManifest(plugin.inlinePayload, plugin.url)
        : parseJsonSource(plugin.inlinePayload, plugin.url);
    for (const it of parsed.inlineItems ?? []) {
      collected.push({
        ...it,
        pluginId: plugin.id,
        pluginName: plugin.name,
      });
    }
  }

  // 2. ALL declared catalog targets (never slice/truncate user catalogs)
  const targets = collectAllTargetsForPlugin(plugin);
  const settled = await Promise.allSettled(
    targets.map(async (target) => {
      const pageUrl = interpolateCatalogPageUrl(target.url, 1, 0, target.type);
      const res = await fetchExternalJsonStateless(pageUrl);
      const { items, hasMore, nextPageUrl } = extractItemsAndPagination(
        res.data,
        plugin.id,
        plugin.name,
        plugin.protocol,
        target.baseUrl,
        target.type,
        target.name
      );
      return { target, res, items, hasMore, nextPageUrl };
    })
  );

  let okCount = collected.length > 0 ? 1 : 0;
  let failCount = 0;
  let lastFailMsg: string | undefined;

  for (let i = 0; i < settled.length; i++) {
    const r = settled[i];
    const target = targets[i];
    if (r.status === 'fulfilled') {
      okCount += 1;
      collected.push(...r.value.items);
      if (r.value.hasMore) {
        cursors.push({
          pluginId: plugin.id,
          pluginName: plugin.name,
          protocol: plugin.protocol,
          baseUrl: target.baseUrl,
          templateOrBaseUrl: target.url,
          type: target.type,
          catalogName: target.name,
          nextPage: 2,
          nextSkip: r.value.items.length,
          nextPageUrl: r.value.nextPageUrl,
        });
      }
      pushDebugLog({
        pluginId: plugin.id,
        pluginName: plugin.name,
        protocol: plugin.protocol,
        stage: 'catalog',
        success: true,
        statusCode: r.value.res.status,
        latencyMs: r.value.res.latencyMs,
        itemCount: r.value.items.length,
        message: `جلب "${target.name}": ${r.value.items.length} عمل`,
      });
    } else {
      failCount += 1;
      lastFailMsg =
        r.reason instanceof Error ? r.reason.message : 'فشل الاتصال بالكتالوج';
      pushDebugLog({
        pluginId: plugin.id,
        pluginName: plugin.name,
        protocol: plugin.protocol,
        stage: 'catalog',
        success: false,
        latencyMs: 0,
        message: `فشل جلب "${target.name}": ${lastFailMsg}`,
      });
    }
  }

  // Isolate failures and keep plugin status accurate without throwing
  if (targets.length > 0) {
    const nextStatus =
      okCount === 0 && failCount > 0
        ? 'error'
        : failCount > 0
        ? 'partial'
        : plugin.capabilities.isMetadataOnly
        ? 'metadata_only'
        : 'connected';
    updatePluginRuntimeStatus(plugin.id, {
      connectionStatus: nextStatus,
      verifiedCatalogCount: okCount,
      verifiedItemCount: collected.length,
      lastError: failCount > 0 ? lastFailMsg : undefined,
      lastCheckedAt: new Date().toISOString(),
    });
  }

  return { items: collected, cursors };
}

function getStreamablePluginIds(plugins: PluginRecord[]): Set<string> {
  return new Set(
    plugins
      .filter(
        (p) =>
          p.enabled &&
          p.capabilities.supportsStream &&
          !p.capabilities.isMetadataOnly
      )
      .map((p) => p.id)
  );
}

export async function fetchAllCatalogItemsWithMeta(
  plugins: PluginRecord[],
  forceRefresh = false
): Promise<CatalogLoadResult> {
  const active = plugins.filter((p) => p.enabled && p.capabilities.supportsCatalog);
  if (active.length === 0) {
    return { items: [], hasMore: false, nextCursors: [] };
  }

  const signature = buildPluginsSignature(plugins);
  if (!forceRefresh) {
    const cached = readCachedCatalog(signature);
    if (cached) return cached;
  }

  const streamableIds = getStreamablePluginIds(plugins);
  const settled = await Promise.allSettled(
    active.map((p) => fetchCatalogForSinglePlugin(p))
  );

  const allItems: MediaItem[] = [];
  const allCursors: CatalogCursor[] = [];
  for (const res of settled) {
    if (res.status === 'fulfilled') {
      allItems.push(...res.value.items);
      allCursors.push(...res.value.cursors);
    }
  }

  const deduped = deduplicateMediaItems(allItems, streamableIds);
  const result: CatalogLoadResult = {
    items: deduped,
    hasMore: allCursors.length > 0,
    nextCursors: allCursors,
  };
  writeCachedCatalog(signature, result);
  return result;
}

export async function fetchAllCatalogItems(
  plugins: PluginRecord[],
  _batchLimit?: number
): Promise<MediaItem[]> {
  const res = await fetchAllCatalogItemsWithMeta(plugins);
  return res.items;
}

export async function loadNextCatalogPages(
  plugins: PluginRecord[],
  cursors: CatalogCursor[],
  existingItems: MediaItem[]
): Promise<CatalogLoadResult> {
  if (cursors.length === 0) {
    return { items: existingItems, hasMore: false, nextCursors: [] };
  }

  const streamableIds = getStreamablePluginIds(plugins);
  const nextItems: MediaItem[] = [];
  const nextCursors: CatalogCursor[] = [];

  const settled = await Promise.allSettled(
    cursors.map(async (cursor) => {
      const targetUrl =
        cursor.nextPageUrl ??
        interpolateCatalogPageUrl(
          cursor.templateOrBaseUrl,
          cursor.nextPage,
          cursor.nextSkip,
          cursor.type
        );
      const res = await fetchExternalJsonStateless(targetUrl);
      const page = extractItemsAndPagination(
        res.data,
        cursor.pluginId,
        cursor.pluginName,
        cursor.protocol,
        cursor.baseUrl,
        cursor.type,
        cursor.catalogName
      );
      return { cursor, page };
    })
  );

  for (const r of settled) {
    if (r.status !== 'fulfilled') continue;
    const { cursor, page } = r.value;
    nextItems.push(...page.items);
    if (page.hasMore && page.items.length > 0) {
      nextCursors.push({
        ...cursor,
        nextPage: cursor.nextPage + 1,
        nextSkip: cursor.nextSkip + page.items.length,
        nextPageUrl: page.nextPageUrl,
      });
    }
  }

  const merged = deduplicateMediaItems(
    [...existingItems, ...nextItems],
    streamableIds
  );
  return {
    items: merged,
    hasMore: nextCursors.length > 0,
    nextCursors,
  };
}

export async function searchAllPlugins(
  plugins: PluginRecord[],
  query: string
): Promise<MediaItem[]> {
  const q = query.trim();
  if (!q) return [];

  const active = plugins.filter((p) => p.enabled && p.capabilities.supportsCatalog);
  const results: MediaItem[] = [];

  await Promise.allSettled(
    active.map(async (plugin) => {
      const searchTargets: Array<{ url: string; baseUrl: string }> = [];
      if (plugin.endpoints.search) {
        searchTargets.push({
          url: plugin.endpoints.search
            .replaceAll('{query}', encodeURIComponent(q))
            .replaceAll('{q}', encodeURIComponent(q)),
          baseUrl: plugin.baseUrl,
        });
      }
      if (plugin.protocol === 'nuvio_repo' && plugin.subPlugins) {
        for (const sub of plugin.subPlugins) {
          if (sub.protocol !== 'script_blocked' && sub.endpoints.search) {
            searchTargets.push({
              url: sub.endpoints.search
                .replaceAll('{query}', encodeURIComponent(q))
                .replaceAll('{q}', encodeURIComponent(q)),
              baseUrl: sub.baseUrl || plugin.baseUrl,
            });
          }
        }
      } else if (plugin.protocol === 'cloudstream_repo' && plugin.cloudstreamPlugins) {
        for (const cs of plugin.cloudstreamPlugins) {
          if (cs.installed && cs.compatibilityStatus === 'compatible_http' && cs.compatibleEndpoints?.search) {
            searchTargets.push({
              url: cs.compatibleEndpoints.search
                .replaceAll('{query}', encodeURIComponent(q))
                .replaceAll('{q}', encodeURIComponent(q)),
              baseUrl: cs.compatibleBaseUrl || plugin.baseUrl,
            });
          }
        }
      }

      if (searchTargets.length > 0) {
        let gotAny = false;
        for (const t of searchTargets) {
          try {
            const res = await fetchExternalJsonStateless(t.url);
            const { items } = extractItemsAndPagination(
              res.data,
              plugin.id,
              plugin.name,
              plugin.protocol,
              t.baseUrl
            );
            results.push(...items);
            gotAny = true;
            pushDebugLog({
              pluginId: plugin.id,
              pluginName: plugin.name,
              protocol: plugin.protocol,
              stage: 'search',
              success: true,
              statusCode: res.status,
              latencyMs: res.latencyMs,
              itemCount: items.length,
              message: `نتائج البحث عن "${q}": ${items.length}`,
            });
          } catch (err) {
            pushDebugLog({
              pluginId: plugin.id,
              pluginName: plugin.name,
              protocol: plugin.protocol,
              stage: 'search',
              success: false,
              latencyMs: 0,
              message: `فشل البحث عن "${q}": ${err instanceof Error ? err.message : 'خطأ'}`,
            });
          }
        }
        if (gotAny) return;
      }

      const { items } = await fetchCatalogForSinglePlugin(plugin);
      const lower = q.toLowerCase();
      results.push(
        ...items.filter(
          (it) =>
            it.title.toLowerCase().includes(lower) ||
            (it.originalTitle ?? '').toLowerCase().includes(lower) ||
            (it.description ?? '').toLowerCase().includes(lower) ||
            it.genres.some((g) => g.toLowerCase().includes(lower))
        )
      );
    })
  );

  return deduplicateMediaItems(results, getStreamablePluginIds(plugins));
}
