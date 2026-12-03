import { useCallback, useEffect, useState } from 'react';
import { HistoryEntry, MediaItem } from '../core/types';

const FAVORITES_KEY = 'ciflix.library.favorites.v1';
const WATCH_LATER_KEY = 'ciflix.library.watchLater.v1';
const HISTORY_KEY = 'ciflix.library.history.v1';
const SEARCH_HISTORY_KEY = 'ciflix.search.history.v1';

function readStorage<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

export function useLibraryStore() {
  const [favorites, setFavorites] = useState<MediaItem[]>(() =>
    readStorage<MediaItem[]>(FAVORITES_KEY, [])
  );
  const [watchLater, setWatchLater] = useState<MediaItem[]>(() =>
    readStorage<MediaItem[]>(WATCH_LATER_KEY, [])
  );
  const [history, setHistory] = useState<HistoryEntry[]>(() =>
    readStorage<HistoryEntry[]>(HISTORY_KEY, [])
  );
  const [searchHistory, setSearchHistory] = useState<string[]>(() =>
    readStorage<string[]>(SEARCH_HISTORY_KEY, [])
  );

  useEffect(() => {
    try {
      window.localStorage.setItem(FAVORITES_KEY, JSON.stringify(favorites));
    } catch {
      // ignore storage quota
    }
  }, [favorites]);

  useEffect(() => {
    try {
      window.localStorage.setItem(WATCH_LATER_KEY, JSON.stringify(watchLater));
    } catch {
      // ignore
    }
  }, [watchLater]);

  useEffect(() => {
    try {
      window.localStorage.setItem(HISTORY_KEY, JSON.stringify(history));
    } catch {
      // ignore
    }
  }, [history]);

  useEffect(() => {
    try {
      window.localStorage.setItem(SEARCH_HISTORY_KEY, JSON.stringify(searchHistory));
    } catch {
      // ignore
    }
  }, [searchHistory]);

  const isFavorite = useCallback(
    (id: string) => favorites.some((f) => f.id === id),
    [favorites]
  );

  const isInWatchLater = useCallback(
    (id: string) => watchLater.some((w) => w.id === id),
    [watchLater]
  );

  const toggleFavorite = useCallback((item: MediaItem) => {
    setFavorites((prev) =>
      prev.some((f) => f.id === item.id)
        ? prev.filter((f) => f.id !== item.id)
        : [item, ...prev]
    );
  }, []);

  const toggleWatchLater = useCallback((item: MediaItem) => {
    setWatchLater((prev) =>
      prev.some((w) => w.id === item.id)
        ? prev.filter((w) => w.id !== item.id)
        : [item, ...prev]
    );
  }, []);

  const recordPlaybackProgress = useCallback(
    (entry: Omit<HistoryEntry, 'updatedAt'>) => {
      setHistory((prev) => {
        const filtered = prev.filter(
          (h) =>
            !(
              h.item.id === entry.item.id &&
              (h.episodeId ?? '') === (entry.episodeId ?? '')
            )
        );
        return [
          {
            ...entry,
            updatedAt: new Date().toISOString(),
          },
          ...filtered,
        ].slice(0, 40);
      });
    },
    []
  );

  const removeHistoryEntry = useCallback((id: string, episodeId?: string) => {
    setHistory((prev) =>
      prev.filter(
        (h) => !(h.item.id === id && (h.episodeId ?? '') === (episodeId ?? ''))
      )
    );
  }, []);

  const recordSearchTerm = useCallback((term: string) => {
    const clean = term.trim();
    if (!clean) return;
    setSearchHistory((prev) => [clean, ...prev.filter((t) => t !== clean)].slice(0, 12));
  }, []);

  const clearSearchHistory = useCallback(() => {
    setSearchHistory([]);
  }, []);

  return {
    favorites,
    watchLater,
    history,
    searchHistory,
    isFavorite,
    isInWatchLater,
    toggleFavorite,
    toggleWatchLater,
    recordPlaybackProgress,
    removeHistoryEntry,
    recordSearchTerm,
    clearSearchHistory,
  };
}
