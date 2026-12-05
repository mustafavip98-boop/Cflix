import { Film, Play, Star } from 'lucide-react';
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
  fullWidth?: boolean;
  variant?: 'poster' | 'landscape';
}

function isAnimeMedia(item: MediaItem): boolean {
  const hay = `${item.catalogTag ?? ''} ${item.genres.join(' ')}`.toLowerCase();
  return (
    hay.includes('أنمي') ||
    hay.includes('انمي') ||
    hay.includes('anime') ||
    hay.includes('أنيماشن')
  );
}

function hasReal4kBadge(item: MediaItem): boolean {
  const streamQualities = (item.directStreams ?? [])
    .map((s) => `${s.quality ?? ''} ${s.title ?? ''}`)
    .join(' ');
  const combined = `${item.catalogTag ?? ''} ${item.runtime ?? ''} ${streamQualities}`.toLowerCase();
  return (
    combined.includes('4k') ||
    combined.includes('2160p') ||
    combined.includes('uhd')
  );
}

export function MediaPosterCard({
  item,
  onSelect,
  progressPercent,
  subtitle,
  compact = false,
  fullWidth = false,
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

  const typeLabel = isAnimeMedia(item)
    ? 'أنمي'
    : item.type === 'series'
    ? 'مسلسل'
    : 'فيلم';
  const show4k = variant !== 'landscape' && hasReal4kBadge(item);
  const safeRating =
    typeof item.rating === 'number' && item.rating > 0 ? item.rating : null;

  const sizeClass =
    fullWidth
      ? 'w-full'
      : variant === 'landscape'
      ? 'w-56 sm:w-64'
      : compact
      ? 'w-[126px] sm:w-[144px]'
      : 'w-[132px] sm:w-[154px] lg:w-[168px]';

  return (
    <button
      type="button"
      onClick={() => onSelect(item)}
      data-tv-focusable="true"
      aria-label={`فتح تفاصيل ${item.title}`}
      className={`group flex flex-col items-stretch text-right shrink-0 focus-visible:outline-none transition-transform duration-200 ease-out hover:-translate-y-1 active:scale-[0.97] focus-visible:scale-[1.03] ${sizeClass}`}
    >
      <div
        className={`relative w-full overflow-hidden rounded-2xl border border-white/15 bg-[#121218] shadow-[0_8px_24px_rgba(0,0,0,0.45)] transition-colors duration-200 group-hover:border-amber-400/45 ${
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
              loading="lazy"
              decoding="async"
              referrerPolicy="no-referrer"
              onLoad={() => {
                setLoaded(true);
                markImageLoaded(imgSrc);
              }}
              onError={handleImageError}
              className={`h-full w-full object-cover transition-transform duration-300 ease-out group-hover:scale-105 ${
                loaded ? 'opacity-100' : 'opacity-0'
              }`}
            />
          </>
        ) : (
          <div className="flex h-full w-full flex-col items-center justify-center bg-gradient-to-br from-[#1A1A23] via-[#121218] to-[#08080B] p-4 text-center">
            <Film className="mb-2.5 h-7 w-7 text-amber-400/45" />
            <span className="line-clamp-3 text-xs font-semibold text-zinc-300">
              {item.title}
            </span>
          </div>
        )}

        {/* Quiet frosted type badge top-start */}
        <span className="pointer-events-none absolute top-2 right-2 rounded-lg border border-white/15 bg-black/70 px-2 py-0.5 text-[10px] font-semibold text-white/90 backdrop-blur-sm">
          {typeLabel}
        </span>

        {/* Obsidian-gold 4K emblem top-end (strictly from real metadata) */}
        {show4k && (
          <span className="pointer-events-none absolute top-2 left-2 rounded-[7px] border border-[#F6C453]/80 bg-[#120E05]/90 px-1.5 py-0.5 text-[10px] font-extrabold tracking-wide text-[#F6C453]">
            4K
          </span>
        )}

        {/* Subtle bottom scrim with rating + release year */}
        <div className="pointer-events-none absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/92 via-black/50 to-transparent pt-10">
          {(safeRating !== null || item.year) && (
            <div className="flex items-center justify-between px-2.5 pb-2 text-[11px] tabular-nums">
              {safeRating !== null ? (
                <span className="inline-flex items-center gap-1 font-bold text-white">
                  <Star className="h-3 w-3 fill-[#F6C453] text-[#F6C453]" />
                  <span>{safeRating.toFixed(1)}</span>
                </span>
              ) : (
                <span />
              )}
              {item.year && (
                <span className="font-medium text-white/75">{item.year}</span>
              )}
            </div>
          )}

          {typeof progressPercent === 'number' && progressPercent > 0 && (
            <div className="h-1 w-full bg-white/20">
              <div
                className="h-full bg-amber-400"
                style={{ width: `${Math.min(100, Math.max(4, progressPercent))}%` }}
              />
            </div>
          )}
        </div>

        {/* Center play affordance on hover/focus */}
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-0 transition-opacity duration-200 group-hover:opacity-100 group-focus-visible:opacity-100">
          <span className="flex h-11 w-11 items-center justify-center rounded-full bg-amber-400 text-black shadow-lg">
            <Play className="h-5 w-5 fill-current" />
          </span>
        </div>
      </div>

      {/* Uniform 2-line balanced title keeps horizontal rows optically level */}
      <div className="mt-2 w-full px-0.5 text-right">
        <h3
          dir="auto"
          className="line-clamp-2 min-h-[2.35rem] w-full text-right text-[13px] font-bold leading-[1.35] text-zinc-100 transition-colors group-hover:text-[#F6C453]"
        >
          {item.title}
        </h3>
        {subtitle && (
          <p className="mt-0.5 truncate text-right text-[11px] text-zinc-400">
            {subtitle}
          </p>
        )}
      </div>
    </button>
  );
}
