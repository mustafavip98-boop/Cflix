import {
  isCloudStreamRepositoryPayload,
  parseCloudStreamRepositoryManifest,
} from './cloudstreamAdapter';
import { classifyStreamContainer } from './resolver';
import {
  CatalogDescriptor,
  CatalogExtraDescriptor,
  EpisodeItem,
  MediaItem,
  MediaType,
  PluginCapabilityReport,
  PluginEndpoints,
  PluginResource,
  ProtocolType,
  RepositorySubPlugin,
  SeasonGroup,
  StreamSource,
} from './types';

export interface ParsedSourceManifest {
  manifestId: string;
  name: string;
  description: string;
  version: string;
  logo?: string;
  baseUrl: string;
  protocol: ProtocolType;
  resources: PluginResource[];
  types: MediaType[];
  catalogs: CatalogDescriptor[];
  endpoints: PluginEndpoints;
  subPlugins?: RepositorySubPlugin[];
  cloudstreamManifestVersion?: number;
  cloudstreamPluginLists?: string[];
  capabilities: PluginCapabilityReport;
  inlineItems?: MediaItem[];
}

export function resolvePluginBaseUrl(sourceUrl: string, declaredBase?: unknown): string {
  if (typeof declaredBase === 'string' && /^https?:\/\//i.test(declaredBase.trim())) {
    return declaredBase.trim().replace(/\/+$/, '');
  }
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

export function resolveRelativeOrAbsoluteUrl(rawEndpoint: string, baseUrl: string): string {
  const trimmed = rawEndpoint.trim();
  if (!trimmed) return '';
  if (trimmed.startsWith('//')) {
    return `https:${trimmed}`;
  }
  if (/^https?:\/\//i.test(trimmed) || trimmed.startsWith('/')) {
    return trimmed;
  }
  if (!baseUrl) return trimmed;
  return `${baseUrl.replace(/\/+$/, '')}/${trimmed.replace(/^\/+/, '')}`;
}

function resolveOptionalImageUrl(raw: unknown, baseUrl: string): string | undefined {
  if (typeof raw !== 'string') return undefined;
  const trimmed = raw.trim();
  if (!trimmed || trimmed === 'null' || trimmed === 'undefined') return undefined;
  const resolved = resolveRelativeOrAbsoluteUrl(trimmed, baseUrl);
  if (/^(javascript|data|vbscript):/i.test(resolved)) return undefined;
  return resolved;
}

/**
 * Strictly detects which of the 4 supported protocols a payload belongs to:
 * 1. CloudStream Repository (`cloudstream_repo`) — checked before Nuvio/JSON
 * 2. Nuvio Plugin Repository (`nuvio_repo`)
 * 3. Nuvio Addon Protocol (`nuvio_addon`)
 * 4. Documented JSON Source (`json`)
 */
export function detectSourceProtocol(json: unknown): ProtocolType {
  if (!json || typeof json !== 'object' || Array.isArray(json)) {
    return 'json';
  }
  const obj = json as Record<string, unknown>;

  // 1. CloudStream Repository (`repo.json`: name, description, manifestVersion, pluginLists)
  if (isCloudStreamRepositoryPayload(obj)) {
    return 'cloudstream_repo';
  }

  // 2. Nuvio Plugin Repository Protocol (never confuse with Nuvio Addon)
  if (
    obj.pluginType === 'repository' ||
    obj.type === 'repository' ||
    'repoVersion' in obj ||
    Array.isArray(obj.plugins) ||
    Array.isArray(obj.addons) ||
    Array.isArray(obj.repositories)
  ) {
    return 'nuvio_repo';
  }

  // 3. Nuvio Addon Protocol (Addon manifest with resources/catalogs/types/id/version or Nuvio engine)
  const hasAddonManifestShape =
    typeof obj.id === 'string' &&
    typeof obj.name === 'string' &&
    (Array.isArray(obj.resources) ||
      Array.isArray(obj.catalogs) ||
      Array.isArray(obj.types) ||
      'manifestVersion' in obj ||
      obj.engine === 'nuvio' ||
      obj.pluginType === 'nuvio' ||
      'nuvio' in obj ||
      Array.isArray(obj.providers) ||
      Array.isArray(obj.modules));

  if (hasAddonManifestShape) {
    return 'nuvio_addon';
  }

  // 4. Documented JSON Source
  return 'json';
}

export function parseCloudStreamRepoSource(
  json: unknown,
  sourceUrl: string
): ParsedSourceManifest {
  const cs = parseCloudStreamRepositoryManifest(json, sourceUrl);
  return {
    manifestId: cs.manifestId,
    name: cs.name,
    description: cs.description,
    version: cs.version,
    logo: cs.logo,
    baseUrl: cs.baseUrl,
    protocol: 'cloudstream_repo',
    resources: [],
    types: ['movie', 'series'],
    catalogs: [],
    endpoints: {},
    cloudstreamManifestVersion: cs.manifestVersion,
    cloudstreamPluginLists: cs.pluginLists,
    capabilities: cs.capabilities,
  };
}

export function isCinemetaManifest(
  manifestId: string,
  name: string,
  sourceUrl: string
): boolean {
  const haystack = `${manifestId} ${name} ${sourceUrl}`.toLowerCase();
  return haystack.includes('cinemeta');
}

function normalizeStreamsArray(
  rawStreams: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType
): StreamSource[] {
  if (!Array.isArray(rawStreams)) return [];
  const out: StreamSource[] = [];
  for (let i = 0; i < rawStreams.length; i++) {
    const row = rawStreams[i];
    if (!row || typeof row !== 'object') continue;
    const obj = row as Record<string, unknown>;
    const url =
      typeof obj.url === 'string'
        ? obj.url
        : typeof obj.streamUrl === 'string'
        ? obj.streamUrl
        : typeof obj.file === 'string'
        ? obj.file
        : '';
    if (!url || !/^https?:\/\//i.test(url)) continue;

    const behaviorHints =
      obj.behaviorHints && typeof obj.behaviorHints === 'object'
        ? (obj.behaviorHints as Record<string, unknown>)
        : undefined;
    const proxyHeaders =
      behaviorHints?.proxyHeaders && typeof behaviorHints.proxyHeaders === 'object'
        ? ((behaviorHints.proxyHeaders as Record<string, unknown>).request as
            | Record<string, unknown>
            | undefined)
        : undefined;

    const rawHeaders = obj.headers ?? proxyHeaders;
    const headersObj =
      rawHeaders && typeof rawHeaders === 'object'
        ? Object.fromEntries(
            Object.entries(rawHeaders as Record<string, unknown>)
              .filter(([, v]) => typeof v === 'string')
              .map(([k, v]) => [k, String(v)])
          )
        : undefined;

    const container = classifyStreamContainer(
      url,
      typeof obj.mimeType === 'string' ? obj.mimeType : ''
    );
    const quality =
      typeof obj.quality === 'string'
        ? obj.quality
        : typeof obj.label === 'string'
        ? obj.label
        : typeof obj.name === 'string'
        ? obj.name
        : undefined;

    const subtitles = Array.isArray(obj.subtitles)
      ? obj.subtitles
          .filter((s): s is Record<string, unknown> => Boolean(s && typeof s === 'object'))
          .map((s, sIdx) => ({
            id: String(s.id ?? `sub_${sIdx}`),
            url: String(s.url ?? ''),
            lang: String(s.lang ?? 'ar'),
            label: String(s.label ?? s.lang ?? 'ترجمة'),
          }))
          .filter((s) => Boolean(s.url))
      : undefined;

    out.push({
      id: `${pluginId}_s_${i}_${Math.random().toString(36).slice(2, 6)}`,
      pluginId,
      pluginName,
      protocol,
      url,
      title: String(obj.title ?? obj.name ?? quality ?? `مصدر بث ${i + 1}`),
      quality,
      container,
      headers: headersObj && Object.keys(headersObj).length > 0 ? headersObj : undefined,
      subtitles,
      verified: false,
      supportsAdaptiveBitrate: container === 'hls' || container === 'dash',
    });
  }
  return out;
}

function normalizeSeasons(
  rawSeasons: unknown,
  rawVideos: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  mediaId: string,
  baseUrl = ''
): SeasonGroup[] {
  if (Array.isArray(rawSeasons) && rawSeasons.length > 0) {
    const groups: SeasonGroup[] = [];
    for (let sIdx = 0; sIdx < rawSeasons.length; sIdx++) {
      const sObj = rawSeasons[sIdx];
      if (!sObj || typeof sObj !== 'object') continue;
      const seasonRec = sObj as Record<string, unknown>;
      const seasonNum =
        typeof seasonRec.season === 'number'
          ? seasonRec.season
          : typeof seasonRec.number === 'number'
          ? seasonRec.number
          : sIdx + 1;
      const rawEpisodes = Array.isArray(seasonRec.episodes) ? seasonRec.episodes : [];
      const episodes: EpisodeItem[] = [];

      for (let eIdx = 0; eIdx < rawEpisodes.length; eIdx++) {
        const eObj = rawEpisodes[eIdx];
        if (!eObj || typeof eObj !== 'object') continue;
        const epRec = eObj as Record<string, unknown>;
        const epNum =
          typeof epRec.episode === 'number'
            ? epRec.episode
            : typeof epRec.number === 'number'
            ? epRec.number
            : eIdx + 1;
        const epId = String(epRec.id ?? `${mediaId}:${seasonNum}:${epNum}`);
        const epStreams = normalizeStreamsArray(
          epRec.streams ??
            (epRec.streamUrl ? [{ url: epRec.streamUrl, quality: epRec.quality }] : []),
          pluginId,
          pluginName,
          protocol
        );

        episodes.push({
          id: epId,
          season: seasonNum,
          episode: epNum,
          title: String(epRec.title ?? epRec.name ?? `الحلقة ${epNum}`),
          overview:
            typeof epRec.overview === 'string'
              ? epRec.overview
              : typeof epRec.description === 'string'
              ? epRec.description
              : undefined,
          thumbnail: resolveOptionalImageUrl(epRec.thumbnail ?? epRec.thumb, baseUrl),
          released: typeof epRec.released === 'string' ? epRec.released : undefined,
          durationMinutes:
            typeof epRec.durationMinutes === 'number' ? epRec.durationMinutes : undefined,
          streams: epStreams.length > 0 ? epStreams : undefined,
        });
      }

      groups.push({
        season: seasonNum,
        name: String(seasonRec.name ?? `الموسم ${seasonNum}`),
        episodes: episodes.sort((a, b) => a.episode - b.episode),
      });
    }
    return groups.sort((a, b) => a.season - b.season);
  }

  // Standard Addon Meta format: `videos: [{ id, season, episode, title, overview, thumbnail, released }]`
  if (Array.isArray(rawVideos) && rawVideos.length > 0) {
    const bySeason = new Map<number, EpisodeItem[]>();
    for (let i = 0; i < rawVideos.length; i++) {
      const vObj = rawVideos[i];
      if (!vObj || typeof vObj !== 'object') continue;
      const v = vObj as Record<string, unknown>;
      const seasonNum = typeof v.season === 'number' ? v.season : 1;
      const epNum =
        typeof v.episode === 'number'
          ? v.episode
          : typeof v.number === 'number'
          ? v.number
          : i + 1;
      const list = bySeason.get(seasonNum) ?? [];
      const epStreams = normalizeStreamsArray(v.streams, pluginId, pluginName, protocol);
      list.push({
        id: String(v.id ?? `${mediaId}:${seasonNum}:${epNum}`),
        season: seasonNum,
        episode: epNum,
        title: String(v.title ?? v.name ?? `الحلقة ${epNum}`),
        overview: typeof v.overview === 'string' ? v.overview : undefined,
        thumbnail: resolveOptionalImageUrl(v.thumbnail, baseUrl),
        released: typeof v.released === 'string' ? v.released : undefined,
        streams: epStreams.length > 0 ? epStreams : undefined,
      });
      bySeason.set(seasonNum, list);
    }
    return Array.from(bySeason.entries())
      .sort((a, b) => a[0] - b[0])
      .map(([season, episodes]) => ({
        season,
        name: season === 0 ? 'حلقات خاصة' : `الموسم ${season}`,
        episodes: episodes.sort((a, b) => a.episode - b.episode),
      }));
  }

  return [];
}

export function normalizeMediaItemRecord(
  raw: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  fallbackType: MediaType = 'movie',
  catalogTag?: string,
  baseUrl = ''
): MediaItem | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  const title =
    typeof obj.title === 'string'
      ? obj.title.trim()
      : typeof obj.name === 'string'
      ? obj.name.trim()
      : '';
  if (!title) return null;

  const id = String(obj.id ?? obj.imdb_id ?? obj.imdbId ?? `${pluginId}:${title}`);
  const type: MediaType =
    obj.type === 'series' ||
    obj.mediaType === 'series' ||
    Array.isArray(obj.seasons) ||
    Array.isArray(obj.videos)
      ? 'series'
      : fallbackType;

  const rawYear =
    typeof obj.year === 'number'
      ? obj.year
      : typeof obj.releaseYear === 'number'
      ? obj.releaseYear
      : typeof obj.releaseInfo === 'string'
      ? parseInt(obj.releaseInfo.slice(0, 4), 10)
      : undefined;

  const rawRating =
    typeof obj.rating === 'number'
      ? obj.rating
      : typeof obj.imdbRating === 'number' || typeof obj.imdbRating === 'string'
      ? parseFloat(String(obj.imdbRating))
      : undefined;

  const rawPopularity =
    typeof obj.popularity === 'number'
      ? obj.popularity
      : typeof obj.views === 'number'
      ? obj.views
      : undefined;

  const inlineStreams = normalizeStreamsArray(
    obj.streams ??
      (typeof obj.streamUrl === 'string'
        ? [{ url: obj.streamUrl, quality: obj.quality, headers: obj.headers }]
        : []),
    pluginId,
    pluginName,
    protocol
  );

  const seasons = normalizeSeasons(
    obj.seasons,
    obj.videos,
    pluginId,
    pluginName,
    protocol,
    id,
    baseUrl
  );

  const poster = resolveOptionalImageUrl(
    obj.poster ?? obj.posterUrl ?? obj.poster_path ?? obj.cover ?? obj.image ?? obj.thumb,
    baseUrl
  );
  const backdrop = resolveOptionalImageUrl(
    obj.backdrop ?? obj.background ?? obj.backdropUrl ?? obj.backdrop_path ?? obj.fanart,
    baseUrl
  );
  const landscape = resolveOptionalImageUrl(
    obj.landscape ?? obj.landscapeUrl ?? obj.wideImage ?? obj.banner ?? obj.thumbnail ?? backdrop,
    baseUrl
  );

  return {
    id,
    imdbId:
      typeof obj.imdbId === 'string'
        ? obj.imdbId
        : typeof obj.imdb_id === 'string'
        ? obj.imdb_id
        : id.startsWith('tt')
        ? id
        : undefined,
    tmdbId: typeof obj.tmdbId === 'string' || typeof obj.tmdbId === 'number' ? String(obj.tmdbId) : undefined,
    sourceId: id,
    pluginId,
    pluginName,
    protocol,
    type,
    title,
    originalTitle: typeof obj.originalTitle === 'string' ? obj.originalTitle : undefined,
    poster,
    backdrop,
    landscape,
    description:
      typeof obj.description === 'string'
        ? obj.description
        : typeof obj.overview === 'string'
        ? obj.overview
        : typeof obj.synopsis === 'string'
        ? obj.synopsis
        : undefined,
    year: rawYear && !Number.isNaN(rawYear) ? rawYear : undefined,
    rating: rawRating && !Number.isNaN(rawRating) ? rawRating : undefined,
    popularity: rawPopularity && !Number.isNaN(rawPopularity) ? rawPopularity : undefined,
    runtime: typeof obj.runtime === 'string' ? obj.runtime : undefined,
    genres: Array.isArray(obj.genres)
      ? obj.genres.map(String)
      : Array.isArray(obj.categories)
      ? obj.categories.map(String)
      : [],
    director: Array.isArray(obj.director)
      ? obj.director.map(String).join('، ')
      : typeof obj.director === 'string'
      ? obj.director
      : undefined,
    cast: Array.isArray(obj.cast) ? obj.cast.map(String) : undefined,
    country: typeof obj.country === 'string' ? obj.country : undefined,
    language: typeof obj.language === 'string' ? obj.language : undefined,
    catalogTag,
    directStreams: inlineStreams.length > 0 ? inlineStreams : undefined,
    seasons: seasons.length > 0 ? seasons : undefined,
  };
}

function parseAddonResources(rawResources: unknown): Set<PluginResource> {
  const out = new Set<PluginResource>();
  if (!Array.isArray(rawResources)) return out;
  for (const r of rawResources) {
    if (typeof r === 'string') {
      const lower = r.toLowerCase();
      if (lower === 'catalog' || lower === 'meta' || lower === 'stream' || lower === 'subtitles' || lower === 'search') {
        out.add(lower as PluginResource);
      }
    } else if (r && typeof r === 'object') {
      const name = String((r as Record<string, unknown>).name ?? '').toLowerCase();
      if (name === 'catalog' || name === 'meta' || name === 'stream' || name === 'subtitles' || name === 'search') {
        out.add(name as PluginResource);
      }
    }
  }
  return out;
}

/**
 * 1. Dedicated Nuvio Addon Protocol Adapter
 */
export function parseNuvioAddonManifest(
  json: unknown,
  sourceUrl: string
): ParsedSourceManifest {
  if (!json || typeof json !== 'object' || Array.isArray(json)) {
    throw new Error('ملف Nuvio Addon Manifest غير صالح (يجب أن يكون كائن JSON).');
  }
  const obj = json as Record<string, unknown>;
  const name =
    typeof obj.name === 'string'
      ? obj.name
      : typeof obj.title === 'string'
      ? obj.title
      : '';
  if (!name) {
    throw new Error('ملف Nuvio Addon يفتقد اسم الإضافة (name).');
  }

  const manifestId = String(obj.id ?? `nuvio_addon:${sourceUrl}`);
  const baseUrl = resolvePluginBaseUrl(sourceUrl, obj.baseUrl);
  const declaredResources = parseAddonResources(obj.resources);
  const rawEndpoints =
    obj.endpoints && typeof obj.endpoints === 'object'
      ? (obj.endpoints as Record<string, unknown>)
      : {};

  const providers = Array.isArray(obj.providers) ? obj.providers : [];
  let providerStreamEndpoint: string | undefined;
  let providerCatalogEndpoint: string | undefined;
  let hasUnsafeScript = false;

  for (const p of providers) {
    if (!p || typeof p !== 'object') continue;
    const pObj = p as Record<string, unknown>;
    if (typeof pObj.streamEndpoint === 'string' && !providerStreamEndpoint) {
      providerStreamEndpoint = pObj.streamEndpoint;
    }
    if (typeof pObj.catalogEndpoint === 'string' && !providerCatalogEndpoint) {
      providerCatalogEndpoint = pObj.catalogEndpoint;
    }
    if (typeof pObj.scriptUrl === 'string' || typeof pObj.code === 'string') {
      hasUnsafeScript = true;
    }
  }

  const isCinemeta = isCinemetaManifest(manifestId, name, sourceUrl);

  const catalogs: CatalogDescriptor[] = Array.isArray(obj.catalogs)
    ? obj.catalogs
        .filter((c): c is Record<string, unknown> => Boolean(c && typeof c === 'object'))
        .map((c) => {
          const catType: MediaType | 'all' =
            c.type === 'series' ? 'series' : c.type === 'movie' ? 'movie' : 'all';
          const catId = String(c.id ?? 'main');
          const extra: CatalogExtraDescriptor[] = Array.isArray(c.extra)
            ? c.extra
                .filter((ex): ex is Record<string, unknown> => Boolean(ex && typeof ex === 'object'))
                .map((ex) => ({
                  name: String(ex.name ?? ''),
                  isRequired: Boolean(ex.isRequired),
                  options: Array.isArray(ex.options) ? ex.options.map(String) : undefined,
                }))
                .filter((ex) => Boolean(ex.name))
            : [];
          const hasSearchExtra = extra.some((e) => e.name === 'search');
          const hasSkipExtra = extra.some((e) => e.name === 'skip');
          const defaultRestEndpoint =
            baseUrl && catType !== 'all'
              ? `${baseUrl}/catalog/${encodeURIComponent(catType)}/${encodeURIComponent(catId)}.json`
              : undefined;

          return {
            id: catId,
            type: catType,
            name: String(c.name ?? catId),
            endpoint:
              typeof c.endpoint === 'string'
                ? resolveRelativeOrAbsoluteUrl(c.endpoint, baseUrl)
                : defaultRestEndpoint,
            extra: extra.length > 0 ? extra : undefined,
            supportsSearch: hasSearchExtra || Boolean(c.supportsSearch),
            supportsPagination: hasSkipExtra || Boolean(c.supportsPagination ?? true),
          };
        })
    : [];

  const endpoints: PluginEndpoints = {
    catalog:
      typeof rawEndpoints.catalog === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.catalog, baseUrl)
        : typeof obj.catalogUrl === 'string'
        ? resolveRelativeOrAbsoluteUrl(obj.catalogUrl, baseUrl)
        : providerCatalogEndpoint
        ? resolveRelativeOrAbsoluteUrl(providerCatalogEndpoint, baseUrl)
        : undefined,
    movies:
      typeof rawEndpoints.movies === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.movies, baseUrl)
        : undefined,
    series:
      typeof rawEndpoints.series === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.series, baseUrl)
        : undefined,
    search:
      typeof rawEndpoints.search === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.search, baseUrl)
        : typeof obj.searchUrl === 'string'
        ? resolveRelativeOrAbsoluteUrl(obj.searchUrl, baseUrl)
        : undefined,
    meta:
      typeof rawEndpoints.meta === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.meta, baseUrl)
        : typeof obj.metaUrl === 'string'
        ? resolveRelativeOrAbsoluteUrl(obj.metaUrl, baseUrl)
        : declaredResources.has('meta') && baseUrl
        ? `${baseUrl}/meta/{type}/{id}.json`
        : undefined,
    stream:
      isCinemeta
        ? undefined
        : typeof rawEndpoints.stream === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.stream, baseUrl)
        : typeof obj.streamUrl === 'string'
        ? resolveRelativeOrAbsoluteUrl(obj.streamUrl, baseUrl)
        : providerStreamEndpoint
        ? resolveRelativeOrAbsoluteUrl(providerStreamEndpoint, baseUrl)
        : declaredResources.has('stream') && baseUrl
        ? `${baseUrl}/stream/{type}/{id}.json`
        : undefined,
    subtitles:
      typeof rawEndpoints.subtitles === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.subtitles, baseUrl)
        : declaredResources.has('subtitles') && baseUrl
        ? `${baseUrl}/subtitles/{type}/{id}.json`
        : undefined,
  };

  const inlineItems = extractInlineMediaItems(obj, 'pending', name, 'nuvio_addon', baseUrl);
  const hasStreamableInline =
    !isCinemeta &&
    inlineItems.some(
      (it) =>
        (it.directStreams && it.directStreams.length > 0) ||
        Boolean(it.seasons?.some((s) => s.episodes.some((e) => e.streams && e.streams.length > 0)))
    );

  const supportsCatalog = Boolean(
    declaredResources.has('catalog') ||
      endpoints.catalog ||
      endpoints.movies ||
      endpoints.series ||
      catalogs.length > 0 ||
      inlineItems.length > 0
  );
  const supportsSearch = Boolean(
    declaredResources.has('search') ||
      endpoints.search ||
      catalogs.some((c) => c.supportsSearch) ||
      inlineItems.length > 0
  );
  const supportsMeta = Boolean(
    declaredResources.has('meta') || endpoints.meta || inlineItems.length > 0
  );
  const supportsStream =
    !isCinemeta && Boolean(endpoints.stream || hasStreamableInline);
  const supportsSubtitles = Boolean(
    declaredResources.has('subtitles') || endpoints.subtitles
  );

  const resources: PluginResource[] = [];
  if (supportsCatalog) resources.push('catalog');
  if (supportsSearch) resources.push('search');
  if (supportsMeta) resources.push('meta');
  if (supportsStream) resources.push('stream');
  if (supportsSubtitles) resources.push('subtitles');

  let runtimeConstraint: string | undefined;
  if (isCinemeta) {
    runtimeConstraint =
      'مصدر Cinemeta للبيانات الوصفية والكتالوج فقط: لا يُعد مصدراً لتشغيل الفيديو.';
  } else if (hasUnsafeScript && !supportsStream) {
    runtimeConstraint =
      'تم حظر تنفيذ الشيفرات البرمجية غير الموثوقة؛ هذه الإضافة لا توفر نقاط HTTP متوافقة لاستخراج روابط المشاهدة.';
  } else if (supportsCatalog && !supportsStream) {
    runtimeConstraint =
      'إضافة بيانات وصفية فقط (Metadata/Catalog Only): تعرض القوائم والمعلومات ولا توفر روابط بث.';
  } else if (!supportsCatalog && !supportsStream) {
    runtimeConstraint =
      'ملف Nuvio Addon مقروء لكنه لا يحتوي على كتالوجات أو نقاط استخراج بث صالحة.';
  }

  const types: MediaType[] = Array.isArray(obj.types)
    ? obj.types
        .map((t) => (String(t).toLowerCase() === 'series' ? 'series' : 'movie'))
        .filter((v, i, a) => a.indexOf(v) === i)
    : ['movie', 'series'];

  return {
    manifestId,
    name,
    description: String(obj.description ?? 'إضافة Nuvio Addon'),
    version: String(obj.version ?? '1.0.0'),
    logo: resolveOptionalImageUrl(obj.icon ?? obj.logo, baseUrl),
    baseUrl,
    protocol: 'nuvio_addon',
    resources,
    types: types.length > 0 ? types : ['movie', 'series'],
    catalogs,
    endpoints,
    inlineItems: inlineItems.length > 0 ? inlineItems : undefined,
    capabilities: {
      protocol: 'nuvio_addon',
      detectedFrom: sourceUrl,
      runnable: supportsCatalog || supportsStream,
      isMetadataOnly: isCinemeta || (supportsCatalog && !supportsStream),
      supportsCatalog,
      supportsSearch,
      supportsMeta,
      supportsStream,
      supportsSubtitles,
      runtimeConstraint,
    },
  };
}

