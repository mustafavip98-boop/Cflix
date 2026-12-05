import {
  ChevronLeft,
  Compass,
  Film,
  Flame,
  Info,
  Play,
  PlayCircle,
  Plus,
  Sparkles,
  Tv,
  X,
} from 'lucide-react';
import { ReactNode, useEffect, useMemo, useState } from 'react';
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

type HomeQuickFilter = 'all' | 'movies' | 'series' | 'anime';

const QUICK_FILTERS: Array<{ id: HomeQuickFilter; label: string }> = [
  { id: 'all', label: 'الكل' },
  { id: 'movies', label: 'أفلام' },
  { id: 'series', label: 'مسلسلات' },
  { id: 'anime', label: 'أنمي' },
];

function isAnimeItem(item: MediaItem): boolean {
  const hay = `${item.catalogTag ?? ''} ${item.genres.join(' ')}`.toLowerCase();
  return (
    hay.includes('أنمي') ||
    hay.includes('انمي') ||
    hay.includes('anime') ||
    hay.includes('أنيماشن')
  );
}

interface SectionHeaderProps {
  title: string;
  count: number;
  accentTag?: string;
  icon: ReactNode;
  onSeeAll?: () => void;
  extraAction?: ReactNode;
}

function EditorialSectionHeader({
  title,
  count,
  accentTag,
  icon,
  onSeeAll,
  extraAction,
}: SectionHeaderProps) {
  const metaLabel = [count > 0 ? `${count} عمل` : null, accentTag]
    .filter(Boolean)
    .join(' · ');

  return (
    <div className="mb-4 flex items-center justify-between gap-2.5">
      <div className="flex min-w-0 items-center gap-2.5 sm:gap-3">
        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] border border-amber-400/30 bg-[#14110A] text-[#F6C453] sm:h-9 sm:w-9 sm:rounded-[11px]">
          {icon}
        </div>
        <div className="min-w-0 space-y-1">
          <h2 className="truncate font-display text-[16px] font-extrabold tracking-tight text-[#F6F6FA] sm:text-xl">
            {title}
          </h2>
          <div className="flex items-center gap-2">
            <span
              aria-hidden="true"
              className="h-0.5 w-6 shrink-0 rounded-full bg-gradient-to-l from-[#F6C453] via-amber-500/60 to-transparent"
            />
            {metaLabel && (
              <span className="truncate text-[11px] font-medium text-zinc-400 tabular-nums sm:text-[11.5px]">
                {metaLabel}
              </span>
            )}
          </div>
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-2">
        {extraAction}
        {onSeeAll && (
          <button
            type="button"
            onClick={onSeeAll}
            className="inline-flex min-h-[36px] items-center gap-1 rounded-xl border border-white/10 bg-[#121218] px-2.5 py-1.5 text-[11.5px] font-semibold text-zinc-100 transition-colors hover:border-amber-400/40 hover:text-[#F6C453] whitespace-nowrap sm:px-3 sm:text-xs"
          >
            <span>عرض الكل</span>
            <ChevronLeft className="h-3.5 w-3.5 text-[#F6C453] sm:h-4 sm:w-4" />
          </button>
        )}
      </div>
    </div>
  );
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
  const [quickFilter, setQuickFilter] = useState<HomeQuickFilter>('all');
  const [selectedGenre, setSelectedGenre] = useState<string>('');
  const [expandedSection, setExpandedSection] = useState<{
    title: string;
    items: MediaItem[];
  } | null>(null);

  useEffect(() => {
    setHeroSrc(rawBackdrop);
    setHeroTriedProxy(false);
    setHeroImgError(false);
  }, [rawBackdrop]);

  useEffect(() => {
    if (sections && sections.categories.length > 0 && !selectedGenre) {
      setSelectedGenre(sections.categories[0].name);
    }
  }, [sections, selectedGenre]);

  const hasAnyContent = Boolean(
    sections &&
      (sections.featured ||
        sections.latestMovies.length > 0 ||
        sections.latestSeries.length > 0)
  );

  const filterPredicate = useMemo(() => {
    return (item: MediaItem) => {
      if (quickFilter === 'movies') return item.type === 'movie' && !isAnimeItem(item);
      if (quickFilter === 'series') return item.type === 'series' && !isAnimeItem(item);
      if (quickFilter === 'anime') return isAnimeItem(item);
      return true;
    };
  }, [quickFilter]);

  const organizedRails = useMemo(() => {
    if (!sections) {
      return {
        mostWatched: [] as MediaItem[],
        latestMovies: [] as MediaItem[],
        latestSeries: [] as MediaItem[],
        animeItems: [] as MediaItem[],
        recommended: [] as MediaItem[],
        activeGenreItems: [] as MediaItem[],
      };
    }

    const usedIds = new Set<string>();
    const takeFresh = (pool: MediaItem[], limit = 18) => {
      const filtered = pool.filter(filterPredicate);
      const fresh = filtered.filter((it) => !usedIds.has(`${it.pluginId}:${it.id}`));
      const picked = (fresh.length >= 4 ? fresh : filtered).slice(0, limit);
      for (const it of picked) usedIds.add(`${it.pluginId}:${it.id}`);
      return picked;
    };

    const mostWatched = takeFresh(sections.mostWatched);
    const latestMovies =
      quickFilter === 'all' || quickFilter === 'movies'
        ? takeFresh(sections.allMovies)
        : [];
    const latestSeries =
      quickFilter === 'all' || quickFilter === 'series'
        ? takeFresh(sections.allSeries)
        : [];

    const combinedPool = [
      ...sections.mostWatched,
      ...sections.allMovies,
      ...sections.allSeries,
    ].filter(
      (item, idx, arr) =>
        arr.findIndex((x) => x.pluginId === item.pluginId && x.id === item.id) === idx
    );

    const animeItems =
      quickFilter === 'all' || quickFilter === 'anime'
        ? takeFresh(combinedPool.filter(isAnimeItem))
        : [];

    const recommended = takeFresh(sections.recommended);

    const currentCat =
      sections.categories.find((c) => c.name === selectedGenre) ??
      sections.categories[0];
    const activeGenreItems = (currentCat?.items ?? []).filter(filterPredicate);

    return {
      mostWatched,
      latestMovies,
      latestSeries,
      animeItems,
      recommended,
      activeGenreItems,
    };
  }, [sections, quickFilter, selectedGenre, filterPredicate]);

  const activeFilterIndex = QUICK_FILTERS.findIndex((f) => f.id === quickFilter);

  const handleHeroImgError = () => {
    if (heroSrc && !heroTriedProxy && !isLocalOrRelativeAsset(heroSrc)) {
      setHeroTriedProxy(true);
      setHeroSrc(buildProxiedImageUrl(heroSrc));
      return;
    }
    setHeroImgError(true);
  };

  return (
    <div className="bg-black pb-28 md:pb-14">
      {/* Empty State */}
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
                  className="inline-flex items-center gap-2 rounded-full bg-gradient-to-l from-[#F6C453] via-amber-400 to-amber-500 px-6 py-3.5 text-sm font-extrabold text-black transition-transform active:scale-95 hover:brightness-105 whitespace-nowrap"
                >
                  <Plus className="h-4 w-4" />
                  <span>إضافة مصدر</span>
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Loading Skeleton matching redesigned layout */}
      {loading && !hasAnyContent && (
        <div className="mx-auto max-w-[1440px] space-y-8 px-4 py-10 sm:px-6 lg:px-8">
          <div className="h-[340px] w-full animate-pulse rounded-2xl bg-[#0D0D12]" />
          <div className="h-12 w-full max-w-xl animate-pulse rounded-[18px] bg-[#0D0D12]" />
          <div className="flex gap-3 overflow-hidden">
            {Array.from({ length: 6 }).map((_, i) => (
              <div
                key={i}
                className="w-[132px] shrink-0 aspect-[2/3] animate-pulse rounded-2xl bg-[#121218]"
              />
            ))}
          </div>
        </div>
      )}

      {/* Approved Cinematic Hero Banner */}
      {sections?.featured && (
        <section className="relative overflow-hidden">
          {heroSrc && !heroImgError ? (
            <img
              src={heroSrc}
              alt={sections.featured.title}
              referrerPolicy="no-referrer"
              onError={handleHeroImgError}
              className="absolute inset-0 h-full w-full object-cover object-center opacity-70"
            />
          ) : (
            <img
              src="/src/assets/images/ciflix_ambient_reel_1796160680553.jpg"
              alt={sections.featured.title}
              className="absolute inset-0 h-full w-full object-cover opacity-55"
            />
          )}
          <div className="absolute inset-0 bg-gradient-to-t from-black via-black/60 to-black/35" />
          <div className="absolute inset-0 bg-gradient-to-l from-black/85 via-black/40 to-transparent" />

          <div className="relative mx-auto max-w-[1440px] px-4 pt-16 pb-10 sm:px-6 lg:px-8 lg:pt-24 lg:pb-12">
            <div className="max-w-2xl space-y-3.5">
              <div className="flex flex-wrap items-center gap-2 text-xs font-bold text-[#F6C453]">
                <span>{sections.featured.type === 'series' ? 'مسلسل' : 'فيلم'}</span>
                {sections.featured.year && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="tabular-nums">{sections.featured.year}</span>
                  </>
                )}
                {typeof sections.featured.rating === 'number' &&
                  sections.featured.rating > 0 && (
                    <>
                      <span aria-hidden="true">·</span>
                      <span className="tabular-nums">
                        ★ {sections.featured.rating.toFixed(1)}
                      </span>
                    </>
                  )}
                {sections.featured.genres.slice(0, 2).map((g) => (
                  <span key={g} className="inline-flex items-center gap-2">
                    <span aria-hidden="true">·</span>
                    <span>{g}</span>
                  </span>
                ))}
              </div>

              <h1
                className="font-display text-3xl font-black text-white sm:text-5xl"
                style={{ textWrap: 'balance' }}
              >
                {sections.featured.title}
              </h1>

              {sections.featured.description && (
                <p className="line-clamp-2 text-sm leading-relaxed text-zinc-200/85 sm:text-base">
                  {sections.featured.description}
                </p>
              )}

              <div className="flex flex-wrap items-center gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => onPlayMedia(sections.featured!)}
                  className="inline-flex items-center gap-2 rounded-full bg-gradient-to-l from-[#D9931E] via-[#E5A93C] to-[#F6C453] px-6 py-3 text-sm font-extrabold text-black shadow-lg transition-transform active:scale-95 hover:brightness-105 whitespace-nowrap"
                >
                  <Play className="h-4 w-4 fill-current" />
                  <span>مشاهدة الآن</span>
                </button>
                <button
                  type="button"
                  onClick={() => onSelectMedia(sections.featured!)}
                  className="inline-flex h-11 w-11 items-center justify-center rounded-full border border-white/30 bg-black/60 text-white transition-colors hover:border-[#F6C453] hover:text-[#F6C453]"
                  aria-label="تفاصيل العمل"
                  title="تفاصيل العمل"
                >
                  <Info className="h-5 w-5" />
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Redesigned Below-Hero Content Area */}
      {hasAnyContent && sections && (
        <div className="mx-auto max-w-[1440px] space-y-8 px-4 pt-3 sm:px-6 lg:px-8">
          {/* Segmented Navigation Category Bar (NO refresh button or source count clutter) */}
          <div className="max-w-xl">
            <div
              role="tablist"
              aria-label="تصنيف المحتوى"
              className="relative rounded-[18px] border border-white/10 bg-[#0D0D12] p-1"
            >
              <div className="relative grid grid-cols-4 items-center">
                {/* Smooth animated golden active capsule */}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute top-0 bottom-0 w-1/4 rounded-[14px] bg-gradient-to-l from-[#D99A26] via-[#E5A93C] to-[#F6C453] shadow-sm transition-all duration-200 ease-[cubic-bezier(0.22,1,0.36,1)]"
                  style={{ insetInlineStart: `${Math.max(0, activeFilterIndex) * 25}%` }}
                />

                {QUICK_FILTERS.map((tab) => {
                  const active = quickFilter === tab.id;
                  return (
                    <button
                      key={tab.id}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      onClick={() => setQuickFilter(tab.id)}
                      className={`relative z-10 h-10 rounded-[14px] text-[13px] transition-colors duration-150 whitespace-nowrap ${
                        active
                          ? 'font-extrabold text-[#100B00]'
                          : 'font-semibold text-[#B4BAC7] hover:text-white'
                      }`}
                    >
                      {tab.label}
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          {/* 1. Continue Watching */}
          {sections.continueWatching.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="متابعة المشاهدة"
                count={sections.continueWatching.length}
                accentTag="استئناف"
                icon={<PlayCircle className="h-[19px] w-[19px]" />}
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'متابعة المشاهدة',
                    items: sections.continueWatching.map((h) => h.item),
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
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

          {/* 2. Most Watched & Top Rated */}
          {organizedRails.mostWatched.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="الأكثر مشاهدة والأعلى تقييماً"
                count={sections.mostWatched.length}
                accentTag="مختارات القمة"
                icon={<Flame className="h-[19px] w-[19px]" />}
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'الأكثر مشاهدة والأعلى تقييماً',
                    items: sections.mostWatched.filter(filterPredicate),
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                {organizedRails.mostWatched.map((item) => (
                  <MediaPosterCard
                    key={`mw:${item.pluginId}:${item.id}`}
                    item={item}
                    onSelect={onSelectMedia}
                  />
                ))}
              </div>
            </section>
          )}

          {/* 3. Latest Movies */}
          {organizedRails.latestMovies.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="أحدث الأفلام"
                count={sections.allMovies.length}
                accentTag="سينما"
                icon={<Film className="h-[19px] w-[19px]" />}
                extraAction={
                  hasMoreCatalogs && onLoadMore ? (
                    <button
                      type="button"
                      onClick={onLoadMore}
                      disabled={loadingMore}
                      className="text-xs font-semibold text-[#F6C453] hover:text-amber-300 disabled:opacity-50 whitespace-nowrap"
                    >
                      {loadingMore ? 'جاري التحميل...' : 'المزيد'}
                    </button>
                  ) : null
                }
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'أحدث الأفلام',
                    items: sections.allMovies,
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                {organizedRails.latestMovies.map((item) => (
                  <MediaPosterCard
                    key={`lm:${item.pluginId}:${item.id}`}
                    item={item}
                    onSelect={onSelectMedia}
                  />
                ))}
              </div>
            </section>
          )}

          {/* 4. Latest Series */}
          {organizedRails.latestSeries.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="أحدث المسلسلات"
                count={sections.allSeries.length}
                accentTag="مواسم وحلقات"
                icon={<Tv className="h-[19px] w-[19px]" />}
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'أحدث المسلسلات',
                    items: sections.allSeries,
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                {organizedRails.latestSeries.map((item) => (
                  <MediaPosterCard
                    key={`ls:${item.pluginId}:${item.id}`}
                    item={item}
                    onSelect={onSelectMedia}
                  />
                ))}
              </div>
            </section>
          )}

          {/* 5. Anime */}
          {organizedRails.animeItems.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="الأنمي"
                count={organizedRails.animeItems.length}
                accentTag="أنمي"
                icon={<Sparkles className="h-[19px] w-[19px]" />}
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'الأنمي',
                    items: organizedRails.animeItems,
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                {organizedRails.animeItems.map((item) => (
                  <MediaPosterCard
                    key={`an:${item.pluginId}:${item.id}`}
                    item={item}
                    onSelect={onSelectMedia}
                  />
                ))}
              </div>
            </section>
          )}

          {/* Empty filtered state when e.g. Anime filter has 0 matches */}
          {quickFilter === 'anime' && organizedRails.animeItems.length === 0 && (
            <div className="rounded-2xl border border-white/10 bg-[#0D0D12] p-6 text-center">
              <p className="text-sm font-semibold text-zinc-200">
                لا توجد عناوين أنمي مصنفة في المصادر المفعّلة حالياً.
              </p>
              <button
                type="button"
                onClick={() => setQuickFilter('all')}
                className="mt-3 inline-flex items-center rounded-xl border border-amber-400/40 bg-[#14110A] px-4 py-2 text-xs font-bold text-[#F6C453] hover:brightness-110"
              >
                العودة إلى الكل
              </button>
            </div>
          )}

          {/* 6. Explore by Genre */}
          {sections.categories.length > 0 && (
            <section>
              <div className="mb-3 flex items-center gap-2 text-xs font-semibold text-zinc-400">
                <Compass className="h-4 w-4 text-[#F6C453]" />
                <span>تصفح حسب التصنيف</span>
              </div>
              <div className="cinema-rail mb-4 flex gap-2 overflow-x-auto pb-1">
                {sections.categories.map((cat) => {
                  const active =
                    (selectedGenre || sections.categories[0].name) === cat.name;
                  return (
                    <button
                      key={cat.name}
                      type="button"
                      onClick={() => setSelectedGenre(cat.name)}
                      className={`shrink-0 rounded-[11px] border px-3.5 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap ${
                        active
                          ? 'border-[#F6C453] bg-amber-400 font-bold text-black'
                          : 'border-white/10 bg-[#101016] text-zinc-400 hover:border-white/25 hover:text-zinc-200'
                      }`}
                    >
                      {cat.name}
                    </button>
                  );
                })}
              </div>

              {organizedRails.activeGenreItems.length > 0 && (
                <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                  {organizedRails.activeGenreItems.map((item) => (
                    <MediaPosterCard
                      key={`cat:${selectedGenre}:${item.pluginId}:${item.id}`}
                      item={item}
                      onSelect={onSelectMedia}
                    />
                  ))}
                </div>
              )}
            </section>
          )}

          {/* 7. Recommended Picks */}
          {organizedRails.recommended.length > 0 && (
            <section>
              <EditorialSectionHeader
                title="المقترحات والمختارات"
                count={organizedRails.recommended.length}
                accentTag="لذوقك"
                icon={<Sparkles className="h-[19px] w-[19px]" />}
                onSeeAll={() =>
                  setExpandedSection({
                    title: 'المقترحات والمختارات',
                    items: sections.recommended.filter(filterPredicate),
                  })
                }
              />
              <div className="cinema-rail flex gap-3.5 overflow-x-auto pb-3">
                {organizedRails.recommended.map((item) => (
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
      )}

      {/* Full Section Grid Modal ("عرض الكل") */}
      {expandedSection && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={expandedSection.title}
          className="fixed inset-0 z-50 flex flex-col bg-black/95 backdrop-blur-md"
        >
          <div className="mx-auto flex w-full max-w-[1440px] items-center justify-between border-b border-white/10 px-4 py-4 sm:px-6 lg:px-8">
            <div className="flex items-center gap-3">
              <h2 className="font-display text-lg font-extrabold text-white sm:text-xl">
                {expandedSection.title}
              </h2>
              <span className="text-xs font-medium text-zinc-400 tabular-nums">
                {expandedSection.items.length} عمل
              </span>
            </div>
            <button
              type="button"
              onClick={() => setExpandedSection(null)}
              aria-label="إغلاق"
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-white/10 bg-[#121218] text-zinc-200 hover:border-amber-400/50 hover:text-amber-300"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
          <div className="mx-auto w-full max-w-[1440px] flex-1 overflow-y-auto px-4 py-6 sm:px-6 lg:px-8">
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
              {expandedSection.items.map((item) => (
                <MediaPosterCard
                  key={`modal:${item.pluginId}:${item.id}`}
                  item={item}
                  fullWidth
                  onSelect={(selected) => {
                    setExpandedSection(null);
                    onSelectMedia(selected);
                  }}
                />
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
