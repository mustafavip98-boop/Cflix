import {
  ArrowRight,
  Bookmark,
  CheckCircle2,
  Heart,
  Loader2,
  Play,
  Tv,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import {
  EpisodeItem,
  MediaDetail,
  MediaItem,
  PluginRecord,
  StreamSource,
} from '../core/types';
import { buildProxiedImageUrl, isLocalOrRelativeAsset } from '../engines/imageCache';
import { fetchMediaMetadata } from '../engines/metadataEngine';
import {
  resolveStreamsForMedia,
  StreamResolutionResult,
} from '../engines/streamResolver';
import { MediaPosterCard } from './MediaPosterCard';

interface DetailViewProps {
  item: MediaItem;
  plugins: PluginRecord[];
  similarPool: MediaItem[];
  isFavorite: boolean;
  isWatchLater: boolean;
  autoResolveOnMount?: boolean;
  onBack: () => void;
  onToggleFavorite: (item: MediaItem) => void;
  onToggleWatchLater: (item: MediaItem) => void;
  onSelectMedia: (item: MediaItem) => void;
  onStartPlayback: (
    detail: MediaItem,
    stream: StreamSource,
    episode?: EpisodeItem
  ) => void;
}

export function DetailView({
  item,
  plugins,
  similarPool,
  isFavorite,
  isWatchLater,
  autoResolveOnMount = false,
  onBack,
  onToggleFavorite,
  onToggleWatchLater,
  onSelectMedia,
  onStartPlayback,
}: DetailViewProps) {
  const [detail, setDetail] = useState<MediaDetail>({
    ...item,
    seasons: item.seasons ?? [],
  });
  const [loadingMeta, setLoadingMeta] = useState(true);
  const [selectedSeason, setSelectedSeason] = useState<number>(1);
  const [selectedEpisode, setSelectedEpisode] = useState<EpisodeItem | undefined>(
    undefined
  );

  const [resolving, setResolving] = useState(false);
  const [resolution, setResolution] = useState<StreamResolutionResult | null>(null);
  const [resolveError, setResolveError] = useState<string | null>(null);

  const [backdropSrc, setBackdropSrc] = useState<string | undefined>(item.backdrop || item.landscape);
  const [backdropTriedProxy, setBackdropTriedProxy] = useState(false);
  const [posterSrc, setPosterSrc] = useState<string | undefined>(item.poster);
  const [posterTriedProxy, setPosterTriedProxy] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoadingMeta(true);
    setResolution(null);
    setResolveError(null);
    setSelectedEpisode(undefined);
    setBackdropSrc(item.backdrop || item.landscape);
    setBackdropTriedProxy(false);
    setPosterSrc(item.poster);
    setPosterTriedProxy(false);

    fetchMediaMetadata(item, plugins)
      .then((meta) => {
        if (cancelled) return;
        setDetail(meta);
        setBackdropSrc(meta.backdrop || meta.landscape || item.backdrop);
        setPosterSrc(meta.poster || item.poster);
        if (meta.seasons.length > 0) {
          const firstSeason = meta.seasons[0];
          setSelectedSeason(firstSeason.season);
          if (firstSeason.episodes.length > 0) {
            setSelectedEpisode(firstSeason.episodes[0]);
          }
        }
      })
      .finally(() => {
        if (!cancelled) setLoadingMeta(false);
      });

    return () => {
      cancelled = true;
    };
  }, [item, plugins]);

  const handleResolveStreams = async (episodeOverride?: EpisodeItem) => {
    const ep = episodeOverride ?? selectedEpisode;
    setResolving(true);
    setResolveError(null);
    try {
      const res = await resolveStreamsForMedia(detail, plugins, ep);
      setResolution(res);
    } catch (err) {
      setResolveError(
        err instanceof Error ? err.message : 'تعذر البحث عن مصادر المشاهدة.'
      );
    } finally {
      setResolving(false);
    }
  };

  useEffect(() => {
    if (autoResolveOnMount && !loadingMeta) {
      handleResolveStreams();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [autoResolveOnMount, loadingMeta]);

  const activeSeasonGroup = detail.seasons.find((s) => s.season === selectedSeason);
  const similarItems = similarPool
    .filter(
      (candidate) =>
        candidate.id !== detail.id &&
        candidate.genres.some((g) => detail.genres.includes(g))
    )
    .slice(0, 10);

  const verifiedStreams = resolution?.streams.filter((s) => s.verified) ?? [];
  const hasOnlyMetadataPlugins =
    resolution !== null &&
    resolution.diagnostics.length > 0 &&
    resolution.diagnostics.every((d) => d.status === 'metadata_only');

  return (
    <div className="pb-24">
      <div className="relative overflow-hidden border-b border-white/10">
        {backdropSrc ? (
          <img
            src={backdropSrc}
            alt={detail.title}
            referrerPolicy="no-referrer"
            onError={() => {
              if (!backdropTriedProxy && !isLocalOrRelativeAsset(backdropSrc)) {
                setBackdropTriedProxy(true);
                setBackdropSrc(buildProxiedImageUrl(backdropSrc));
              } else {
                setBackdropSrc(undefined);
              }
            }}
            className="absolute inset-0 h-full w-full object-cover opacity-40"
          />
        ) : (
          <img
            src="/src/assets/images/ciflix_ambient_reel_1796160680553.jpg"
            alt={detail.title}
            className="absolute inset-0 h-full w-full object-cover opacity-35"
          />
        )}
        <div className="absolute inset-0 bg-gradient-to-t from-black via-black/80 to-black/40" />

        <div className="relative mx-auto max-w-[1440px] px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
          <button
            type="button"
            onClick={onBack}
            className="mb-6 inline-flex items-center gap-2 rounded-lg border border-white/15 bg-black/70 px-3.5 py-2 text-xs font-medium text-zinc-200 hover:border-white/35"
          >
            <ArrowRight className="h-4 w-4" />
            <span>العودة</span>
          </button>

          <div className="grid grid-cols-1 gap-8 md:grid-cols-[240px_1fr] items-start">
            <div className="overflow-hidden rounded-2xl border border-white/15 bg-zinc-950 aspect-[2/3]">
              {posterSrc ? (
                <img
                  src={posterSrc}
                  alt={detail.title}
                  referrerPolicy="no-referrer"
                  onError={() => {
                    if (!posterTriedProxy && !isLocalOrRelativeAsset(posterSrc)) {
                      setPosterTriedProxy(true);
                      setPosterSrc(buildProxiedImageUrl(posterSrc));
                    } else {
                      setPosterSrc(undefined);
                    }
                  }}
                  className="h-full w-full object-cover"
                />
              ) : (
                <div className="flex h-full items-center justify-center p-6 text-center text-sm text-zinc-400">
                  {detail.title}
                </div>
              )}
            </div>

            <div className="space-y-4">
              <div className="flex flex-wrap items-center gap-2 text-xs text-zinc-300">
                <span className="text-amber-400 font-semibold">
                  {detail.type === 'series' ? 'مسلسل' : 'فيلم'}
                </span>
                {detail.year && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="tabular-nums">{detail.year}</span>
                  </>
                )}
                {detail.runtime && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span>{detail.runtime}</span>
                  </>
                )}
                {typeof detail.rating === 'number' && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="text-amber-400 tabular-nums">★ {detail.rating.toFixed(1)}</span>
                  </>
                )}
              </div>

              <h1 className="font-display text-3xl font-extrabold text-white sm:text-4xl">
                {detail.title}
              </h1>

              {detail.genres.length > 0 && (
                <p className="text-xs text-zinc-400">
                  {detail.genres.join(' · ')}
                </p>
              )}

              <p className="max-w-3xl text-sm leading-relaxed text-zinc-200 sm:text-base">
                {detail.description || 'لا يتوفر ملخص نصي لهذا العمل.'}
              </p>

              {(detail.director || (detail.cast && detail.cast.length > 0)) && (
                <div className="space-y-1 text-xs text-zinc-400">
                  {detail.director && (
                    <p>
                      <strong className="text-zinc-200">الإخراج:</strong> {detail.director}
                    </p>
                  )}
                  {detail.cast && detail.cast.length > 0 && (
                    <p>
                      <strong className="text-zinc-200">التمثيل:</strong>{' '}
                      {detail.cast.slice(0, 8).join('، ')}
                    </p>
                  )}
                </div>
              )}

              <div className="flex flex-wrap items-center gap-3 pt-3">
                <button
                  type="button"
                  onClick={() => handleResolveStreams()}
                  disabled={resolving}
                  className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-6 py-3 text-sm font-bold text-black transition-colors hover:bg-amber-400 disabled:opacity-60 whitespace-nowrap"
                >
                  {resolving ? (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  ) : (
                    <Play className="h-4 w-4 fill-current" />
                  )}
                  <span>
                    {resolving
                      ? 'جاري جلب مصادر التشغيل...'
                      : detail.type === 'series' && selectedEpisode
                      ? `مشاهدة ${selectedEpisode.title}`
                      : 'مشاهدة الآن'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => onToggleFavorite(detail)}
                  className={`inline-flex items-center gap-2 rounded-xl border px-4 py-3 text-sm font-medium transition-colors whitespace-nowrap ${
                    isFavorite
                      ? 'border-amber-400 bg-amber-500/20 text-amber-300'
                      : 'border-white/15 bg-black/60 text-zinc-200 hover:border-white/35'
                  }`}
                >
                  <Heart className={`h-4 w-4 ${isFavorite ? 'fill-current' : ''}`} />
                  <span>{isFavorite ? 'في المفضلة' : 'إضافة للمفضلة'}</span>
                </button>

                <button
                  type="button"
                  onClick={() => onToggleWatchLater(detail)}
                  className={`inline-flex items-center gap-2 rounded-xl border px-4 py-3 text-sm font-medium transition-colors whitespace-nowrap ${
                    isWatchLater
                      ? 'border-amber-400 bg-amber-500/20 text-amber-300'
                      : 'border-white/15 bg-black/60 text-zinc-200 hover:border-white/35'
                  }`}
                >
                  <Bookmark className={`h-4 w-4 ${isWatchLater ? 'fill-current' : ''}`} />
                  <span>{isWatchLater ? 'في المشاهدة لاحقاً' : 'المشاهدة لاحقاً'}</span>
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Playable Streams Panel — Strictly verified stream links only (never Cinemeta or plugin titles) */}
      {(resolving || resolution || resolveError) && (
        <section className="mx-auto max-w-[1440px] px-4 pt-8 sm:px-6 lg:px-8">
          <div className="rounded-2xl border border-white/10 bg-zinc-950 p-6 space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/10 pb-4">
              <h2 className="font-display text-lg font-bold text-white">
                مصادر المشاهدة المتاحة
              </h2>
              {resolution && verifiedStreams.length > 0 && (
                <span className="text-xs text-zinc-400 tabular-nums">
                  {verifiedStreams.length} مصدر جاهز للتشغيل
                </span>
              )}
            </div>

            {resolving && (
              <div className="flex items-center gap-3 py-4 text-sm text-zinc-300">
                <Loader2 className="h-5 w-5 animate-spin text-amber-400" />
                <span>جاري البحث عن روابط البث المتاحة في إضافاتك المفعلة...</span>
              </div>
            )}

            {resolveError && (
              <div className="rounded-xl border border-rose-500/40 bg-rose-950/30 p-4 text-sm text-rose-200">
                {resolveError}
              </div>
            )}

            {!resolving && resolution && (
              <>
                {verifiedStreams.length > 0 ? (
                  <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                    {verifiedStreams.map((stream) => (
                      <button
                        key={stream.id}
                        type="button"
                        onClick={() => onStartPlayback(detail, stream, selectedEpisode)}
                        className="flex items-center justify-between gap-4 rounded-xl border border-white/15 bg-black p-4 text-right transition-colors hover:border-amber-400"
                      >
                        <div className="min-w-0 space-y-1">
                          <div className="flex items-center gap-2">
                            <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-400" />
                            <span className="truncate text-sm font-bold text-white">
                              {stream.quality ? `${stream.quality} — ` : ''}
                              {stream.title}
                            </span>
                          </div>
                          <p className="text-xs text-zinc-400 tabular-nums">
                            {stream.pluginName} · {stream.container.toUpperCase()}
                            {stream.supportsAdaptiveBitrate ? ' · بث تكيفي' : ''}
                            {stream.subtitles?.length ? ` · ${stream.subtitles.length} ترجمة` : ''}
                          </p>
                        </div>
                        <span className="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-amber-500 px-3.5 py-2 text-xs font-bold text-black">
                          <Play className="h-3.5 w-3.5 fill-current" />
                          <span>تشغيل</span>
                        </span>
                      </button>
                    ))}
                  </div>
                ) : (
                  <div className="rounded-xl border border-amber-500/30 bg-amber-950/20 p-4 text-sm text-amber-200 space-y-1">
                    <p>لم يتم العثور على مصادر تشغيل متاحة لهذا العمل.</p>
                    {hasOnlyMetadataPlugins && (
                      <p className="text-xs text-zinc-400">
                        ملاحظة: الإضافات المفعلة حالياً مخصصة للبيانات الوصفية فقط ولا توفر روابط بث مباشر. أضف مصدراً يدعم البث من صفحة الإضافات.
                      </p>
                    )}
                  </div>
                )}
              </>
            )}
          </div>
        </section>
      )}

      {/* Series Seasons & Episodes */}
      {detail.seasons.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-10 sm:px-6 lg:px-8">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
            <h2 className="font-display flex items-center gap-2 text-xl font-bold text-white">
              <Tv className="h-5 w-5 text-amber-400" />
              <span>المواسم والحلقات</span>
            </h2>
            <div className="flex flex-wrap gap-2">
              {detail.seasons.map((s) => (
                <button
                  key={s.season}
                  type="button"
                  onClick={() => setSelectedSeason(s.season)}
                  className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-colors ${
                    selectedSeason === s.season
                      ? 'bg-amber-500 text-black'
                      : 'border border-white/15 bg-zinc-950 text-zinc-300 hover:border-white/30'
                  }`}
                >
                  {s.name}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3 md:grid-cols-2 lg:grid-cols-3">
            {activeSeasonGroup?.episodes.map((ep) => {
              const active = selectedEpisode?.id === ep.id;
              return (
                <button
                  key={ep.id}
                  type="button"
                  onClick={() => {
                    setSelectedEpisode(ep);
                    handleResolveStreams(ep);
                  }}
                  className={`flex flex-col justify-between gap-2 rounded-xl border p-4 text-right transition-colors ${
                    active
                      ? 'border-amber-400 bg-amber-500/10'
                      : 'border-white/10 bg-zinc-950 hover:border-white/30'
                  }`}
                >
                  <div className="space-y-1">
                    <div className="flex items-center justify-between text-xs text-amber-400 tabular-nums">
                      <span>الموسم {ep.season} · الحلقة {ep.episode}</span>
                      {ep.released && <span className="text-zinc-500">{ep.released}</span>}
                    </div>
                    <h3 className="text-sm font-bold text-white">{ep.title}</h3>
                    {ep.overview && (
                      <p className="line-clamp-2 text-xs text-zinc-400">{ep.overview}</p>
                    )}
                  </div>
                  <span className="inline-flex items-center gap-1 text-xs font-semibold text-amber-400">
                    <Play className="h-3 w-3 fill-current" />
                    <span>جلب مصادر الحلقة</span>
                  </span>
                </button>
              );
            })}
          </div>
        </section>
      )}

      {similarItems.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-12 sm:px-6 lg:px-8">
          <h2 className="mb-4 font-display text-xl font-bold text-white">
            أعمال مشابهة
          </h2>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {similarItems.map((sim) => (
              <MediaPosterCard
                key={`${sim.pluginId}:${sim.id}`}
                item={sim}
                onSelect={onSelectMedia}
                compact
              />
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