/**
 * 2. Dedicated Nuvio Plugin Repository Protocol Adapter
 */
export function parseNuvioRepositoryManifest(
  json: unknown,
  sourceUrl: string
): ParsedSourceManifest {
  if (!json || typeof json !== 'object' || Array.isArray(json)) {
    throw new Error('ملف Nuvio Plugin Repository غير صالح.');
  }
  const obj = json as Record<string, unknown>;
  const name =
    typeof obj.name === 'string'
      ? obj.name
      : typeof obj.title === 'string'
      ? obj.title
      : 'مستودع إضافات Nuvio';
  const baseUrl = resolvePluginBaseUrl(sourceUrl, obj.baseUrl);
  const rawList = Array.isArray(obj.plugins)
    ? obj.plugins
    : Array.isArray(obj.addons)
    ? obj.addons
    : Array.isArray(obj.repositories)
    ? obj.repositories
    : Array.isArray(obj.modules)
    ? obj.modules
    : [];

  const subPlugins: RepositorySubPlugin[] = [];
  const aggregatedCatalogs: CatalogDescriptor[] = [];
  let hasAnyHttpStream = false;
  let hasAnyCatalog = false;
  let hasUnsafeScripts = false;

  for (let i = 0; i < rawList.length; i++) {
    const entry = rawList[i];
    if (!entry || typeof entry !== 'object') continue;
    const rec = entry as Record<string, unknown>;
    const subId = String(rec.id ?? `repo_plugin_${i}`);
    const subName = String(rec.name ?? rec.title ?? `إضافة ${i + 1}`);
    const manifestUrlRaw =
      typeof rec.manifestUrl === 'string'
        ? rec.manifestUrl
        : typeof rec.url === 'string'
        ? rec.url
        : typeof rec.sourceUrl === 'string'
        ? rec.sourceUrl
        : undefined;
    const manifestUrl = manifestUrlRaw
      ? resolveRelativeOrAbsoluteUrl(manifestUrlRaw, baseUrl)
      : undefined;

    if (typeof rec.scriptUrl === 'string' || typeof rec.code === 'string') {
      hasUnsafeScripts = true;
      if (!manifestUrl && !rec.endpoints) {
        subPlugins.push({
          id: subId,
          name: subName,
          description: typeof rec.description === 'string' ? rec.description : undefined,
          version: typeof rec.version === 'string' ? rec.version : undefined,
          logo: resolveOptionalImageUrl(rec.icon ?? rec.logo, baseUrl),
          protocol: 'script_blocked',
          catalogs: [],
          endpoints: {},
          supportsStream: false,
          supportsCatalog: false,
          isMetadataOnly: false,
          error: 'تم استبعاد وحدة سكربت غير مدعومة لحماية التطبيق.',
        });
        continue;
      }
    }

    // Parse inline sub-manifest descriptor if endpoints/catalogs exist right inside the repo entry
    const subProtocol: 'nuvio_addon' | 'json' =
      rec.protocol === 'json' || Array.isArray(rec.items) || Array.isArray(rec.movies)
        ? 'json'
        : 'nuvio_addon';

    const parsedSub =
      subProtocol === 'json'
        ? parseJsonSource({ ...rec, name: subName }, manifestUrl ?? sourceUrl)
        : parseNuvioAddonManifest(
            {
              ...rec,
              name: subName,
              baseUrl: rec.baseUrl ?? (manifestUrl ? resolvePluginBaseUrl(manifestUrl) : baseUrl),
            },
            manifestUrl ?? sourceUrl
          );

    if (parsedSub.capabilities.supportsStream) hasAnyHttpStream = true;
    if (parsedSub.capabilities.supportsCatalog) hasAnyCatalog = true;
    for (const c of parsedSub.catalogs) {
      aggregatedCatalogs.push(c);
    }

    subPlugins.push({
      id: subId,
      name: subName,
      description: parsedSub.description,
      version: parsedSub.version,
      logo: parsedSub.logo,
      manifestUrl,
      baseUrl: parsedSub.baseUrl,
      protocol: subProtocol,
      catalogs: parsedSub.catalogs,
      endpoints: parsedSub.endpoints,
      supportsStream: parsedSub.capabilities.supportsStream,
      supportsCatalog: parsedSub.capabilities.supportsCatalog,
      isMetadataOnly: parsedSub.capabilities.isMetadataOnly,
    });
  }

  const supportsSearch = subPlugins.some((p) => Boolean(p.endpoints.search || p.catalogs.some((c) => c.supportsSearch)));
  const supportsMeta = subPlugins.some((p) => Boolean(p.endpoints.meta));

  const resources: PluginResource[] = [];
  if (hasAnyCatalog || subPlugins.some((s) => Boolean(s.manifestUrl))) resources.push('catalog');
  if (supportsSearch) resources.push('search');
  if (supportsMeta) resources.push('meta');
  if (hasAnyHttpStream) resources.push('stream');

  return {
    manifestId: String(obj.id ?? `nuvio_repo:${sourceUrl}`),
    name,
    description: String(
      obj.description ?? `مستودع إضافات Nuvio (${subPlugins.length} إضافة)`
    ),
    version: String(obj.version ?? obj.repoVersion ?? '1.0.0'),
    logo: resolveOptionalImageUrl(obj.icon ?? obj.logo, baseUrl),
    baseUrl,
    protocol: 'nuvio_repo',
    resources,
    types: ['movie', 'series'],
    catalogs: aggregatedCatalogs,
    endpoints: {},
    subPlugins,
    capabilities: {
      protocol: 'nuvio_repo',
      detectedFrom: sourceUrl,
      runnable: subPlugins.length > 0,
      isMetadataOnly: hasAnyCatalog && !hasAnyHttpStream,
      supportsCatalog: hasAnyCatalog || subPlugins.some((s) => Boolean(s.manifestUrl)),
      supportsSearch,
      supportsMeta,
      supportsStream: hasAnyHttpStream,
      supportsSubtitles: false,
      runtimeConstraint:
        hasUnsafeScripts && !hasAnyHttpStream
          ? 'بعض وحدات السكربت في المستودع غير مدعومة، وتم تفعيل المصادر المتوافقة فقط.'
          : undefined,
    },
  };
}

