export type ProtocolType = 'nuvio_addon' | 'nuvio_repo' | 'cloudstream_repo' | 'json';

export type PluginResource = 'catalog' | 'search' | 'meta' | 'stream' | 'subtitles';

export type MediaType = 'movie' | 'series';

export type PluginConnectionStatus =
  | 'connected'
  | 'metadata_only'
  | 'partial'
  | 'repo_index'
  | 'error';

export interface CatalogExtraDescriptor {
  name: string;
  isRequired?: boolean;
  options?: string[];
}

export interface CatalogDescriptor {
  id: string;
  type: MediaType | 'all';
  name: string;
  endpoint?: string;
  extra?: CatalogExtraDescriptor[];
  supportsSearch?: boolean;
  supportsPagination?: boolean;
}

export interface PluginEndpoints {
  catalog?: string;
  movies?: string;
  series?: string;
  search?: string;
  meta?: string;
  stream?: string;
  subtitles?: string;
}

export interface RepositorySubPlugin {
  id: string;
  name: string;
  description?: string;
  version?: string;
  logo?: string;
  manifestUrl?: string;
  baseUrl?: string;
  protocol: 'nuvio_addon' | 'json' | 'script_blocked';
  catalogs: CatalogDescriptor[];
  endpoints: PluginEndpoints;
  supportsStream: boolean;
  supportsCatalog: boolean;
  isMetadataOnly: boolean;
  error?: string;
}

export type CloudStreamCompatibilityStatus =
  | 'unchecked'
  | 'compatible_http'
  | 'requires_android_cs_runtime'
  | 'invalid';

export interface CloudStreamCs3Inspection {
  isZipArchive: boolean;
  hasManifest: boolean;
  hasClassesDex: boolean;
  dexMagic?: string;
  pluginClassName?: string;
  requiresResources?: boolean;
  manifestName?: string;
  manifestVersion?: number;
  entries: string[];
  actualSizeBytes: number;
  runtimeSupportedInWeb: boolean;
  reason: string;
}

export interface CloudStreamPluginEntry {
  id: string;
  internalName: string;
  name: string;
  description: string;
  version: string;
  apiVersion?: number;
  language: string;
  tvTypes: string[];
  iconUrl?: string;
  url: string;
  repositoryUrl?: string;
  authors: string[];
  fileSize?: number;
  statusCode?: number;
  sourceListUrl: string;
  compatibilityStatus: CloudStreamCompatibilityStatus;
  compatibilityReason?: string;
  cs3Inspection?: CloudStreamCs3Inspection;
  installed: boolean;
  /** Optional declarative manifest if the plugin exposes compatible HTTP/JSON endpoints */
  compatibleEndpoints?: PluginEndpoints;
  compatibleCatalogs?: CatalogDescriptor[];
  compatibleBaseUrl?: string;
  compatibleInlinePayload?: unknown;
}

export interface PluginCapabilityReport {
  protocol: ProtocolType;
  detectedFrom: string;
  runnable: boolean;
  isMetadataOnly: boolean;
  supportsCatalog: boolean;
  supportsSearch: boolean;
  supportsMeta: boolean;
  supportsStream: boolean;
  supportsSubtitles: boolean;
  runtimeConstraint?: string;
}

export interface PluginRecord {
  id: string;
  manifestId: string;
  name: string;
  description: string;
  version: string;
  logo?: string;
  url: string;
  baseUrl: string;
  protocol: ProtocolType;
  enabled: boolean;
  resources: PluginResource[];
  types: MediaType[];
  catalogs: CatalogDescriptor[];
  endpoints: PluginEndpoints;
  subPlugins?: RepositorySubPlugin[];
  cloudstreamManifestVersion?: number;
  cloudstreamPluginLists?: string[];
  cloudstreamPlugins?: CloudStreamPluginEntry[];
  cloudstreamListErrors?: string[];
  capabilities: PluginCapabilityReport;
  connectionStatus: PluginConnectionStatus;
  verifiedCatalogCount: number;
  verifiedItemCount: number;
  /** Raw parsed JSON cached locally for inline JSON sources */
  inlinePayload?: unknown;
  lastCheckedAt?: string;
  lastLatencyMs?: number;
  lastStatus?: number;
  lastError?: string;
}

export interface SubtitleTrack {
  id: string;
  url: string;
  lang: string;
  label: string;
}

export interface StreamSource {
  id: string;
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  url: string;
  proxiedUrl?: string;
  title: string;
  quality?: string;
  container: 'hls' | 'dash' | 'mp4' | 'html_rejected' | 'unknown';
  headers?: Record<string, string>;
  subtitles?: SubtitleTrack[];
  verified: boolean;
  verificationStatus?: number;
  contentType?: string;
  error?: string;
  latencyMs?: number;
  supportsAdaptiveBitrate: boolean;
}

export interface EpisodeItem {
  id: string;
  season: number;
  episode: number;
  title: string;
  overview?: string;
  thumbnail?: string;
  released?: string;
  durationMinutes?: number;
  streams?: StreamSource[];
}

export interface SeasonGroup {
  season: number;
  name: string;
  episodes: EpisodeItem[];
}

export interface MatchingPluginRef {
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  sourceId: string;
}

export interface MediaItem {
  id: string;
  imdbId?: string;
  tmdbId?: string;
  sourceId: string;
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  type: MediaType;
  title: string;
  originalTitle?: string;
  poster?: string;
  backdrop?: string;
  landscape?: string;
  description?: string;
  year?: number;
  rating?: number;
  popularity?: number;
  runtime?: string;
  genres: string[];
  director?: string;
  cast?: string[];
  country?: string;
  language?: string;
  catalogTag?: string;
  directStreams?: StreamSource[];
  seasons?: SeasonGroup[];
  matchingSources?: MatchingPluginRef[];
}

export interface MediaDetail extends MediaItem {
  seasons: SeasonGroup[];
}

export interface HistoryEntry {
  item: MediaItem;
  episodeId?: string;
  season?: number;
  episode?: number;
  episodeTitle?: string;
  positionSeconds: number;
  durationSeconds: number;
  updatedAt: string;
}

export type BandwidthMode = 'auto' | 'low' | 'medium' | 'high';

export interface NetworkQualityProfile {
  mode: BandwidthMode;
  maxHeight: number | null;
  prefetchBatches: number;
  imageWidth: number;
  maxBufferLength: number;
}

export interface DebugLogEntry {
  id: string;
  timestamp: string;
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  stage: 'manifest' | 'catalog' | 'search' | 'meta' | 'stream' | 'probe';
  success: boolean;
  statusCode?: number;
  latencyMs: number;
  message: string;
  itemCount?: number;
  streamType?: string;
  details?: string;
}

export interface HomeSections {
  featured: MediaItem | null;
  continueWatching: HistoryEntry[];
  latestMovies: MediaItem[];
  latestSeries: MediaItem[];
  mostWatched: MediaItem[];
  categories: Array<{ name: string; items: MediaItem[] }>;
  recommended: MediaItem[];
  allMovies: MediaItem[];
  allSeries: MediaItem[];
}

export interface CatalogPageResult {
  items: MediaItem[];
  hasMore: boolean;
  nextPageToken?: string;
}
