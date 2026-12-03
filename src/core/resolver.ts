import { MediaItem, NetworkQualityProfile, StreamSource } from './types';

export function classifyStreamContainer(
  url: string,
  contentType = ''
): StreamSource['container'] {
  const ct = contentType.toLowerCase();
  const cleanUrl = url.split('?')[0].toLowerCase();

  if (ct.includes('text/html') || ct.includes('application/xhtml+xml')) {
    return 'html_rejected';
  }
  if (
    cleanUrl.endsWith('.m3u8') ||
    ct.includes('application/vnd.apple.mpegurl') ||
    ct.includes('application/x-mpegurl')
  ) {
    return 'hls';
  }
  if (cleanUrl.endsWith('.mpd') || ct.includes('application/dash+xml')) {
    return 'dash';
  }
  if (
    cleanUrl.endsWith('.mp4') ||
    cleanUrl.endsWith('.webm') ||
    cleanUrl.endsWith('.mkv') ||
    ct.includes('video/mp4') ||
    ct.includes('video/webm') ||
    ct.includes('video/x-matroska')
  ) {
    return 'mp4';
  }
  return 'unknown';
}

export function isHtmlResponse(contentType = '', bodySnippet = ''): boolean {
  const ct = contentType.toLowerCase();
  if (ct.includes('text/html') || ct.includes('application/xhtml+xml')) {
    return true;
  }
  const snippet = bodySnippet.trimStart().slice(0, 200).toLowerCase();
  return (
    snippet.startsWith('<!doctype html') ||
    snippet.startsWith('<html') ||
    snippet.includes('<head>')
  );
}

export interface AdaptiveLevel {
  index: number;
  height: number;
  bitrate: number;
}

export function selectAdaptiveQualityForNetwork(
  levels: AdaptiveLevel[],
  profile: NetworkQualityProfile
): number {
  if (levels.length === 0) return -1;

  if (profile.mode === 'auto' && profile.maxHeight === null) {
    return -1;
  }

  const cap = profile.maxHeight ?? 720;
  const eligible = levels
    .filter((l) => l.height > 0 && l.height <= cap)
    .sort((a, b) => b.height - a.height || b.bitrate - a.bitrate);

  if (eligible.length > 0) {
    return eligible[0].index;
  }

  // Fallback cleanly to lowest bitrate level actually supported by the stream
  const lowest = [...levels].sort((a, b) => a.bitrate - b.bitrate)[0];
  return lowest ? lowest.index : -1;
}

export function deduplicateMediaItems(
  items: MediaItem[],
  streamablePluginIds?: Set<string>
): MediaItem[] {
  const seen = new Map<string, MediaItem>();

  const scoreItem = (it: MediaItem): number => {
    const canStream =
      Boolean(it.directStreams?.length) ||
      Boolean(it.seasons?.some((s) => s.episodes.some((e) => e.streams?.length))) ||
      Boolean(streamablePluginIds?.has(it.pluginId));
    return (
      (canStream ? 5 : 0) +
      (it.poster ? 2 : 0) +
      (it.backdrop ? 2 : 0) +
      (it.landscape ? 1 : 0) +
      (it.description ? 1 : 0) +
      (it.imdbId ? 2 : 0)
    );
  };

  for (const item of items) {
    const key = item.imdbId
      ? `${item.type}:${item.imdbId.toLowerCase()}`
      : item.tmdbId
      ? `${item.type}:tmdb:${item.tmdbId}`
      : `${item.type}:${item.title.trim().toLowerCase()}:${item.year ?? ''}`;

    const existing = seen.get(key);
    const ref = {
      pluginId: item.pluginId,
      pluginName: item.pluginName,
      protocol: item.protocol,
      sourceId: item.sourceId,
    };

    if (!existing) {
      seen.set(key, {
        ...item,
        matchingSources: item.matchingSources ?? [ref],
      });
      continue;
    }

    const existingScore = scoreItem(existing);
    const candidateScore = scoreItem(item);

    const primary = candidateScore > existingScore ? item : existing;
    const secondary = candidateScore > existingScore ? existing : item;

    const mergedRefs = [...(existing.matchingSources ?? [])];
    if (!mergedRefs.some((r) => r.pluginId === ref.pluginId && r.sourceId === ref.sourceId)) {
      mergedRefs.push(ref);
    }

    seen.set(key, {
      ...primary,
      poster: primary.poster ?? secondary.poster,
      backdrop: primary.backdrop ?? secondary.backdrop,
      landscape: primary.landscape ?? secondary.landscape,
      description: primary.description ?? secondary.description,
      rating: primary.rating ?? secondary.rating,
      popularity: primary.popularity ?? secondary.popularity,
      imdbId: primary.imdbId ?? secondary.imdbId,
      tmdbId: primary.tmdbId ?? secondary.tmdbId,
      directStreams: primary.directStreams?.length
        ? primary.directStreams
        : secondary.directStreams,
      seasons: primary.seasons?.length ? primary.seasons : secondary.seasons,
      genres: primary.genres.length >= secondary.genres.length ? primary.genres : secondary.genres,
      matchingSources: mergedRefs,
    });
  }

  return Array.from(seen.values());
}

export function redactSensitiveData(input: string): string {
  return input
    .replace(/(password|pass|token|auth|cookie|key)=([^&\s]+)/gi, '$1=[REDACTED]')
    .replace(/Bearer\s+[A-Za-z0-9\-._~+/]+=*/gi, 'Bearer [REDACTED]')
    .replace(/(Cookie|Authorization|X-Auth-Token)\s*:\s*[^\r\n]+/gi, '$1: [REDACTED]');
}

export function getNetworkProfile(mode: NetworkQualityProfile['mode']): NetworkQualityProfile {
  switch (mode) {
    case 'low':
      return {
        mode: 'low',
        maxHeight: 360,
        prefetchBatches: 4,
        imageWidth: 300,
        maxBufferLength: 15,
      };
    case 'medium':
      return {
        mode: 'medium',
        maxHeight: 480,
        prefetchBatches: 6,
        imageWidth: 480,
        maxBufferLength: 25,
      };
    case 'high':
      return {
        mode: 'high',
        maxHeight: 720,
        prefetchBatches: 12,
        imageWidth: 780,
        maxBufferLength: 45,
      };
    case 'auto':
    default:
      return {
        mode: 'auto',
        maxHeight: null,
        prefetchBatches: 10,
        imageWidth: 500,
        maxBufferLength: 30,
      };
  }
}