function extractInlineMediaItems(
  obj: Record<string, unknown>,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  baseUrl = ''
): MediaItem[] {
  const items: MediaItem[] = [];

  const pushBatch = (arr: unknown, fallbackType: MediaType, tag?: string) => {
    if (!Array.isArray(arr)) return;
    for (const raw of arr) {
      const normalized = normalizeMediaItemRecord(
        raw,
        pluginId,
        pluginName,
        protocol,
        fallbackType,
        tag,
        baseUrl
      );
      if (normalized) items.push(normalized);
    }
  };

  pushBatch(obj.items, 'movie');
  pushBatch(obj.movies, 'movie', 'أفلام');
  pushBatch(obj.series, 'series', 'مسلسلات');
  pushBatch(obj.shows, 'series', 'مسلسلات');

  return items;
}

/**
 * 3. Dedicated Documented JSON Source Adapter
 */
export function parseJsonSource(
  json: unknown,
  sourceUrl: string
): ParsedSourceManifest {
  if (!json || typeof json !== 'object') {
    throw new Error('مصدر JSON غير صالح.');
  }

  const obj: Record<string, unknown> = Array.isArray(json)
    ? { name: 'مصدر JSON', items: json }
    : (json as Record<string, unknown>);

  const baseUrl = resolvePluginBaseUrl(sourceUrl, obj.baseUrl);
  const name =
    typeof obj.name === 'string'
      ? obj.name
      : typeof obj.title === 'string'
      ? obj.title
      : 'مصدر JSON';

  const rawEndpoints =
    obj.endpoints && typeof obj.endpoints === 'object'
      ? (obj.endpoints as Record<string, unknown>)
      : {};

  const endpoints: PluginEndpoints = {
    catalog:
      typeof rawEndpoints.catalog === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.catalog, baseUrl)
        : undefined,
    movies:
      typeof rawEndpoints.movies === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.movies, baseUrl)
        : undefined,
    series:
      typeof rawEndpoints.series === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.series, baseUrl)
        : undefined,
    search:
      typeof rawEndpoints.search === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.search, baseUrl)
        : undefined,
    meta:
      typeof rawEndpoints.meta === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.meta, baseUrl)
        : undefined,
    stream:
      typeof rawEndpoints.stream === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.stream, baseUrl)
        : undefined,
    subtitles:
      typeof rawEndpoints.subtitles === 'string'
        ? resolveRelativeOrAbsoluteUrl(rawEndpoints.subtitles, baseUrl)
        : undefined,
  };

  const inlineItems = extractInlineMediaItems(obj, 'pending', name, 'json', baseUrl);
  const hasStreamableInline = inlineItems.some(
    (it) =>
      (it.directStreams && it.directStreams.length > 0) ||
      Boolean(it.seasons?.some((s) => s.episodes.some((e) => e.streams && e.streams.length > 0)))
  );

  const explicitCatalogs: CatalogDescriptor[] = Array.isArray(obj.catalogs)
    ? obj.catalogs
        .filter((c): c is Record<string, unknown> => Boolean(c && typeof c === 'object'))
        .map((c, idx) => ({
          id: String(c.id ?? `json_cat_${idx}`),
          type: c.type === 'series' ? 'series' : c.type === 'movie' ? 'movie' : 'all',
          name: String(c.name ?? `كتالوج ${idx + 1}`),
          endpoint:
            typeof c.endpoint === 'string'
              ? resolveRelativeOrAbsoluteUrl(c.endpoint, baseUrl)
              : undefined,
          supportsPagination: Boolean(c.supportsPagination ?? true),
        }))
    : [];

  if (inlineItems.length > 0 && explicitCatalogs.length === 0) {
    explicitCatalogs.push({
      id: 'json_inline',
      type: 'all',
      name,
      supportsPagination: false,
    });
  }

  const supportsCatalog = Boolean(
    inlineItems.length > 0 ||
      explicitCatalogs.length > 0 ||
      endpoints.catalog ||
      endpoints.movies ||
      endpoints.series
  );
  const supportsSearch = Boolean(inlineItems.length > 0 || endpoints.search);
  const supportsMeta = Boolean(inlineItems.length > 0 || endpoints.meta);
  const supportsStream = Boolean(hasStreamableInline || endpoints.stream);

  const resources: PluginResource[] = [];
  if (supportsCatalog) resources.push('catalog');
  if (supportsSearch) resources.push('search');
  if (supportsMeta) resources.push('meta');
  if (supportsStream) resources.push('stream');

  let runtimeConstraint: string | undefined;
  if (!supportsCatalog && !supportsStream) {
    runtimeConstraint =
      'ملف JSON مقروء لكنه لا يحتوي على عناصر أفلام/مسلسلات أو نقاط نهاية متوافقة للتشغيل.';
  } else if (supportsCatalog && !supportsStream) {
    runtimeConstraint =
      'مصدر JSON للبيانات الوصفية فقط (Metadata Only): لا يحتوي على روابط تشغيل أو نقطة استخراج Stream.';
  }

  return {
    manifestId: String(obj.id ?? `json:${sourceUrl}`),
    name,
    description: String(
      obj.description ??
        (inlineItems.length > 0
          ? `مصدر JSON يحتوي على ${inlineItems.length} عمل`
          : 'مصدر JSON')
    ),
    version: String(obj.version ?? '1.0.0'),
    logo: resolveOptionalImageUrl(obj.logo ?? obj.icon, baseUrl),
    baseUrl,
    protocol: 'json',
    resources,
    types: ['movie', 'series'],
    catalogs: explicitCatalogs,
    endpoints,
    inlineItems: inlineItems.length > 0 ? inlineItems : undefined,
    capabilities: {
      protocol: 'json',
      detectedFrom: sourceUrl,
      runnable: supportsCatalog || supportsStream,
      isMetadataOnly: supportsCatalog && !supportsStream,
      supportsCatalog,
      supportsSearch,
      supportsMeta,
      supportsStream,
      supportsSubtitles: Boolean(endpoints.subtitles),
      runtimeConstraint,
    },
  };
}
