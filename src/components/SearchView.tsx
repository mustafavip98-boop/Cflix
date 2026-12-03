import { Clock, Search, Trash2, X } from 'lucide-react';
import { FormEvent, useMemo, useState } from 'react';
import { MediaItem, MediaType } from '../core/types';
import { MediaPosterCard } from './MediaPosterCard';

interface SearchViewProps {
  catalogPool: MediaItem[];
  searchHistory: string[];
  onSearch: (query: string) => Promise<MediaItem[]>;
  onRecordTerm: (term: string) => void;
  onClearHistory: () => void;
  onSelectMedia: (item: MediaItem) => void;
}

export function SearchView({
  catalogPool,
  searchHistory,
  onSearch,
  onRecordTerm,
  onClearHistory,
  onSelectMedia,
}: SearchViewProps) {
  const [query, setQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState<'all' | MediaType>('all');
  const [results, setResults] = useState<MediaItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [searchedOnce, setSearchedOnce] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const suggestions = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return [];
    const titles = new Set<string>();
    for (const item of catalogPool) {
      if (item.title.toLowerCase().includes(q)) {
        titles.add(item.title);
      }
      if (titles.size >= 6) break;
    }
    return Array.from(titles);
  }, [catalogPool, query]);

  const executeSearch = async (term: string) => {
    const clean = term.trim();
    if (!clean) return;
    setQuery(clean);
    setLoading(true);
    setError(null);
    setSearchedOnce(true);
    onRecordTerm(clean);
    try {
      const found = await onSearch(clean);
      setResults(found);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'تعذر إتمام البحث.');
      setResults([]);
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    executeSearch(query);
  };

  const filteredResults = useMemo(() => {
    if (typeFilter === 'all') return results;
    return results.filter((r) => r.type === typeFilter);
  }, [results, typeFilter]);

  return (
    <div className="mx-auto max-w-[1440px] space-y-8 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      <div className="space-y-2">
        <h1 className="font-display text-2xl font-bold text-white sm:text-3xl">
          محرك البحث عبر إضافات Nuvio وJSON
        </h1>
        <p className="text-sm text-zinc-400">
          ابحث بالعربية أو الإنجليزية داخل الإضافات المفعلة مع منع التكرار والاحتفاظ بالمعرف الأصلي.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-3 sm:flex-row">
        <div className="relative flex-1">
          <label htmlFor="ciflix-search-input" className="sr-only">
            ابحث عن فيلم أو مسلسل
          </label>
          <Search className="pointer-events-none absolute right-4 top-1/2 h-5 w-5 -translate-y-1/2 text-zinc-400" />
          <input
            id="ciflix-search-input"
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="اكتب اسم الفيلم أو المسلسل بالعربية أو الإنجليزية..."
            className="w-full rounded-xl border border-white/15 bg-zinc-950 py-3.5 pr-12 pl-10 text-sm text-white placeholder:text-zinc-500 focus:border-amber-400 focus:outline-none"
          />
          {query && (
            <button
              type="button"
              onClick={() => setQuery('')}
              aria-label="مسح نص البحث"
              className="absolute left-3 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-white"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        <button
          type="submit"
          disabled={loading || !query.trim()}
          className="rounded-xl bg-amber-500 px-6 py-3.5 text-sm font-bold text-black transition-colors hover:bg-amber-400 disabled:opacity-50 whitespace-nowrap"
        >
          {loading ? 'جاري البحث...' : 'بحث'}
        </button>
      </form>

      {suggestions.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-xs text-zinc-400">اقتراحات فورية:</span>
          {suggestions.map((s) => (
            <button
              key={s}
              type="button"
              onClick={() => executeSearch(s)}
              className="rounded-lg border border-white/10 bg-zinc-900 px-3 py-1.5 text-xs text-zinc-200 hover:border-amber-400/50 hover:text-amber-300"
            >
              {s}
            </button>
          ))}
        </div>
      )}

      {searchHistory.length > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/10 pb-4">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1 text-xs text-zinc-400">
              <Clock className="h-3.5 w-3.5" />
              <span>سجل البحث:</span>
            </span>
            {searchHistory.map((term) => (
              <button
                key={term}
                type="button"
                onClick={() => executeSearch(term)}
                className="rounded-lg border border-white/10 bg-zinc-950 px-3 py-1 text-xs text-zinc-300 hover:border-white/30"
              >
                {term}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={onClearHistory}
            className="inline-flex items-center gap-1 text-xs text-zinc-500 hover:text-rose-400"
          >
            <Trash2 className="h-3.5 w-3.5" />
            <span>مسح السجل</span>
          </button>
        </div>
      )}

      {searchedOnce && (
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="inline-flex items-center gap-1 rounded-lg border border-white/10 bg-zinc-950 p-1">
            {(
              [
                ['all', 'الكل'],
                ['movie', 'أفلام'],
                ['series', 'مسلسلات'],
              ] as const
            ).map(([val, label]) => (
              <button
                key={val}
                type="button"
                onClick={() => setTypeFilter(val)}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                  typeFilter === val
                    ? 'bg-amber-500 text-black font-semibold'
                    : 'text-zinc-400 hover:text-white'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
          <span className="text-xs text-zinc-400 tabular-nums">
            {filteredResults.length} نتيجة
          </span>
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-950/30 p-4 text-sm text-rose-200">
          {error}
        </div>
      )}

      {searchedOnce && !loading && filteredResults.length === 0 && !error && (
        <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center">
          <p className="text-sm text-zinc-300">
            لم يتم العثور على نتائج مطابقة في الإضافات المفعلة حالياً.
          </p>
        </div>
      )}

      <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
        {filteredResults.map((item) => (
          <MediaPosterCard
            key={`${item.pluginId}:${item.id}`}
            item={item}
            onSelect={onSelectMedia}
            subtitle={item.pluginName}
          />
        ))}
      </div>
    </div>
  );
}
