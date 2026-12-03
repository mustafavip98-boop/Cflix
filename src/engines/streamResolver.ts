import { resolveRelativeOrAbsoluteUrl } from '../core/protocols';
import { classifyStreamContainer } from '../core/resolver';
import {
  EpisodeItem,
  MediaItem,
  PluginRecord,
  ProtocolType,
  StreamSource,
  SubtitleTrack,
} from '../core/types';
import { pushDebugLog } from './debugLogger';
import { fetchExternalJsonStateless } from './pluginManager';

export interface PluginResolutionDiagnostic {
  pluginName: string;
  protocol: string;
  status: string;
  count: number;
  reason?: string;
}

export interface StreamResolutionResult {
  streams: StreamSource[];
  diagnostics: PluginResolutionDiagnostic[];
}

function interpolateStreamUrl(
  template: string,
  item: MediaItem,
  episode?: EpisodeItem,
  sourceId?: string
): string {
  const baseMediaId = sourceId ?? item.sourceId ?? item.id;
  const resolvedEpisodeId = episode
    ? episode.id || `${baseMediaId}:${episode.season}:${episode.episode}`
    : baseMediaId;

  let finalUrl = template
    .replaceAll('{id}', encodeURIComponent(resolvedEpisodeId))
    .replaceAll('{mediaId}', encodeURIComponent(baseMediaId))
    .replaceAll('{imdbId}', encodeURIComponent(item.imdbId ?? baseMediaId))
    .replaceAll('{tmdbId}', encodeURIComponent(item.tmdbId ?? baseMediaId))
    .replaceAll('{type}', encodeURIComponent(item.type))
    .replaceAll('{season}', encodeURIComponent(String(episode?.season ?? 1)))
    .replaceAll('{episode}', encodeURIComponent(String(episode?.episode ?? 1)));

  // If episode is specified and standard /stream/{type}/{id}.json lacked {season}, preserve Stremio-style ep token
  if (episode && !template.includes('{season}') && !episode.id.includes(':')) {
    const token = encodeURIComponent(`${baseMediaId}:${episode.season}:${episode.episode}`);
    finalUrl = template
      .replaceAll('{type}', encodeURIComponent(item.type))
      .replaceAll('{id}', token);
  }
  return finalUrl;
}

function parseSubtitleTracks(rawSubs: unknown, baseUrl = ''): SubtitleTrack[] | undefined {
  if (!Array.isArray(rawSubs)) return undefined;
  const tracks = rawSubs
    .filter((s): s is Record<string, unknown> => Boolean(s && typeof s === 'object'))
    .map((s, idx) => {
      const rawUrl = String(s.url ?? '');
      const url = rawUrl ? resolveRelativeOrAbsoluteUrl(rawUrl, baseUrl) : '';
      return {
        id: String(s.id ?? `sub_${idx}`),
        url,
        lang: String(s.lang ?? 'ar'),
        label: String(s.label ?? s.lang ?? 'ترجمة'),
      };
    })
    .filter((s) => Boolean(s.url) && /^https?:\/\/|^\//i.test(s.url));
  return tracks.length > 0 ? tracks : undefined;
}

function parseStreamObjects(
  payload: unknown,
  pluginId: string,
  pluginName: string,
  protocol: ProtocolType,
  baseUrl = ''
): StreamSource[] {
  const obj =
    payload && typeof payload === 'object' && !Array.isArray(payload)
      ? (payload as Record<string, unknown>)
      : { streams: Array.isArray(payload) ? payload : [] };

  const rawList = Array.isArray(obj.streams)
    ? obj.streams
    : Array.isArray(obj.sources)
    ? obj.sources
    : [];

  const rootSubtitles = parseSubtitleTracks(obj.subtitles, baseUrl);
  const parsed: StreamSource[] = [];

  for (let i = 0; i < rawList.length; i++) {
    const row = rawList[i];
    if (!row || typeof row !== 'object') continue;
    const rec = row as Record<string, unknown>;
    const rawUrl =
      typeof rec.url === 'string'
        ? rec.url
        : typeof rec.streamUrl === 'string'
        ? rec.streamUrl
        : typeof rec.file === 'string'
        ? rec.file
        : '';
    if (!rawUrl) continue;
    const url = resolveRelativeOrAbsoluteUrl(rawUrl, baseUrl);
    if (!/^https?:\/\//i.test(url)) continue;

    const behaviorHints =
      rec.behaviorHints && typeof rec.behaviorHints === 'object'
        ? (rec.behaviorHints as Record<string, unknown>)
        : undefined;
    const proxyHeaders =
      behaviorHints?.proxyHeaders && typeof behaviorHints.proxyHeaders === 'object'
        ? ((behaviorHints.proxyHeaders as Record<string, unknown>).request as
            | Record<string, unknown>
            | undefined)
        : undefined;

    const rawHeaders = rec.headers ?? proxyHeaders;
    const headers =
      rawHeaders && typeof rawHeaders === 'object'
        ? Object.fromEntries(
            Object.entries(rawHeaders as Record<string, unknown>)
              .filter(([, v]) => typeof v === 'string')
              .map(([k, v]) => [k, String(v)])
          )
        : undefined;

    const container = classifyStreamContainer(
      url,
      typeof rec.mimeType === 'string' ? rec.mimeType : ''
    );
    const trackSubs = parseSubtitleTracks(rec.subtitles, baseUrl) ?? rootSubtitles;

    parsed.push({
      id: `${pluginId}_st_${i}_${Math.random().toString(36).slice(2, 6)}`,
      pluginId,
      pluginName,
      protocol,
      url,
      title: String(rec.title ?? rec.name ?? rec.label ?? `رابط تشغيل ${i + 1}`),
      quality:
        typeof rec.quality === 'string'
          ? rec.quality
          : typeof rec.name === 'string'
          ? rec.name
          : undefined,
      container,
      headers: headers && Object.keys(headers).length > 0 ? headers : undefined,
      subtitles: trackSubs,
      verified: false,
      supportsAdaptiveBitrate: container === 'hls' || container === 'dash',
    });
  }
  return parsed;
}

async function probeStreamsOnServer(candidates: StreamSource[]): Promise<StreamSource[]> {
  if (candidates.length === 0) return [];
  const res = await fetch('/api/streams/probe', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ streams: candidates }),
  });
  if (!res.ok) {
    return candidates.map((c) => ({
      ...c,
      verified: false,
      error: 'تعذر التحقق من صلاحية الرابط عبر الوسيط.',
    }));
  }
  const data = (await res.json()) as { streams: StreamSource[] };
  return data.streams;
}

