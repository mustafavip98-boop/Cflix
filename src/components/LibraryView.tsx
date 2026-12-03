import { Trash2 } from 'lucide-react';
import { useState } from 'react';
import { HistoryEntry, MediaItem } from '../core/types';
import { MediaPosterCard } from './MediaPosterCard';

interface LibraryViewProps {
  favorites: MediaItem[];
  watchLater: MediaItem[];
  history: HistoryEntry[];
  onSelectMedia: (item: MediaItem) => void;
  onRemoveHistory: (id: string, episodeId?: string) => void;
}

type LibraryTab = 'continue' | 'favorites' | 'watchLater' | 'history';

export function LibraryView({
  favorites,
  watchLater,
  history,
  onSelectMedia,
  onRemoveHistory,
}: LibraryViewProps) {
  const [tab, setTab] = useState<LibraryTab>('continue');

  return (
    <div className="mx-auto max-w-[1440px] space-y-8 px-4 py-8 pb-24 sm:px-6 lg:px-8">
      <div className="space-y-2">
        <h1 className="font-display text-2xl font-bold text-white sm:text-3xl">
          المكتبة الشخصية
        </h1>
        <p className="text-sm text-zinc-400">
          إدارة المفضلة وقائمة المشاهدة لاحقاً وسجل الاستكمال التلقائي المحفوظ محلياً.
        </p>
      </div>

      <div className="inline-flex flex-wrap gap-1 rounded-xl border border-white/10 bg-zinc-950 p-1">
        {(
          [
            ['continue', `متابعة المشاهدة (${history.length})`],
            ['favorites', `المفضلة (${favorites.length})`],
            ['watchLater', `المشاهدة لاحقاً (${watchLater.length})`],
            ['history', `السجل الكامل (${history.length})`],
          ] as const
        ).map(([id, label]) => (
          <button
            key={id}
            type="button"
            onClick={() => setTab(id)}
            className={`rounded-lg px-4 py-2 text-xs font-semibold transition-colors ${
              tab === id
                ? 'bg-amber-500 text-black'
                : 'text-zinc-300 hover:text-white'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {(tab === 'continue' || tab === 'history') && (
        <>
          {history.length === 0 ? (
            <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center text-sm text-zinc-400">
              لم تشاهد أي عمل بعد. عند بدء تشغيل أي فيلم أو حلقة سيظهر موضع الاستكمال هنا تلقائياً.
            </div>
          ) : (
            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4">
              {history.map((entry) => {
                const pct =
                  entry.durationSeconds > 0
                    ? Math.round((entry.positionSeconds / entry.durationSeconds) * 100)
                    : 10;
                return (
                  <div
                    key={`${entry.item.id}:${entry.episodeId ?? 'movie'}`}
                    className="space-y-2"
                  >
                    <MediaPosterCard
                      item={entry.item}
                      variant="landscape"
                      progressPercent={pct}
                      subtitle={
                        entry.episodeTitle
                          ? `${entry.episodeTitle} (${Math.floor(entry.positionSeconds)}ث)`
                          : `توقفت عند ${Math.floor(entry.positionSeconds)}ث`
                      }
                      onSelect={onSelectMedia}
                    />
                    <button
                      type="button"
                      onClick={() => onRemoveHistory(entry.item.id, entry.episodeId)}
                      className="inline-flex items-center gap-1 text-[11px] text-zinc-500 hover:text-rose-400"
                    >
                      <Trash2 className="h-3 w-3" />
                      <span>إزالة من السجل</span>
                    </button>
                  </div>
                );
              })}
            </div>
          )}
        </>
      )}

      {tab === 'favorites' && (
        <>
          {favorites.length === 0 ? (
            <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center text-sm text-zinc-400">
              قائمة المفضلة فارغة حالياً.
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
              {favorites.map((item) => (
                <MediaPosterCard key={item.id} item={item} onSelect={onSelectMedia} />
              ))}
            </div>
          )}
        </>
      )}

      {tab === 'watchLater' && (
        <>
          {watchLater.length === 0 ? (
            <div className="rounded-2xl border border-white/10 bg-zinc-950 p-10 text-center text-sm text-zinc-400">
              قائمة المشاهدة لاحقاً فارغة حالياً.
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
              {watchLater.map((item) => (
                <MediaPosterCard key={item.id} item={item} onSelect={onSelectMedia} />
              ))}
            </div>
          )}
        </>
      )}
    </div>
  );
}
