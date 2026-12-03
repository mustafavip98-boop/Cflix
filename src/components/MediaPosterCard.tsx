import { Film, Play } from 'lucide-react';
import { useEffect, useState } from 'react';
import { MediaItem } from '../core/types';
import {
  buildProxiedImageUrl,
  getImageLoadState,
  isLocalOrRelativeAsset,
  markImageFailed,
  markImageLoaded,
} from '../engines/imageCache';

interface MediaPosterCardProps {
  item: MediaItem;
  onSelect: (item: MediaItem) => void;
  progressPercent?: number;
  subtitle?: string;
  compact?: boolean;
  variant?: 'poster' | 'landscape';
}

export function MediaPosterCard({
  item,
  onSelect,
  progressPercent,
  subtitle,
  compact = false,
  variant = 'poster',
}: MediaPosterCardProps) {
  const rawImageUrl =
    variant === 'landscape'
      ? item.landscape || item.backdrop || item.poster
      : item.poster || item.landscape || item.backdrop;

  const [imgSrc, setImgSrc] = useState<string | undefined>(rawImageUrl);
  const [triedProxy, setTriedProxy] = useState(false);
  const [imgError, setImgError] = useState(false);
  const [loaded, setLoaded] = useState(() => getImageLoadState(rawImageUrl) === 'loaded');

  useEffect(() => {
    setImgSrc(rawImageUrl);
    setTriedProxy(false);
    setImgError(false);
    setLoaded(getImageLoadState(rawImageUrl) === 'loaded');
  }, [rawImageUrl]);

  const handleImageError = () => {
    if (imgSrc && !triedProxy && !isLocalOrRelativeAsset(imgSrc)) {
      setTriedProxy(true);
      setImgSrc(buildProxiedImageUrl(imgSrc));
      return;
    }
    if (imgSrc) markImageFailed(imgSrc);
    setImgError(true);
  };

  const typeLabel = item.type === 'series' ? 'مسلسل' : 'فيلم';
  const sizeClass =
    variant === 'landscape'
      ? 'w-64 sm:w-72'
      : compact
      ? 'w-36 sm:w-44'
      : 'w-40 sm:w-48 lg:w-52';

  return (
    <button
      type="button"
      onClick={() => onSelect(item)}
      data-tv-focusable="true"
      aria-label={`فتح تفاصيل ${item.title}`}
      className={`group text-right shrink-0 focus-visible:outline-none transition-transform duration-200 hover:-translate-y-1 focus-visible:scale-[1.03] ${sizeClass}`}
    >
      <div
        className={`relative w-full overflow-hidden rounded-xl border border-white/10 bg-zinc-950 ${
          variant === 'landscape' ? 'aspect-video' : 'aspect-[2/3]'
        }`}
      >
        {imgSrc && !imgError ? (
          <>
            {!loaded && (
              <div className="absolute inset-0 animate-pulse bg-zinc-900" />
            )}
            <img
              src={imgSrc}
              alt={item.title}
              decoding="async"
              referrerPolicy="no-referrer"
              onLoad={() => {
                setLoaded(true);
                markImageLoaded(imgSrc);
              }}
              onError={handleImageError}
              className={`h-full w-full object-cover transition-all duration-300 group-hover:scale-105 ${
                loaded ? 'opacity-100' : 'opacity-0'
              }`}
            />
          </>
        ) : (
          <div className="flex h-full w-full flex-col items-center justify-center bg-gradient-to-br from-zinc-900 via-zinc-950 to-black p-4 text-center">
            <Film className="mb-2.5 h-7 w-7 text-amber-400/70" />
            <span className="line-clamp-3 text-xs font-medium text-zinc-300">
              {item.title}
            </span>
          </div>
        )}

        <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-black/80 via-transparent to-transparent opacity-60 transition-opacity group-hover:opacity-90" />
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-0 transition-opacity duration-200 group-hover:opacity-100 group-focus-visible:opacity-100">
          <span className="flex h-11 w-11 items-center justify-center rounded-full bg-amber-500 text-black shadow-lg">
            <Play className="h-5 w-5 fill-current" />
          </span>
        </div>

        {typeof progressPercent === 'number' && progressPercent > 0 && (
          <div className="absolute inset-x-0 bottom-0 h-1 bg-white/20">
            <div
              className="h-full bg-amber-400"
              style={{ width: `${Math.min(100, Math.max(4, progressPercent))}%` }}
            />
          </div>
        )}
      </div>

      {/* Zero-pill unboxed metadata below poster */}
      <div className="mt-2.5 space-y-1 px-0.5">
        <h3 className="truncate text-sm font-semibold text-zinc-100 group-hover:text-amber-400 transition-colors">
          {item.title}
        </h3>
        <div className="flex items-center gap-1.5 text-xs text-zinc-400 tabular-nums truncate">
          <span>{typeLabel}</span>
          {item.year && (
            <>
              <span aria-hidden="true">·</span>
              <span>{item.year}</span>
            </>
          )}
          {typeof item.rating === 'number' && (
            <>
              <span aria-hidden="true">·</span>
              <span className="text-amber-400">★ {item.rating.toFixed(1)}</span>
            </>
          )}
        </div>
        {subtitle && (
          <p className="truncate text-[11px] text-zinc-500">{subtitle}</p>
        )}
      </div>
    </button>
  );
}
