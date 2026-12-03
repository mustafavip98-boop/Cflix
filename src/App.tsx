import { useCallback, useEffect, useMemo, useState } from 'react';
import { BottomNav } from './components/BottomNav';
import { CloudStreamRepoView } from './components/CloudStreamRepoView';
import { DetailView } from './components/DetailView';
import { HomeView } from './components/HomeView';
import { LibraryView } from './components/LibraryView';
import { PluginsView } from './components/PluginsView';
import { SearchView } from './components/SearchView';
import { SettingsView } from './components/SettingsView';
import { NavTab, TopBar } from './components/TopBar';
import { VideoPlayerModal } from './components/VideoPlayerModal';
import { buildHomeSections } from './core/catalogClassifier';
import {
  BandwidthMode,
  EpisodeItem,
  HomeSections,
  MediaItem,
  PluginRecord,
  StreamSource,
} from './core/types';
import {
  CatalogCursor,
  fetchAllCatalogItemsWithMeta,
  loadNextCatalogPages,
  searchAllPlugins,
} from './engines/catalogEngine';
import { loadLocalPlugins } from './engines/pluginManager';
import { useLibraryStore } from './hooks/useLibraryStore';

export default function App() {
  const [activeTab, setActiveTab] = useState<NavTab>('home');
  const [openAddFormOnPlugins, setOpenAddFormOnPlugins] = useState(false);
  const [selectedCloudStreamRepoId, setSelectedCloudStreamRepoId] = useState<string | null>(
    null
  );
  const [plugins, setPlugins] = useState<PluginRecord[]>(() => loadLocalPlugins());
  const [catalogItems, setCatalogItems] = useState<MediaItem[]>([]);
  const [hasMoreCatalogs, setHasMoreCatalogs] = useState(false);
  const [catalogCursors, setCatalogCursors] = useState<CatalogCursor[]>([]);
  const [loadingHome, setLoadingHome] = useState<boolean>(true);
  const [loadingMore, setLoadingMore] = useState<boolean>(false);
  const [homeError, setHomeError] = useState<string | null>(null);

  const [selectedMedia, setSelectedMedia] = useState<MediaItem | null>(null);
  const [autoResolveDetail, setAutoResolveDetail] = useState<boolean>(false);

  const [playerSession, setPlayerSession] = useState<{
    media: MediaItem;
    stream: StreamSource;
    episode?: EpisodeItem;
    initialPositionSeconds: number;
  } | null>(null);

  const [bandwidthMode, setBandwidthMode] = useState<BandwidthMode>('auto');
  const [tvMode, setTvMode] = useState<boolean>(false);

  const library = useLibraryStore();

  const refreshLibraryFromLocalPlugins = useCallback(async (force = false) => {
    const currentPlugins = loadLocalPlugins();
    setPlugins(currentPlugins);
    setLoadingHome(true);
    setHomeError(null);
    try {
      const result = await fetchAllCatalogItemsWithMeta(currentPlugins, force);
      setCatalogItems(result.items);
      setHasMoreCatalogs(result.hasMore);
      setCatalogCursors(result.nextCursors);
      setPlugins(loadLocalPlugins());
    } catch (err) {
      setHomeError(
        err instanceof Error ? err.message : 'تعذر تحديث المكتبة من الإضافات.'
      );
    } finally {
      setLoadingHome(false);
    }
  }, []);

  useEffect(() => {
    refreshLibraryFromLocalPlugins(false);
  }, [refreshLibraryFromLocalPlugins]);

  const handleLoadMoreCatalogs = async () => {
    if (loadingMore || !hasMoreCatalogs) return;
    setLoadingMore(true);
    try {
      const next = await loadNextCatalogPages(plugins, catalogCursors, catalogItems);
      setCatalogItems(next.items);
      setHasMoreCatalogs(next.hasMore);
      setCatalogCursors(next.nextCursors);
    } finally {
      setLoadingMore(false);
    }
  };

  const sections: HomeSections = useMemo(
    () => buildHomeSections(catalogItems, library.history, library.favorites),
    [catalogItems, library.history, library.favorites]
  );

  const activeCloudStreamRepo = useMemo(
    () =>
      selectedCloudStreamRepoId
        ? plugins.find(
            (p) => p.id === selectedCloudStreamRepoId && p.protocol === 'cloudstream_repo'
          ) ?? null
        : null,
    [plugins, selectedCloudStreamRepoId]
  );

  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
  }, [activeTab, selectedMedia?.id, selectedCloudStreamRepoId]);

  // TV D-Pad Arrow Key Navigation Support
  useEffect(() => {
    if (!tvMode) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (
        e.target instanceof HTMLInputElement ||
        e.target instanceof HTMLTextAreaElement ||
        e.target instanceof HTMLSelectElement
      ) {
        return;
      }
      if (!['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown'].includes(e.key)) {
        return;
      }
      const focusables = Array.from(
        document.querySelectorAll<HTMLElement>(
          'button:not(:disabled), a[href], [data-tv-focusable="true"]'
        )
      ).filter((el) => el.offsetParent !== null);
      if (focusables.length === 0) return;

      const currentIdx = focusables.indexOf(document.activeElement as HTMLElement);
      if (currentIdx === -1) {
        focusables[0].focus();
        e.preventDefault();
        return;
      }

      const delta = e.key === 'ArrowLeft' || e.key === 'ArrowDown' ? 1 : -1;
      const nextIdx = (currentIdx + delta + focusables.length) % focusables.length;
      focusables[nextIdx].focus();
      focusables[nextIdx].scrollIntoView({
        behavior: 'smooth',
        block: 'nearest',
        inline: 'nearest',
      });
      e.preventDefault();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [tvMode]);

  const handleSelectMedia = (item: MediaItem) => {
    setAutoResolveDetail(false);
    setSelectedMedia(item);
  };

  const handlePlayMediaDirect = (item: MediaItem) => {
    setAutoResolveDetail(true);
    setSelectedMedia(item);
  };

  const handleStartPlayback = (
    media: MediaItem,
    stream: StreamSource,
    episode?: EpisodeItem
  ) => {
    const existing = library.history.find(
      (h) =>
        h.item.id === media.id && (h.episodeId ?? '') === (episode?.id ?? '')
    );
    setPlayerSession({
      media,
      stream,
      episode,
      initialPositionSeconds: existing?.positionSeconds ?? 0,
    });
  };

  const handleNavigate = (tab: NavTab) => {
    setSelectedMedia(null);
    setSelectedCloudStreamRepoId(null);
    setOpenAddFormOnPlugins(false);
    setActiveTab(tab);
  };

  const handleAddSourceAction = () => {
    setSelectedMedia(null);
    setSelectedCloudStreamRepoId(null);
    setOpenAddFormOnPlugins(true);
    setActiveTab('plugins');
  };

  return (
    <div className={`min-h-screen bg-black text-zinc-100 ${tvMode ? 'tv-mode' : ''}`}>
      <TopBar
        activeTab={activeTab}
        onNavigate={handleNavigate}
        onAddSourceAction={handleAddSourceAction}
      />

      <main>
        {selectedMedia ? (
          <DetailView
            item={selectedMedia}
            plugins={plugins}
            similarPool={catalogItems}
            isFavorite={library.isFavorite(selectedMedia.id)}
            isWatchLater={library.isInWatchLater(selectedMedia.id)}
            autoResolveOnMount={autoResolveDetail}
            onBack={() => setSelectedMedia(null)}
            onToggleFavorite={library.toggleFavorite}
            onToggleWatchLater={library.toggleWatchLater}
            onSelectMedia={handleSelectMedia}
            onStartPlayback={handleStartPlayback}
          />
        ) : (
          <>
            {activeTab === 'home' && (
              <HomeView
                sections={sections}
                loading={loadingHome}
                loadingMore={loadingMore}
                hasMoreCatalogs={hasMoreCatalogs}
                error={homeError}
                onLoadMore={handleLoadMoreCatalogs}
                onSelectMedia={handleSelectMedia}
                onPlayMedia={handlePlayMediaDirect}
                onOpenPlugins={handleAddSourceAction}
              />
            )}

            {activeTab === 'search' && (
              <SearchView
                catalogPool={catalogItems}
                searchHistory={library.searchHistory}
                onSearch={(q) => searchAllPlugins(plugins, q)}
                onRecordTerm={library.recordSearchTerm}
                onClearHistory={library.clearSearchHistory}
                onSelectMedia={handleSelectMedia}
              />
            )}

            {activeTab === 'library' && (
              <LibraryView
                favorites={library.favorites}
                watchLater={library.watchLater}
                history={library.history}
                onSelectMedia={handleSelectMedia}
                onRemoveHistory={library.removeHistoryEntry}
              />
            )}

            {activeTab === 'plugins' &&
              (activeCloudStreamRepo ? (
                <CloudStreamRepoView
                  repo={activeCloudStreamRepo}
                  onBack={() => setSelectedCloudStreamRepoId(null)}
                  onRepoUpdated={() => refreshLibraryFromLocalPlugins(true)}
                />
              ) : (
                <PluginsView
                  plugins={plugins}
                  initialShowAddForm={openAddFormOnPlugins}
                  onPluginsChanged={() => refreshLibraryFromLocalPlugins(true)}
                  onOpenCloudStreamRepo={(repoId) => setSelectedCloudStreamRepoId(repoId)}
                />
              ))}

            {activeTab === 'settings' && (
              <SettingsView
                bandwidthMode={bandwidthMode}
                tvMode={tvMode}
                onChangeBandwidth={setBandwidthMode}
                onToggleTvMode={() => setTvMode((v) => !v)}
                onRefreshLibrary={() => refreshLibraryFromLocalPlugins(true)}
              />
            )}
          </>
        )}
      </main>

      {!playerSession && (
        <BottomNav activeTab={activeTab} onNavigate={handleNavigate} />
      )}

      {playerSession && (
        <VideoPlayerModal
          media={playerSession.media}
          stream={playerSession.stream}
          episode={playerSession.episode}
          initialPositionSeconds={playerSession.initialPositionSeconds}
          bandwidthMode={bandwidthMode}
          onChangeBandwidth={setBandwidthMode}
          onSaveProgress={(pos, dur) => {
            library.recordPlaybackProgress({
              item: playerSession.media,
              episodeId: playerSession.episode?.id,
              season: playerSession.episode?.season,
              episode: playerSession.episode?.episode,
              episodeTitle: playerSession.episode?.title,
              positionSeconds: pos,
              durationSeconds: dur,
            });
          }}
          onClose={() => setPlayerSession(null)}
        />
      )}
    </div>
  );
}
