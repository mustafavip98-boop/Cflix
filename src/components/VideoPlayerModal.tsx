import * as dashjs from 'dashjs';
import Hls from 'hls.js';
import {
  FastForward,
  Gauge,
  Languages,
  Lock,
  Maximize,
  Minimize,
  Pause,
  Play,
  RefreshCw,
  Rewind,
  SlidersHorizontal,
  Subtitles,
  Unlock,
  Volume2,
  VolumeX,
  X,
} from 'lucide-react';
import { ChangeEvent, useCallback, useEffect, useRef, useState } from 'react';
import {
  getNetworkProfile,
  selectAdaptiveQualityForNetwork,
} from '../core/resolver';
import {
  BandwidthMode,
  EpisodeItem,
  MediaItem,
  StreamSource,
  SubtitleTrack,
} from '../core/types';

interface VideoPlayerModalProps {
  media: MediaItem;
  stream: StreamSource;
  episode?: EpisodeItem;
  initialPositionSeconds?: number;
  bandwidthMode: BandwidthMode;
  onChangeBandwidth: (mode: BandwidthMode) => void;
  onSaveProgress: (positionSeconds: number, durationSeconds: number) => void;
  onClose: () => void;
}

type ActivePopover = 'none' | 'quality' | 'subtitles' | 'audio' | 'speed';