interface StreamQueryTask {
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  baseUrl: string;
  streamEndpoint: string;
  sourceId?: string;
}

export async function resolveStreamsForMedia(
  item: MediaItem,
  plugins: PluginRecord[],
  episode?: EpisodeItem
): Promise<StreamResolutionResult> {
  const enabled = plugins.filter((p) => p.enabled);
  if (enabled.length === 0) {
    return {
      streams: [],
      diagnostics: [
        {
          pluginName: 'النظام',
          protocol: 'none',
          status: 'no_plugins',
          count: 0,
          reason: 'لا توجد إضافات مفعلة حالياً.',
        },
      ],
    };
  }

  const matchingSourceByPlugin = new Map<string, string>(
    (item.matchingSources ?? []).map((m) => [m.pluginId, m.sourceId])
  );

  // Order: originating + matching sources first, then other enabled plugins
  const ordered = [
    ...enabled.filter((p) => p.id === item.pluginId || matchingSourceByPlugin.has(p.id)),
    ...enabled.filter((p) => p.id !== item.pluginId && !matchingSourceByPlugin.has(p.id)),
  ];

  const candidates: StreamSource[] = [];
  const diagnostics: PluginResolutionDiagnostic[] = [];
  const queryTasks: StreamQueryTask[] = [];

  for (const plugin of ordered) {
    // Strictly exclude metadata-only addons (including Cinemeta) from stream extraction
    if (plugin.capabilities.isMetadataOnly || !plugin.capabilities.supportsStream) {
      diagnostics.push({
        pluginName: plugin.name,
        protocol: plugin.protocol,
        status: 'metadata_only',
        count: 0,
        reason:
          plugin.capabilities.runtimeConstraint ||
          'مصدر بيانات وصفية فقط (لا يقدّم روابط تشغيل).',
      });
      continue;
    }

    const matchedSourceId =
      plugin.id === item.pluginId
        ? item.sourceId ?? item.id
        : matchingSourceByPlugin.get(plugin.id);

    // 1. Direct embedded streams (from JSON or inline Nuvio objects matching this item)
    if (plugin.id === item.pluginId) {
      const embedded = episode?.streams ?? item.directStreams ?? [];
      if (embedded.length > 0) {
        for (const st of embedded) {
          candidates.push({
            ...st,
            pluginId: plugin.id,
            pluginName: plugin.name,
          });
        }
        diagnostics.push({
          pluginName: plugin.name,
          protocol: plugin.protocol,
          status: 'ok',
          count: embedded.length,
        });
        continue;
      }
    }

    // 2. Repository sub-plugins (only streamable, non-metadata-only providers)
    if (plugin.protocol === 'nuvio_repo' && plugin.subPlugins) {
      for (const sub of plugin.subPlugins) {
        if (sub.protocol === 'script_blocked' || sub.isMetadataOnly || !sub.supportsStream) {
          if (sub.isMetadataOnly) {
            diagnostics.push({
              pluginName: `${plugin.name} · ${sub.name}`,
              protocol: 'nuvio_repo',
              status: 'metadata_only',
              count: 0,
              reason: 'مزود بيانات وصفية فقط داخل المستودع (تم استبعاده من مصادر البث).',
            });
          }
          continue;
        }
        if (sub.endpoints.stream) {
          queryTasks.push({
            pluginId: plugin.id,
            pluginName: `${plugin.name} · ${sub.name}`,
            protocol: 'nuvio_repo',
            baseUrl: sub.baseUrl || plugin.baseUrl,
            streamEndpoint: sub.endpoints.stream,
            sourceId: matchedSourceId,
          });
        }
      }
      continue;
    }

    // 2b. Installed HTTP-compatible CloudStream Repository plugins
    if (plugin.protocol === 'cloudstream_repo' && plugin.cloudstreamPlugins) {
      for (const cs of plugin.cloudstreamPlugins) {
        if (!cs.installed || cs.compatibilityStatus !== 'compatible_http') continue;
        if (cs.compatibleEndpoints?.stream) {
          queryTasks.push({
            pluginId: plugin.id,
            pluginName: `${plugin.name} · ${cs.name}`,
            protocol: 'cloudstream_repo',
            baseUrl: cs.compatibleBaseUrl || plugin.baseUrl,
            streamEndpoint: cs.compatibleEndpoints.stream,
            sourceId: matchedSourceId,
          });
        }
      }
      continue;
    }

    // 3. Direct Nuvio Addon / JSON stream endpoint
    if (plugin.endpoints.stream) {
      queryTasks.push({
        pluginId: plugin.id,
        pluginName: plugin.name,
        protocol: plugin.protocol,
        baseUrl: plugin.baseUrl,
        streamEndpoint: plugin.endpoints.stream,
        sourceId: matchedSourceId,
      });
    }
  }

  // Wait for ALL matching stream-capable plugins in parallel before reporting final result
  const settled = await Promise.allSettled(
    queryTasks.map(async (task) => {
      const streamUrl = interpolateStreamUrl(
        task.streamEndpoint,
        item,
        episode,
        task.sourceId
      );
      const res = await fetchExternalJsonStateless(streamUrl);
      const extracted = parseStreamObjects(
        res.data,
        task.pluginId,
        task.pluginName,
        task.protocol,
        task.baseUrl
      );
      return { task, res, extracted };
    })
  );

  for (let i = 0; i < settled.length; i++) {
    const r = settled[i];
    const task = queryTasks[i];
    if (r.status === 'fulfilled') {
      const { res, extracted } = r.value;
      candidates.push(...extracted);
      pushDebugLog({
        pluginId: task.pluginId,
        pluginName: task.pluginName,
        protocol: task.protocol,
        stage: 'stream',
        success: extracted.length > 0,
        statusCode: res.status,
        latencyMs: res.latencyMs,
        itemCount: extracted.length,
        message:
          extracted.length > 0
            ? `تم استخراج ${extracted.length} رابط تشغيل لـ ${episode?.id ?? item.id}`
            : `لم تعد الإضافة أي روابط تشغيل لـ ${episode?.id ?? item.id}`,
      });
      diagnostics.push({
        pluginName: task.pluginName,
        protocol: task.protocol,
        status: extracted.length > 0 ? 'ok' : 'empty',
        count: extracted.length,
        reason:
          extracted.length === 0
            ? 'استجابت الإضافة بنجاح لكنها لم تعد روابط تشغيل لهذا العمل.'
            : undefined,
      });
    } else {
      const msg = r.reason instanceof Error ? r.reason.message : 'فشل استخراج الروابط';
      pushDebugLog({
        pluginId: task.pluginId,
        pluginName: task.pluginName,
        protocol: task.protocol,
        stage: 'stream',
        success: false,
        latencyMs: 0,
        message: `خطأ استخراج Stream: ${msg}`,
      });
      diagnostics.push({
        pluginName: task.pluginName,
        protocol: task.protocol,
        status: 'error',
        count: 0,
        reason: msg,
      });
    }
  }

  // Deduplicate candidate URLs while keeping subtitles/headers
  const uniqueCandidates = candidates.filter(
    (s, idx, arr) => arr.findIndex((x) => x.url === s.url) === idx
  );

  const probed = await probeStreamsOnServer(uniqueCandidates);
  for (const p of probed) {
    pushDebugLog({
      pluginId: p.pluginId,
      pluginName: p.pluginName,
      protocol: p.protocol,
      stage: 'probe',
      success: p.verified,
      statusCode: p.verificationStatus,
      latencyMs: p.latencyMs ?? 0,
      streamType: p.container,
      message: p.verified
        ? `تم التحقق من مصدر ${p.container.toUpperCase()} بنجاح`
        : `استبعاد رابط غير صالح: ${p.error ?? 'غير قابل للتشغيل'}`,
    });
  }

  return {
    streams: probed,
    diagnostics,
  };
}
