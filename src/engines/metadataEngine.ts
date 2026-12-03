import { normalizeMediaItemRecord } from '../core/protocols';
import { MediaDetail, MediaItem, PluginRecord, ProtocolType } from '../core/types';
import { pushDebugLog } from './debugLogger';
import { fetchExternalJsonStateless } from './pluginManager';

function interpolateMetaUrl(template: string, item: MediaItem, sourceId?: string): string {
  const idToUse = sourceId ?? item.sourceId ?? item.id;
  return template
    .replaceAll('{id}', encodeURIComponent(idToUse))
    .replaceAll('{imdbId}', encodeURIComponent(item.imdbId ?? idToUse))
    .replaceAll('{tmdbId}', encodeURIComponent(item.tmdbId ?? idToUse))
    .replaceAll('{type}', encodeURIComponent(item.type));
}

interface MetaEndpointCandidate {
  pluginId: string;
  pluginName: string;
  protocol: ProtocolType;
  baseUrl: string;
  endpoint: string;
  sourceId: string;
}

export async function fetchMediaMetadata(
  item: MediaItem,
  plugins: PluginRecord[]
): Promise<MediaDetail> {
  const enabled = plugins.filter((p) => p.enabled);
  const candidates: MetaEndpointCandidate[] = [];

  const pushPluginCandidates = (plugin: PluginRecord, sourceId: string) => {
    if (plugin.endpoints.meta) {
      candidates.push({
        pluginId: plugin.id,
        pluginName: plugin.name,
        protocol: plugin.protocol,
        baseUrl: plugin.baseUrl,
        endpoint: plugin.endpoints.meta,
        sourceId,
      });
    }
    if (plugin.protocol === 'nuvio_repo' && plugin.subPlugins) {
      for (const sub of plugin.subPlugins) {
        if (sub.protocol !== 'script_blocked' && sub.endpoints.meta) {
          candidates.push({
            pluginId: plugin.id,
            pluginName: `${plugin.name} · ${sub.name}`,
            protocol: plugin.protocol,
            baseUrl: sub.baseUrl || plugin.baseUrl,
            endpoint: sub.endpoints.meta,
            sourceId,
          });
        }
      }
    } else if (plugin.protocol === 'cloudstream_repo' && plugin.cloudstreamPlugins) {
      for (const cs of plugin.cloudstreamPlugins) {
        if (cs.installed && cs.compatibilityStatus === 'compatible_http' && cs.compatibleEndpoints?.meta) {
          candidates.push({
            pluginId: plugin.id,
            pluginName: `${plugin.name} · ${cs.name}`,
            protocol: 'cloudstream_repo',
            baseUrl: cs.compatibleBaseUrl || plugin.baseUrl,
            endpoint: cs.compatibleEndpoints.meta,
            sourceId,
          });
        }
      }
    }
  };

  const origin = enabled.find((p) => p.id === item.pluginId);
  if (origin) pushPluginCandidates(origin, item.sourceId ?? item.id);

  for (const ref of item.matchingSources ?? []) {
    if (ref.pluginId === item.pluginId) continue;
    const p = enabled.find((pl) => pl.id === ref.pluginId);
    if (p) pushPluginCandidates(p, ref.sourceId);
  }

  for (const cand of candidates) {
    const url = interpolateMetaUrl(cand.endpoint, item, cand.sourceId);
    try {
      const res = await fetchExternalJsonStateless(url);
      const payload = res.data as Record<string, unknown> | null;
      const rawMeta =
        payload && typeof payload === 'object'
          ? payload.meta ?? payload.item ?? payload
          : null;
      const normalized = normalizeMediaItemRecord(
        rawMeta,
        cand.pluginId,
        cand.pluginName,
        cand.protocol,
        item.type,
        item.catalogTag,
        cand.baseUrl
      );
      if (normalized) {
        pushDebugLog({
          pluginId: cand.pluginId,
          pluginName: cand.pluginName,
          protocol: cand.protocol,
          stage: 'meta',
          success: true,
          statusCode: res.status,
          latencyMs: res.latencyMs,
          message: `تم جلب تفاصيل "${normalized.title}" (${normalized.seasons?.length ?? 0} مواسم)`,
        });
        return {
          ...item,
          ...normalized,
          id: item.id,
          pluginId: item.pluginId,
          pluginName: item.pluginName,
          poster: normalized.poster ?? item.poster,
          backdrop: normalized.backdrop ?? item.backdrop,
          landscape: normalized.landscape ?? item.landscape,
          description: normalized.description ?? item.description,
          genres: normalized.genres.length > 0 ? normalized.genres : item.genres,
          matchingSources: item.matchingSources,
          seasons: normalized.seasons ?? item.seasons ?? [],
        };
      }
    } catch (err) {
      pushDebugLog({
        pluginId: cand.pluginId,
        pluginName: cand.pluginName,
        protocol: cand.protocol,
        stage: 'meta',
        success: false,
        latencyMs: 0,
        message: `تعذر جلب التفاصيل الكاملة: ${err instanceof Error ? err.message : 'خطأ'}`,
      });
    }
  }

  return {
    ...item,
    seasons: item.seasons ?? [],
  };
}