function formatTime(sec: number): string {
  if (!Number.isFinite(sec) || sec < 0) return '00:00';
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = Math.floor(sec % 60);
  if (h > 0) {
    return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  }
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export function VideoPlayerModal({
  media,
  stream,
  episode,
  initialPositionSeconds = 0,
  bandwidthMode,
  onChangeBandwidth,
  onSaveProgress,
  onClose,
}: VideoPlayerModalProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const videoRef = useRef<HTMLVideoElement>(null);
  const hlsRef = useRef<Hls | null>(null);
  const dashRef = useRef<dashjs.MediaPlayerClass | null>(null);
  const hideTimerRef = useRef<number | null>(null);

  const [playing, setPlaying] = useState(false);
  const [muted, setMuted] = useState(false);
  const [volume, setVolume] = useState(1);
  const [locked, setLocked] = useState(false);
  const [controlsVisible, setControlsVisible] = useState(true);
  const [activePopover, setActivePopover] = useState<ActivePopover>('none');
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [currentTime, setCurrentTime] = useState(initialPositionSeconds);
  const [duration, setDuration] = useState(0);
  const [playbackRate, setPlaybackRate] = useState(1);
  const [useProxy, setUseProxy] = useState(Boolean(stream.headers));
  const [levels, setLevels] = useState<Array<{ index: number; height: number; bitrate: number }>>([]);
  const [currentLevel, setCurrentLevel] = useState<number>(-1);
  const [audioTracks, setAudioTracks] = useState<Array<{ id: number; name: string }>>([]);
  const [activeAudioTrack, setActiveAudioTrack] = useState<number>(0);

  const [availableSubs, setAvailableSubs] = useState<SubtitleTrack[]>(
    stream.subtitles ?? []
  );
  const [activeSubId, setActiveSubId] = useState<string | null>(
    stream.subtitles?.[0]?.id ?? null
  );

  const [playerError, setPlayerError] = useState<string | null>(null);
  const [buffering, setBuffering] = useState(true);
  const [reconnectCount, setReconnectCount] = useState(0);

  const activeUrl = useProxy && stream.proxiedUrl ? stream.proxiedUrl : stream.url;
  const activeSubtitle = availableSubs.find((s) => s.id === activeSubId) ?? null;

  const scheduleHideControls = useCallback(() => {
    if (hideTimerRef.current !== null) {
      window.clearTimeout(hideTimerRef.current);
      hideTimerRef.current = null;
    }
    setControlsVisible(true);
    if (!playing || activePopover !== 'none' || locked) return;
    hideTimerRef.current = window.setTimeout(() => {
      setControlsVisible(false);
    }, 3500);
  }, [playing, activePopover, locked]);

  useEffect(() => {
    scheduleHideControls();
    return () => {
      if (hideTimerRef.current !== null) {
        window.clearTimeout(hideTimerRef.current);
      }
    };
  }, [scheduleHideControls]);

  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    setPlayerError(null);
    setBuffering(true);
    setLevels([]);
    setAudioTracks([]);

    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }
    if (dashRef.current) {
      dashRef.current.reset();
      dashRef.current = null;
    }

    const profile = getNetworkProfile(bandwidthMode);

    if (stream.container === 'hls') {
      if (Hls.isSupported()) {
        const hls = new Hls({
          enableWorker: true,
          lowLatencyMode: false,
          maxBufferLength: profile.maxBufferLength,
          maxMaxBufferLength: profile.maxBufferLength * 2,
          startLevel: -1,
          fragLoadingMaxRetry: 4,
          manifestLoadingMaxRetry: 3,
        });
        hlsRef.current = hls;
        hls.loadSource(activeUrl);
        hls.attachMedia(video);

        hls.on(Hls.Events.MANIFEST_PARSED, (_evt, data) => {
          const parsedLevels = data.levels.map((lvl, idx) => ({
            index: idx,
            height: lvl.height || 0,
            bitrate: lvl.bitrate || 0,
          }));
          setLevels(parsedLevels);
          const chosen = selectAdaptiveQualityForNetwork(parsedLevels, profile);
          hls.currentLevel = chosen;
          setCurrentLevel(chosen);
          if (initialPositionSeconds > 3) {
            video.currentTime = initialPositionSeconds;
          }
          video.play().catch(() => {});
        });

        hls.on(Hls.Events.AUDIO_TRACKS_UPDATED, (_evt, data) => {
          setAudioTracks(
            data.audioTracks.map((t, idx) => ({
              id: idx,
              name: t.name || t.lang || `مسار ${idx + 1}`,
            }))
          );
        });

        hls.on(Hls.Events.ERROR, (_evt, data) => {
          if (data.fatal) {
            if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
              if (!useProxy && stream.proxiedUrl) {
                setUseProxy(true);
                return;
              }
              setPlayerError('انقطع الاتصال بمصدر البث HLS. اضغط إعادة المحاولة.');
              hls.startLoad();
            } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
              hls.recoverMediaError();
            } else {
              setPlayerError(`تعذر تشغيل بث HLS (${data.details}).`);
            }
          }
        });
      } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
        video.src = activeUrl;
        video.play().catch(() => {});
      } else {
        setPlayerError('المتصفح الحالي لا يدعم تشغيل HLS.');
      }
    } else if (stream.container === 'dash') {
      const player = dashjs.MediaPlayer().create();
      dashRef.current = player;
      player.initialize(video, activeUrl, true);
      if (initialPositionSeconds > 3) {
        video.currentTime = initialPositionSeconds;
      }
    } else {
      video.src = activeUrl;
      if (initialPositionSeconds > 3) {
        video.currentTime = initialPositionSeconds;
      }
      video.play().catch(() => {});
    }

    return () => {
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
      if (dashRef.current) {
        dashRef.current.reset();
        dashRef.current = null;
      }
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeUrl, stream.container, reconnectCount]);

  useEffect(() => {
    const hls = hlsRef.current;
    if (!hls || levels.length === 0) return;
    const profile = getNetworkProfile(bandwidthMode);
    const chosen = selectAdaptiveQualityForNetwork(levels, profile);
    hls.currentLevel = chosen;
    setCurrentLevel(chosen);
  }, [bandwidthMode, levels]);

  const onSaveProgressRef = useRef(onSaveProgress);
  onSaveProgressRef.current = onSaveProgress;

  useEffect(() => {
    const timer = setInterval(() => {
      const video = videoRef.current;
      if (video && video.currentTime > 2) {
        onSaveProgressRef.current(video.currentTime, video.duration || 0);
      }
    }, 3000);
    return () => {
      clearInterval(timer);
      const video = videoRef.current;
      if (video && video.currentTime > 2) {
        onSaveProgressRef.current(video.currentTime, video.duration || 0);
      }
    };
  }, [media.id, episode?.id]);

  const togglePlay = useCallback(() => {
    const video = videoRef.current;
    if (!video) return;
    if (video.paused) video.play().catch(() => {});
    else video.pause();
  }, []);

  const skip = useCallback((delta: number) => {
    const video = videoRef.current;
    if (!video) return;
    video.currentTime = Math.max(0, Math.min(video.duration || 0, video.currentTime + delta));
  }, []);

  const toggleFullscreen = useCallback(() => {
    const el = containerRef.current;
    if (!el) return;
    if (!document.fullscreenElement) {
      el.requestFullscreen?.().then(() => setIsFullscreen(true)).catch(() => {});
    } else {
      document.exitFullscreen?.().then(() => setIsFullscreen(false)).catch(() => {});
    }
  }, []);

  // Keyboard & TV Remote Bindings
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      scheduleHideControls();
      if (e.key === 'Escape') {
        if (locked) setLocked(false);
        else if (activePopover !== 'none') setActivePopover('none');
        else onClose();
        return;
      }
      if (locked) return;
      if (e.key === ' ' || e.key === 'Enter') {
        if (
          document.activeElement?.tagName !== 'BUTTON' &&
          document.activeElement?.tagName !== 'INPUT'
        ) {
          e.preventDefault();
          togglePlay();
        }
      } else if (e.key === 'ArrowRight') {
        e.preventDefault();
        skip(-10);
      } else if (e.key === 'ArrowLeft') {
        e.preventDefault();
        skip(10);
      } else if (e.key.toLowerCase() === 'f') {
        toggleFullscreen();
      } else if (e.key.toLowerCase() === 'm') {
        setMuted((m) => !m);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [locked, activePopover, onClose, togglePlay, skip, toggleFullscreen, scheduleHideControls]);

  const handleQualityChange = (idx: number) => {
    setCurrentLevel(idx);
    if (hlsRef.current) {
      hlsRef.current.currentLevel = idx;
    }
    setActivePopover('none');
  };

  const handleSpeedChange = (rate: number) => {
    setPlaybackRate(rate);
    if (videoRef.current) videoRef.current.playbackRate = rate;
    setActivePopover('none');
  };

  const handleSubtitleUpload = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      let text = String(reader.result ?? '');
      if (file.name.toLowerCase().endsWith('.srt')) {
        text =
          'WEBVTT\n\n' +
          text
            .replace(/\r+/g, '')
            .replace(/(\d{2}:\d{2}:\d{2}),(\d{3})/g, '$1.$2');
      }
      const blob = new Blob([text], { type: 'text/vtt' });
      const newSub: SubtitleTrack = {
        id: `ext_${Date.now()}`,
        url: URL.createObjectURL(blob),
        lang: 'ar',
        label: file.name,
      };
      setAvailableSubs((prev) => [...prev, newSub]);
      setActiveSubId(newSub.id);
      setActivePopover('none');
    };
    reader.readAsText(file);
  };

  const togglePopover = (target: ActivePopover) => {
    setActivePopover((prev) => (prev === target ? 'none' : target));
    scheduleHideControls();
  };

  const showOverlays = !locked && (controlsVisible || !playing || activePopover !== 'none');

  return (
    <div
      ref={containerRef}
      role="dialog"
      aria-modal="true"
      aria-label={`مشغل CifliX: ${media.title}`}
      onMouseMove={scheduleHideControls}
      onTouchStart={scheduleHideControls}
      className="fixed inset-0 z-50 bg-black text-white select-none overflow-hidden"
    >
      {/* Fullscreen Video Layer */}
      <video
        ref={videoRef}
        playsInline
        muted={muted}
        onPlay={() => {
          setPlaying(true);
          setBuffering(false);
        }}
        onPause={() => {
          setPlaying(false);
          setControlsVisible(true);
        }}
        onWaiting={() => setBuffering(true)}
        onCanPlay={() => setBuffering(false)}
        onTimeUpdate={() => setCurrentTime(videoRef.current?.currentTime ?? 0)}
        onLoadedMetadata={() => {
          const v = videoRef.current;
          if (v) {
            setDuration(v.duration || 0);
            v.volume = volume;
          }
        }}
        onError={() => {
          if (!useProxy && stream.proxiedUrl) {
            setUseProxy(true);
          } else {
            setPlayerError(
              'تعذر تشغيل رابط الفيديو حالياً. يمكنك إعادة المحاولة أو التبديل إلى مصدر آخر.'
            );
          }
        }}
        onClick={() => {
          if (locked) return;
          if (activePopover !== 'none') {
            setActivePopover('none');
            return;
          }
          togglePlay();
          scheduleHideControls();
        }}
        className="h-full w-full object-contain bg-black"
      >
        {activeSubtitle && (
          <track
            key={activeSubtitle.id}
            kind="subtitles"
            src={activeSubtitle.url}
            srcLang={activeSubtitle.lang}
            label={activeSubtitle.label}
            default
          />
        )}
      </video>

      {/* Top Gradient Overlay */}
      <div
        className={`pointer-events-none absolute inset-x-0 top-0 h-32 bg-gradient-to-b from-black/90 via-black/45 to-transparent transition-opacity duration-300 ${
          showOverlays ? 'opacity-100' : 'opacity-0'
        }`}
      />

      {/* Bottom Gradient Overlay */}
      <div
        className={`pointer-events-none absolute inset-x-0 bottom-0 h-44 bg-gradient-to-t from-black/95 via-black/60 to-transparent transition-opacity duration-300 ${
          showOverlays ? 'opacity-100' : 'opacity-0'
        }`}
      />

      {/* Top Floating Bar */}
      {!locked && (
        <div
          className={`absolute inset-x-0 top-0 z-20 flex items-center justify-between gap-4 px-5 py-4 transition-all duration-300 ${
            showOverlays ? 'opacity-100 translate-y-0' : 'opacity-0 -translate-y-4 pointer-events-none'
          }`}
        >
          <div className="min-w-0">
            <h2 className="truncate font-display text-base sm:text-lg font-bold text-white drop-shadow">
              {media.title}
              {episode ? ` — ${episode.title}` : ''}
            </h2>
            <p className="truncate text-xs text-zinc-300">
              {stream.quality || stream.container.toUpperCase()}
            </p>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setLocked(true)}
              aria-label="قفل الشاشة"
              className="rounded-full bg-black/60 p-2.5 text-zinc-200 backdrop-blur hover:bg-amber-500 hover:text-black transition-colors"
            >
              <Lock className="h-4 w-4" />
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="إغلاق المشغل"
              className="rounded-full bg-black/60 p-2.5 text-zinc-200 backdrop-blur hover:bg-rose-500 hover:text-white transition-colors"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}

      {/* Lock Screen Unlock Pill */}
      {locked && (
        <button
          type="button"
          onClick={() => {
            setLocked(false);
            scheduleHideControls();
          }}
          className="absolute top-5 left-5 z-30 inline-flex items-center gap-2 rounded-full bg-black/80 border border-amber-400/50 px-4 py-2 text-xs font-bold text-amber-300 backdrop-blur"
        >
          <Unlock className="h-4 w-4" />
          <span>فتح القفل</span>
        </button>
      )}

      {/* Center Buffering Spinner */}
      {buffering && !playerError && (
        <div className="pointer-events-none absolute inset-0 z-10 flex items-center justify-center">
          <div className="h-12 w-12 animate-spin rounded-full border-4 border-white/20 border-t-amber-400" />
        </div>
      )}

      {/* Error Recovery Overlay */}
      {playerError && (
        <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
          <div className="w-full max-w-md rounded-2xl border border-rose-500/40 bg-zinc-950 p-6 text-center space-y-4">
            <p className="text-sm text-rose-200">{playerError}</p>
            <div className="flex flex-wrap justify-center gap-2">
              <button
                type="button"
                onClick={() => setReconnectCount((c) => c + 1)}
                className="inline-flex items-center gap-1.5 rounded-xl bg-amber-500 px-4 py-2.5 text-xs font-bold text-black"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                <span>إعادة المحاولة</span>
              </button>
              <button
                type="button"
                onClick={() => setUseProxy((p) => !p)}
                className="rounded-xl border border-white/20 px-4 py-2.5 text-xs text-zinc-200"
              >
                {useProxy ? 'الاتصال المباشر' : 'التشغيل عبر الوسيط'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Floating Bottom Controls */}
      {!locked && (
        <div
          className={`absolute inset-x-0 bottom-0 z-20 px-5 pb-5 pt-3 space-y-3 transition-all duration-300 ${
            showOverlays ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-4 pointer-events-none'
          }`}
        >
          {/* Floating Menus Popover */}
          {activePopover !== 'none' && (
            <div className="mx-auto max-w-sm rounded-2xl border border-white/15 bg-zinc-950/95 p-3 shadow-2xl backdrop-blur-md">
              {activePopover === 'quality' && (
                <div className="space-y-2 text-xs">
                  <p className="px-2 font-bold text-amber-400">جودة الفيديو وسرعة الشبكة</p>
                  <div className="grid grid-cols-2 gap-1.5">
                    {(
                      [
                        ['auto', 'تلقائي (ABR)'],
                        ['low', 'إنترنت ضعيف (360p)'],
                        ['medium', 'متوسط (480p)'],
                        ['high', 'عالي (720p+)'],
                      ] as const
                    ).map(([mode, label]) => (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => {
                          onChangeBandwidth(mode);
                          setActivePopover('none');
                        }}
                        className={`rounded-lg px-2.5 py-2 text-right font-medium ${
                          bandwidthMode === mode
                            ? 'bg-amber-500 text-black font-bold'
                            : 'bg-black/60 text-zinc-300 hover:bg-white/10'
                        }`}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                  {levels.length > 0 && (
                    <div className="border-t border-white/10 pt-2 flex flex-wrap gap-1.5">
                      <button
                        type="button"
                        onClick={() => handleQualityChange(-1)}
                        className={`rounded-lg px-2.5 py-1.5 ${
                          currentLevel === -1
                            ? 'bg-amber-500 text-black font-bold'
                            : 'bg-black/60 text-zinc-300'
                        }`}
                      >
                        تلقائي
                      </button>
                      {levels.map((l) => (
                        <button
                          key={l.index}
                          type="button"
                          onClick={() => handleQualityChange(l.index)}
                          className={`rounded-lg px-2.5 py-1.5 tabular-nums ${
                            currentLevel === l.index
                              ? 'bg-amber-500 text-black font-bold'
                              : 'bg-black/60 text-zinc-300'
                          }`}
                        >
                          {l.height ? `${l.height}p` : `${Math.round(l.bitrate / 1000)}k`}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              )}

              {activePopover === 'subtitles' && (
                <div className="space-y-2 text-xs">
                  <p className="px-2 font-bold text-amber-400">الترجمة</p>
                  <button
                    type="button"
                    onClick={() => {
                      setActiveSubId(null);
                      setActivePopover('none');
                    }}
                    className={`block w-full rounded-lg px-3 py-2 text-right ${
                      activeSubId === null
                        ? 'bg-amber-500 text-black font-bold'
                        : 'bg-black/60 text-zinc-300 hover:bg-white/10'
                    }`}
                  >
                    إيقاف الترجمة
                  </button>
                  {availableSubs.map((sub) => (
                    <button
                      key={sub.id}
                      type="button"
                      onClick={() => {
                        setActiveSubId(sub.id);
                        setActivePopover('none');
                      }}
                      className={`block w-full rounded-lg px-3 py-2 text-right ${
                        activeSubId === sub.id
                          ? 'bg-amber-500 text-black font-bold'
                          : 'bg-black/60 text-zinc-300 hover:bg-white/10'
                      }`}
                    >
                      {sub.label}
                    </button>
                  ))}
                  <label className="mt-1 flex cursor-pointer items-center justify-center gap-2 rounded-lg border border-dashed border-white/25 px-3 py-2 text-zinc-200 hover:border-amber-400">
                    <Subtitles className="h-3.5 w-3.5" />
                    <span>تحميل ملف ترجمة (.srt / .vtt)</span>
                    <input
                      type="file"
                      accept=".vtt,.srt"
                      onChange={handleSubtitleUpload}
                      className="hidden"
                    />
                  </label>
                </div>
              )}

              {activePopover === 'audio' && (
                <div className="space-y-1.5 text-xs">
                  <p className="px-2 font-bold text-amber-400">المسار الصوتي</p>
                  {audioTracks.map((t) => (
                    <button
                      key={t.id}
                      type="button"
                      onClick={() => {
                        setActiveAudioTrack(t.id);
                        if (hlsRef.current) hlsRef.current.audioTrack = t.id;
                        setActivePopover('none');
                      }}
                      className={`block w-full rounded-lg px-3 py-2 text-right ${
                        activeAudioTrack === t.id
                          ? 'bg-amber-500 text-black font-bold'
                          : 'bg-black/60 text-zinc-300'
                      }`}
                    >
                      {t.name}
                    </button>
                  ))}
                </div>
              )}

              {activePopover === 'speed' && (
                <div className="space-y-2 text-xs">
                  <p className="px-2 font-bold text-amber-400">سرعة التشغيل</p>
                  <div className="grid grid-cols-3 gap-1.5">
                    {[0.5, 0.75, 1, 1.25, 1.5, 2].map((rate) => (
                      <button
                        key={rate}
                        type="button"
                        onClick={() => handleSpeedChange(rate)}
                        className={`rounded-lg py-2 tabular-nums ${
                          playbackRate === rate
                            ? 'bg-amber-500 text-black font-bold'
                            : 'bg-black/60 text-zinc-300 hover:bg-white/10'
                        }`}
                      >
                        {rate}x
                      </button>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Seek Bar */}
          <div className="flex items-center gap-3 text-xs tabular-nums text-zinc-200">
            <span>{formatTime(currentTime)}</span>
            <input
              type="range"
              aria-label="شريط التقدم"
              min={0}
              max={duration || 100}
              value={currentTime}
              onChange={(e) => {
                const v = Number(e.target.value);
                if (videoRef.current) videoRef.current.currentTime = v;
                setCurrentTime(v);
                scheduleHideControls();
              }}
              className="flex-1 h-1.5 accent-amber-500 cursor-pointer"
            />
            <span>{formatTime(duration)}</span>
          </div>

          {/* Transport & Floating Action Buttons */}
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => skip(10)}
                aria-label="تقديم 10 ثواني"
                className="rounded-full bg-white/10 p-2.5 text-white hover:bg-white/20"
              >
                <FastForward className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={togglePlay}
                aria-label={playing ? 'إيقاف مؤقت' : 'تشغيل'}
                className="rounded-full bg-amber-500 p-3 text-black hover:bg-amber-400"
              >
                {playing ? (
                  <Pause className="h-5 w-5 fill-current" />
                ) : (
                  <Play className="h-5 w-5 fill-current" />
                )}
              </button>
              <button
                type="button"
                onClick={() => skip(-10)}
                aria-label="تأخير 10 ثواني"
                className="rounded-full bg-white/10 p-2.5 text-white hover:bg-white/20"
              >
                <Rewind className="h-4 w-4" />
              </button>

              <div className="flex items-center gap-1.5 pr-1">
                <button
                  type="button"
                  onClick={() => setMuted((m) => !m)}
                  aria-label={muted ? 'إلغاء كتم الصوت' : 'كتم الصوت'}
                  className="rounded-full bg-white/10 p-2 text-white hover:bg-white/20"
                >
                  {muted || volume === 0 ? (
                    <VolumeX className="h-4 w-4" />
                  ) : (
                    <Volume2 className="h-4 w-4" />
                  )}
                </button>
                <input
                  type="range"
                  aria-label="مستوى الصوت"
                  min={0}
                  max={1}
                  step={0.05}
                  value={muted ? 0 : volume}
                  onChange={(e) => {
                    const next = Number(e.target.value);
                    setVolume(next);
                    setMuted(next === 0);
                    if (videoRef.current) videoRef.current.volume = next;
                  }}
                  className="hidden w-20 sm:block accent-amber-500 cursor-pointer"
                />
              </div>
            </div>

            <div className="flex items-center gap-1.5 text-xs">
              <button
                type="button"
                onClick={() => togglePopover('quality')}
                aria-label="الجودة"
                className={`inline-flex items-center gap-1 rounded-full px-3 py-2 ${
                  activePopover === 'quality'
                    ? 'bg-amber-500 text-black font-bold'
                    : 'bg-white/10 text-zinc-100 hover:bg-white/20'
                }`}
              >
                <SlidersHorizontal className="h-3.5 w-3.5" />
                <span>الجودة</span>
              </button>

              <button
                type="button"
                onClick={() => togglePopover('subtitles')}
                aria-label="الترجمة"
                className={`inline-flex items-center gap-1 rounded-full px-3 py-2 ${
                  activePopover === 'subtitles' || activeSubId
                    ? 'bg-amber-500 text-black font-bold'
                    : 'bg-white/10 text-zinc-100 hover:bg-white/20'
                }`}
              >
                <Subtitles className="h-3.5 w-3.5" />
                <span>الترجمة</span>
              </button>

              {audioTracks.length > 1 && (
                <button
                  type="button"
                  onClick={() => togglePopover('audio')}
                  aria-label="الصوت"
                  className={`inline-flex items-center gap-1 rounded-full px-3 py-2 ${
                    activePopover === 'audio'
                      ? 'bg-amber-500 text-black font-bold'
                      : 'bg-white/10 text-zinc-100 hover:bg-white/20'
                  }`}
                >
                  <Languages className="h-3.5 w-3.5" />
                  <span>الصوت</span>
                </button>
              )}

              <button
                type="button"
                onClick={() => togglePopover('speed')}
                aria-label="السرعة"
                className={`inline-flex items-center gap-1 rounded-full px-3 py-2 tabular-nums ${
                  activePopover === 'speed' || playbackRate !== 1
                    ? 'bg-amber-500 text-black font-bold'
                    : 'bg-white/10 text-zinc-100 hover:bg-white/20'
                }`}
              >
                <Gauge className="h-3.5 w-3.5" />
                <span>{playbackRate}x</span>
              </button>

              <button
                type="button"
                onClick={toggleFullscreen}
                aria-label="ملء الشاشة"
                className="rounded-full bg-white/10 p-2 text-zinc-100 hover:bg-white/20"
              >
                {isFullscreen ? (
                  <Minimize className="h-4 w-4" />
                ) : (
                  <Maximize className="h-4 w-4" />
                )}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
