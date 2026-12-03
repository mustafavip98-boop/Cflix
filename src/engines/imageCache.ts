export type ImageLoadState = 'idle' | 'loading' | 'loaded' | 'failed';

const imageStateMap = new Map<string, ImageLoadState>();
const inFlightLoads = new Map<string, Promise<boolean>>();

export function getImageLoadState(url?: string): ImageLoadState {
  if (!url) return 'failed';
  return imageStateMap.get(url) ?? 'idle';
}

export function isLocalOrRelativeAsset(url: string): boolean {
  return url.startsWith('/');
}

export function buildProxiedImageUrl(url: string): string {
  const trimmed = url.trim();
  if (!trimmed) return '';
  if (trimmed.startsWith('/')) return trimmed;
  if (trimmed.startsWith('/api/images/proxy')) return trimmed;
  return `/api/images/proxy?url=${encodeURIComponent(trimmed)}`;
}

export function markImageLoaded(url: string): void {
  imageStateMap.set(url, 'loaded');
}

export function markImageFailed(url: string): void {
  imageStateMap.set(url, 'failed');
}

export function preloadImageUrl(url: string): Promise<boolean> {
  if (!url || typeof Image === 'undefined') {
    return Promise.resolve(false);
  }
  const existingState = imageStateMap.get(url);
  if (existingState === 'loaded') return Promise.resolve(true);
  if (existingState === 'failed') return Promise.resolve(false);

  const pending = inFlightLoads.get(url);
  if (pending) return pending;

  imageStateMap.set(url, 'loading');
  const promise = new Promise<boolean>((resolve) => {
    const img = new Image();
    img.decoding = 'async';
    img.onload = () => {
      imageStateMap.set(url, 'loaded');
      inFlightLoads.delete(url);
      resolve(true);
    };
    img.onerror = () => {
      imageStateMap.set(url, 'failed');
      inFlightLoads.delete(url);
      resolve(false);
    };
    img.src = url;
  });

  inFlightLoads.set(url, promise);
  return promise;
}

export function clearImageCache(): void {
  imageStateMap.clear();
  inFlightLoads.clear();
}
