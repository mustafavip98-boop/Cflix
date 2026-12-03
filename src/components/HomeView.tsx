import { ChevronLeft, Info, Play, Plus } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { HistoryEntry, HomeSections, MediaItem } from '../core/types';
import { buildProxiedImageUrl, isLocalOrRelativeAsset } from '../engines/imageCache';
import { MediaPosterCard } from './MediaPosterCard';

interface HomeViewProps {
  sections: HomeSections | null;
  loading: boolean;
  loadingMore?: boolean;
  hasMoreCatalogs?: boolean;
  error: string | null;
  onLoadMore?: () => void;
  onSelectMedia: (item: MediaItem) => void;
  onPlayMedia: (item: MediaItem) => void;
  onOpenPlugins: () => void;
}

export function HomeView({
  sections,
  loading,
  loadingMore = false,
  hasMoreCatalogs = false,
  error,
  onLoadMore,
  onSelectMedia,
  onPlayMedia,
  onOpenPlugins,
}: HomeViewProps) {
  const rawBackdrop =
    sections?.featured?.backdrop ||
    sections?.featured?.landscape ||
    sections?.featured?.poster;

  const [heroSrc, setHeroSrc] = useState<string | undefined>(rawBackdrop);
  const [heroTriedProxy, setHeroTriedProxy] = useState(false);
  const [heroImgError, setHeroImgError] = useState(false);
  const [selectedCategory, setSelectedCategory] = useState<string>('');

  useEffect(() => {
    setHeroSrc(rawBackdrop);
    setHeroTriedProxy(false);
    setHeroImgError(false);
  }, [rawBackdrop]);

  useEffect(() => {
    if (sections && sections.categories.length > 0 && !selectedCategory) {
      setSelectedCategory(sections.categories[0].name);
    }
  }, [sections, selectedCategory]);

  const hasAnyContent = Boolean(
    sections &&
      (sections.featured ||
        sections.latestMovies.length > 0 ||
        sections.latestSeries.length > 0)
  );

  const activeCategoryItems = useMemo(() => {
    if (!sections || sections.categories.length === 0) return [];
    const found =
      sections.categories.find((c) => c.name === selectedCategory) ??
      sections.categories[0];
    return found?.items ?? [];
  }, [sections, selectedCategory]);

  const handleHeroImgError = () => {
    if (heroSrc && !heroTriedProxy && !isLocalOrRelativeAsset(heroSrc)) {
      setHeroTriedProxy(true);
      setHeroSrc(buildProxiedImageUrl(heroSrc));
      return;
    }
    setHeroImgError(true);
  };

  return (
    <div className="pb-24">
      {/* Clean Empty State — Zero fake media & zero technical test clutter */}
      {!loading && !hasAnyContent && (
        <section className="relative overflow-hidden border-b border-white/10">
          <img
            src="/src/assets/images/ciflix_theater_backdrop_1796160680235.jpg"
            alt="CifliX السينمائي"
            className="absolute inset-0 h-full w-full object-cover opacity-55"
          />
          <div className="absolute inset-0 bg-gradient-to-t from-black via-black/75 to-black/50" />

          <div className="relative mx-auto max-w-[1440px] px-4 py-24 sm:px-6 lg:px-8 lg:py-32">
            <div className="max-w-2xl space-y-6">
              <p className="text-xs font-semibold tracking-wider text-amber-400">
                CifliX · تجربة سينمائية مستقلة
              </p>
              <h1
                className="font-display text-3xl font-extrabold leading-tight text-white sm:text-5xl"
                style={{ textWrap: 'balance' }}
              >
                مكتبتك السينمائية تبدأ من مصادرك
              </h1>
              <p className="text-base leading-relaxed text-zinc-300">
                أضف رابط مصدرك المفضل من صفحة الإضافات لتظهر الأفلام والمسلسلات والتصنيفات تلقائياً في هذه الصفحة.
              </p>

              {error && (
                <div className="rounded-xl border border-rose-500/40 bg-rose-950/40 px-4 py-3 text-sm text-rose-200">
                  {error}
                </div>
              )}

              <div className="pt-2">
                <button
                  type="button"
                  onClick={onOpenPlugins}
                  className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-6 py-3.5 text-sm font-bold text-black transition-colors hover:bg-amber-400 whitespace-nowrap"
                >
                  <Plus className="h-4 w-4" />
                  <span>إضافة مصدر</span>
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Loading Skeleton */}
      {loading && !hasAnyContent && (
        <div className="mx-auto max-w-[1440px] space-y-8 px-4 py-12 sm:px-6 lg:px-8">
          <div className="h-80 w-full animate-pulse rounded-2xl bg-zinc-900" />
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 lg:grid-cols-6">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="aspect-[2/3] animate-pulse rounded-xl bg-zinc-900" />
            ))}
          </div>
        </div>
      )}

      {/* Large Featured Cinema Hero */}
      {sections?.featured && (
        <section className="relative overflow-hidden border-b border-white/10">
          {heroSrc && !heroImgError ? (
            <img
              src={heroSrc}
              alt={sections.featured.title}
              referrerPolicy="no-referrer"
              onError={handleHeroImgError}
              className="absolute inset-0 h-full w-full object-cover object-center opacity-60"
            />
          ) : (
            <img
              src="/src/assets/images/ciflix_ambient_reel_1796160680553.jpg"
              alt={sections.featured.title}
              className="absolute inset-0 h-full w-full object-cover opacity-50"
            />
          )}
          <div className="absolute inset-0 bg-gradient-to-t from-black via-black/65 to-black/30" />
          <div className="absolute inset-0 bg-gradient-to-l from-black/90 via-black/45 to-transparent" />

          <div className="relative mx-auto max-w-[1440px] px-4 py-16 sm:px-6 lg:px-8 lg:py-24">
            <div className="max-w-2xl space-y-4">
              <div className="flex flex-wrap items-center gap-2 text-xs font-medium text-amber-400">
                <span>اختيار CifliX</span>
                {sections.featured.year && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="text-zinc-300 tabular-nums">{sections.featured.year}</span>
                  </>
                )}
                {typeof sections.featured.rating === 'number' && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="tabular-nums">★ {sections.featured.rating.toFixed(1)}</span>
                  </>
                )}
              </div>

              <h1
                className="font-display text-3xl font-extrabold text-white sm:text-5xl"
                style={{ textWrap: 'balance' }}
              >
                {sections.featured.title}
              </h1>

              {sections.featured.description && (
                <p className="line-clamp-3 text-sm leading-relaxed text-zinc-200 sm:text-base">
                  {sections.featured.description}
                </p>
              )}

              {sections.featured.genres.length > 0 && (
                <p className="text-xs text-zinc-400">
                  {sections.featured.genres.slice(0, 4).join(' · ')}
                </p>
              )}

              <div className="flex flex-wrap items-center gap-3 pt-3">
                <button
                  type="button"
                  onClick={() => onPlayMedia(sections.featured!)}
                  className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-6 py-3 text-sm font-bold text-black transition-colors hover:bg-amber-400 whitespace-nowrap"
                >
                  <Play className="h-4 w-4 fill-current" />
                  <span>مشاهدة الآن</span>
                </button>
                <button
                  type="button"
                  onClick={() => onSelectMedia(sections.featured!)}
                  className="inline-flex items-center gap-2 rounded-xl border border-white/20 bg-black/70 px-5 py-3 text-sm font-semibold text-white transition-colors hover:border-white/40 whitespace-nowrap"
                >
                  <Info className="h-4 w-4" />
                  <span>تفاصيل العمل</span>
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* 1. متابعة المشاهدة */}
      {sections && sections.continueWatching.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-10 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-display text-xl font-bold text-white">متابعة المشاهدة</h2>
            <span className="text-xs text-zinc-400 tabular-nums">
              {sections.continueWatching.length}
            </span>
          </div>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {sections.continueWatching.map((entry: HistoryEntry) => {
              const pct =
                entry.durationSeconds > 0
                  ? Math.round((entry.positionSeconds / entry.durationSeconds) * 100)
                  : 10;
              return (
                <MediaPosterCard
                  key={`${entry.item.id}:${entry.episodeId ?? 'movie'}`}
                  item={entry.item}
                  variant="landscape"
                  progressPercent={pct}
                  subtitle={entry.episodeTitle}
                  onSelect={onSelectMedia}
                />
              );
            })}
          </div>
        </section>
      )}

      {/* 2. أحدث الأفلام */}
      {sections && sections.latestMovies.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-9 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between gap-3">
            <h2 className="font-display text-xl font-bold text-zinc-100">أحدث الأفلام</h2>
            <div className="flex items-center gap-3">
              {hasMoreCatalogs && onLoadMore && (
                <button
                  type="button"
                  onClick={onLoadMore}
                  disabled={loadingMore}
                  className="text-xs font-semibold text-amber-400 hover:text-amber-300 disabled:opacity-50 whitespace-nowrap"
                >
                  {loadingMore ? 'جاري التحميل...' : 'عرض المزيد'}
                </button>
              )}
              <span className="inline-flex items-center gap-1 text-xs text-zinc-400 tabular-nums">
                <span>{sections.latestMovies.length}</span>
                <ChevronLeft className="h-3.5 w-3.5" />
              </span>
            </div>
          </div>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {sections.latestMovies.map((item) => (
              <MediaPosterCard
                key={`lm:${item.pluginId}:${item.id}`}
                item={item}
                onSelect={onSelectMedia}
              />
            ))}
          </div>
        </section>
      )}

      {/* 3. أحدث المسلسلات */}
      {sections && sections.latestSeries.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-9 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-display text-xl font-bold text-zinc-100">أحدث المسلسلات</h2>
            <span className="inline-flex items-center gap-1 text-xs text-zinc-400 tabular-nums">
              <span>{sections.latestSeries.length}</span>
              <ChevronLeft className="h-3.5 w-3.5" />
            </span>
          </div>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {sections.latestSeries.map((item) => (
              <MediaPosterCard
                key={`ls:${item.pluginId}:${item.id}`}
                item={item}
                onSelect={onSelectMedia}
              />
            ))}
          </div>
        </section>
      )}

      {/* 4. الأكثر مشاهدة */}
      {sections && sections.mostWatched.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-9 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-display text-xl font-bold text-zinc-100">الأكثر مشاهدة</h2>
            <span className="inline-flex items-center gap-1 text-xs text-zinc-400 tabular-nums">
              <span>{sections.mostWatched.length}</span>
              <ChevronLeft className="h-3.5 w-3.5" />
            </span>
          </div>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {sections.mostWatched.map((item) => (
              <MediaPosterCard
                key={`mw:${item.pluginId}:${item.id}`}
                item={item}
                onSelect={onSelectMedia}
              />
            ))}
          </div>
        </section>
      )}

      {/* 5. التصنيفات */}
      {sections && sections.categories.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-9 sm:px-6 lg:px-8">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <h2 className="font-display text-xl font-bold text-white">التصنيفات</h2>
            <div className="flex flex-wrap gap-1.5">
              {sections.categories.map((cat) => {
                const active = (selectedCategory || sections.categories[0].name) === cat.name;
                return (
                  <button
                    key={cat.name}
                    type="button"
                    onClick={() => setSelectedCategory(cat.name)}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap ${
                      active
                        ? 'bg-amber-500 text-black'
                        : 'border border-white/15 bg-zinc-950 text-zinc-300 hover:border-white/30'
                    }`}
                  >
                    {cat.name}
                  </button>
                );
              })}
            </div>
          </div>

          {activeCategoryItems.length > 0 && (
            <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
              {activeCategoryItems.map((item) => (
                <MediaPosterCard
                  key={`cat:${selectedCategory}:${item.pluginId}:${item.id}`}
                  item={item}
                  onSelect={onSelectMedia}
                />
              ))}
            </div>
          )}
        </section>
      )}

      {/* 6. ترشيحات لك */}
      {sections && sections.recommended.length > 0 && (
        <section className="mx-auto max-w-[1440px] px-4 pt-9 sm:px-6 lg:px-8">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-display text-xl font-bold text-zinc-100">ترشيحات لك</h2>
            <span className="inline-flex items-center gap-1 text-xs text-zinc-400 tabular-nums">
              <span>{sections.recommended.length}</span>
              <ChevronLeft className="h-3.5 w-3.5" />
            </span>
          </div>
          <div className="cinema-rail flex gap-4 overflow-x-auto pb-4">
            {sections.recommended.map((item) => (
              <MediaPosterCard
                key={`rec:${item.pluginId}:${item.id}`}
                item={item}
                onSelect={onSelectMedia}
              />
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
