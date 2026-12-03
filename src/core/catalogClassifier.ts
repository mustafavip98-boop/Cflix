import { HistoryEntry, HomeSections, MediaItem } from './types';

const GENRE_ALIASES: Record<string, string> = {
  action: 'أكشن',
  adventure: 'مغامرات',
  'sci-fi': 'خيال علمي',
  'science fiction': 'خيال علمي',
  scifi: 'خيال علمي',
  fantasy: 'فانتازيا',
  comedy: 'كوميديا',
  crime: 'جريمة',
  drama: 'دراما',
  horror: 'رعب',
  animation: 'أنيميشن',
  documentary: 'وثائقي',
  thriller: 'إثارة',
};

export function normalizeGenreLabel(raw: string): string {
  const trimmed = raw.trim();
  if (!trimmed) return '';
  return GENRE_ALIASES[trimmed.toLowerCase()] ?? trimmed;
}

export function buildHomeSections(
  catalogItems: MediaItem[],
  history: HistoryEntry[],
  favorites: MediaItem[] = []
): HomeSections {
  const movies = catalogItems.filter((i) => i.type === 'movie');
  const series = catalogItems.filter((i) => i.type === 'series');

  const latestMovies = [...movies].sort((a, b) => (b.year ?? 0) - (a.year ?? 0));
  const latestSeries = [...series].sort((a, b) => (b.year ?? 0) - (a.year ?? 0));

  const mostWatched = [...catalogItems].sort(
    (a, b) =>
      (b.popularity ?? 0) - (a.popularity ?? 0) ||
      (b.rating ?? 0) - (a.rating ?? 0)
  );

  const featured =
    mostWatched.find((i) => Boolean(i.backdrop || i.landscape || i.poster)) ??
    catalogItems[0] ??
    null;

  // Dynamic categories extracted strictly from real plugin genre metadata
  const categoryMap = new Map<string, MediaItem[]>();
  for (const item of catalogItems) {
    for (const genre of item.genres) {
      const clean = normalizeGenreLabel(genre);
      if (!clean) continue;
      const list = categoryMap.get(clean) ?? [];
      if (!list.some((existing) => existing.id === item.id)) {
        list.push(item);
      }
      categoryMap.set(clean, list);
    }
  }

  const categories = Array.from(categoryMap.entries())
    .sort((a, b) => b[1].length - a[1].length)
    .slice(0, 8)
    .map(([name, items]) => ({ name, items: items.slice(0, 18) }));

  // Personalized recommendations from watched + favorited genres (never fake items)
  const affinityGenres = new Set<string>();
  const watchedIds = new Set<string>();
  for (const h of history) {
    watchedIds.add(h.item.id);
    for (const g of h.item.genres) {
      const norm = normalizeGenreLabel(g);
      if (norm) affinityGenres.add(norm);
    }
  }
  for (const f of favorites) {
    for (const g of f.genres) {
      const norm = normalizeGenreLabel(g);
      if (norm) affinityGenres.add(norm);
    }
  }

  const recommended = [...catalogItems]
    .filter((it) => !watchedIds.has(it.id))
    .sort((a, b) => {
      const aMatch = a.genres.some((g) => affinityGenres.has(normalizeGenreLabel(g))) ? 1 : 0;
      const bMatch = b.genres.some((g) => affinityGenres.has(normalizeGenreLabel(g))) ? 1 : 0;
      if (aMatch !== bMatch) return bMatch - aMatch;
      return (b.rating ?? 0) - (a.rating ?? 0);
    })
    .slice(0, 18);

  return {
    featured,
    continueWatching: history.slice(0, 12),
    latestMovies: latestMovies.slice(0, 18),
    latestSeries: latestSeries.slice(0, 18),
    mostWatched: mostWatched.slice(0, 18),
    categories,
    recommended,
    allMovies: movies,
    allSeries: series,
  };
}
