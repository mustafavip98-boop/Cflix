import 'dotenv/config';
import express from 'express';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { createServer as createViteServer } from 'vite';
import { classifyStreamContainer, isHtmlResponse } from './src/core/resolver';
import { StreamSource } from './src/core/types';
import { inspectCloudStreamPluginBinary } from './src/server/cs3Inspector';
import { assertSafeOutboundUrl } from './src/server/netGuard';
import { registerOpenTestSourceRoutes } from './src/server/openTestSources';
import { buildProjectSourceZip } from './src/server/projectZip';

interface ApkDescriptor {
  filePath: string;
  relativePath: string;
  sizeBytes: number;
  sha256: string;
}

let cachedApkHash: { path: string; mtimeMs: number; size: number; sha256: string } | null = null;

function resolveCurrentDebugApk(): ApkDescriptor | null {
  const candidates = [
    {
      relativePath: 'android/app/build/outputs/apk/debug/app-debug.apk',
      filePath: path.resolve(process.cwd(), 'android/app/build/outputs/apk/debug/app-debug.apk'),
    },
    {
      relativePath: '.backups/stage1_home_ui/CifliX-stage1-debug.apk',
      filePath: path.resolve(process.cwd(), '.backups/stage1_home_ui/CifliX-stage1-debug.apk'),
    },
  ];

  const match = candidates.find((c) => fs.existsSync(c.filePath));
  if (!match) return null;

  const stat = fs.statSync(match.filePath);
  const sha256 =
    cachedApkHash &&
    cachedApkHash.path === match.filePath &&
    cachedApkHash.mtimeMs === stat.mtimeMs &&
    cachedApkHash.size === stat.size
      ? cachedApkHash.sha256
      : crypto.createHash('sha256').update(fs.readFileSync(match.filePath)).digest('hex');

  cachedApkHash = {
    path: match.filePath,
    mtimeMs: stat.mtimeMs,
    size: stat.size,
    sha256,
  };

  return {
    filePath: match.filePath,
    relativePath: match.relativePath,
    sizeBytes: stat.size,
    sha256,
  };
}

async function startServer() {
  const app = express();
  const PORT = 3000;

  app.use(express.json({ limit: '2mb' }));

  // Open-License Nuvio Manifest & JSON Source reference endpoints
  registerOpenTestSourceRoutes(app);

  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, mode: 'stateless-open-source' });
  });

  // Stateless SSRF-guarded JSON/Manifest CORS Proxy (does NOT persist user plugins or data)
  app.post('/api/proxy/fetch', async (req, res) => {
    const { url } = req.body as { url?: string };
    if (!url || typeof url !== 'string') {
      res.status(400).json({ error: 'الرابط مطلوب.' });
      return;
    }

    const started = Date.now();
    try {
      const parsed = await assertSafeOutboundUrl(url);
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 12000);
      try {
        const upstream = await fetch(parsed.toString(), {
          signal: controller.signal,
          headers: {
            'User-Agent': 'CifliX-OpenClient/1.0',
            Accept: 'application/json, text/plain, */*',
          },
        });
        const text = await upstream.text();
        const latencyMs = Date.now() - started;

        if (!upstream.ok) {
          res.status(upstream.status).json({
            error: `أعاد الخادم البعيد رمز الحالة HTTP ${upstream.status}`,
          });
          return;
        }

        try {
          const data = JSON.parse(text);
          res.json({ data, status: upstream.status, latencyMs });
        } catch {
          res.status(400).json({
            error: 'الاستجابة المستلمة ليست بصيغة JSON أو Nuvio Manifest صالحة.',
          });
        }
      } finally {
        clearTimeout(timer);
      }
    } catch (err) {
      res.status(400).json({
        error: err instanceof Error ? err.message : 'تعذر الاتصال بالرابط الخارجي.',
      });
    }
  });

  // Safe in-memory CloudStream .cs3 ZIP / DEX Compatibility Inspector
  app.post('/api/cloudstream/inspect-cs3', async (req, res) => {
    const { url } = req.body as { url?: string };
    if (!url || typeof url !== 'string') {
      res.status(400).json({ error: 'رابط الإضافة (.cs3) مطلوب.' });
      return;
    }

    try {
      const result = await inspectCloudStreamPluginBinary(url);
      res.json(result);
    } catch (err) {
      res.status(400).json({
        error: err instanceof Error ? err.message : 'تعذر فحص ملف الإضافة (.cs3).',
      });
    }
  });

  // Stateless Stream Prober (checks HTTP status, Content-Type, rejects HTML pages)
  app.post('/api/streams/probe', async (req, res) => {
    const { streams } = req.body as { streams?: StreamSource[] };
    if (!Array.isArray(streams)) {
      res.status(400).json({ error: 'قائمة الروابط غير صالحة.' });
      return;
    }

    const probed = await Promise.all(
      streams.slice(0, 20).map(async (stream): Promise<StreamSource> => {
        const started = Date.now();
        try {
          await assertSafeOutboundUrl(stream.url);
          const controller = new AbortController();
          const timer = setTimeout(() => controller.abort(), 7000);
          try {
            let response = await fetch(stream.url, {
              method: 'HEAD',
              signal: controller.signal,
              headers: {
                'User-Agent': stream.headers?.['User-Agent'] ?? 'CifliX-Player/1.0',
                ...(stream.headers ?? {}),
              },
            });
            let snippet = '';
            if (response.status === 405 || response.status === 403 || !response.ok) {
              response = await fetch(stream.url, {
                method: 'GET',
                signal: controller.signal,
                headers: {
                  Range: 'bytes=0-511',
                  'User-Agent': stream.headers?.['User-Agent'] ?? 'CifliX-Player/1.0',
                  ...(stream.headers ?? {}),
                },
              });
              snippet = await response.text().catch(() => '');
            }

            const contentType = response.headers.get('content-type') ?? '';
            const latencyMs = Date.now() - started;

            if (isHtmlResponse(contentType, snippet)) {
              return {
                ...stream,
                container: 'html_rejected',
                verified: false,
                verificationStatus: response.status,
                contentType,
                latencyMs,
                error: 'تم استبعاد الرابط لأنه يعيد صفحة HTML وليس بث فيديو مباشراً.',
              };
            }

            const container = classifyStreamContainer(stream.url, contentType);
            const ok = response.status >= 200 && response.status < 400;
            const headerParam = stream.headers
              ? `&headers=${encodeURIComponent(JSON.stringify(stream.headers))}`
              : '';

            return {
              ...stream,
              container,
              verified: ok && container !== 'html_rejected',
              verificationStatus: response.status,
              contentType,
              latencyMs,
              supportsAdaptiveBitrate: container === 'hls' || container === 'dash',
              proxiedUrl: `/api/streams/proxy?url=${encodeURIComponent(stream.url)}${headerParam}`,
              error: ok ? undefined : `أعاد الخادم رمز الحالة ${response.status}`,
            };
          } finally {
            clearTimeout(timer);
          }
        } catch (err) {
          return {
            ...stream,
            verified: false,
            latencyMs: Date.now() - started,
            error: err instanceof Error ? err.message : 'فشل التحقق من صلاحية الرابط.',
          };
        }
      })
    );

    res.json({ streams: probed });
  });

  // SSRF-guarded Image Proxy with 24h caching for CORS/hotlink-restricted posters & backdrops
  app.get('/api/images/proxy', async (req, res) => {
    const rawUrl = typeof req.query.url === 'string' ? req.query.url : '';
    if (!rawUrl) {
      res.status(400).send('Missing url');
      return;
    }

    try {
      const parsed = await assertSafeOutboundUrl(rawUrl);
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 9000);
      try {
        const upstream = await fetch(parsed.toString(), {
          signal: controller.signal,
          headers: {
            'User-Agent': 'CifliX-ImageLoader/1.0',
            Accept: 'image/avif,image/webp,image/png,image/jpeg,image/svg+xml,*/*;q=0.8',
          },
        });
        const ct = upstream.headers.get('content-type') ?? '';
        if (!upstream.ok || !ct.toLowerCase().startsWith('image/')) {
          res.status(404).send('Not a valid image');
          return;
        }
        const buf = Buffer.from(await upstream.arrayBuffer());
        res.status(200);
        res.setHeader('Content-Type', ct);
        res.setHeader('Cache-Control', 'public, max-age=86400');
        res.send(buf);
      } finally {
        clearTimeout(timer);
      }
    } catch {
      res.status(502).send('Image proxy failed');
    }
  });

  // Stateless CORS & Header Pass-Through Stream Proxy (HLS playlist rewriting + MP4 range)
  app.get('/api/streams/proxy', async (req, res) => {
    const rawUrl = typeof req.query.url === 'string' ? req.query.url : '';
    const rawHeaders = typeof req.query.headers === 'string' ? req.query.headers : '';
    if (!rawUrl) {
      res.status(400).send('Missing url');
      return;
    }

    try {
      const parsedUrl = await assertSafeOutboundUrl(rawUrl);
      const extraHeaders: Record<string, string> = {};
      if (rawHeaders) {
        try {
          const decoded = JSON.parse(rawHeaders) as Record<string, unknown>;
          for (const [k, v] of Object.entries(decoded)) {
            if (
              typeof v === 'string' &&
              ['referer', 'user-agent', 'origin'].includes(k.toLowerCase())
            ) {
              extraHeaders[k] = v;
            }
          }
        } catch {
          // ignore invalid header JSON
        }
      }

      const upstreamHeaders: Record<string, string> = {
        'User-Agent': 'CifliX-Player/1.0',
        ...extraHeaders,
      };
      if (req.headers.range) {
        upstreamHeaders['Range'] = req.headers.range;
      }

      const upstream = await fetch(parsedUrl.toString(), { headers: upstreamHeaders });
      const contentType = upstream.headers.get('content-type') ?? 'application/octet-stream';

      if (
        parsedUrl.pathname.toLowerCase().endsWith('.m3u8') ||
        contentType.includes('mpegurl')
      ) {
        const playlistText = await upstream.text();
        const headerParam = rawHeaders ? `&headers=${encodeURIComponent(rawHeaders)}` : '';
        const rewritten = playlistText
          .split(/\r?\n/)
          .map((line) => {
            const trimmed = line.trim();
            if (!trimmed || trimmed.startsWith('#')) {
              return line.replace(/URI="([^"]+)"/g, (_m, uri: string) => {
                const abs = new URL(uri, parsedUrl).toString();
                return `URI="/api/streams/proxy?url=${encodeURIComponent(abs)}${headerParam}"`;
              });
            }
            const abs = new URL(trimmed, parsedUrl).toString();
            return `/api/streams/proxy?url=${encodeURIComponent(abs)}${headerParam}`;
          })
          .join('\n');

        res.status(upstream.status);
        res.setHeader('Content-Type', 'application/vnd.apple.mpegurl');
        res.setHeader('Cache-Control', 'no-store');
        res.send(rewritten);
        return;
      }

      res.status(upstream.status);
      res.setHeader('Content-Type', contentType);
      const contentLength = upstream.headers.get('content-length');
      const contentRange = upstream.headers.get('content-range');
      const acceptRanges = upstream.headers.get('accept-ranges');
      if (contentLength) res.setHeader('Content-Length', contentLength);
      if (contentRange) res.setHeader('Content-Range', contentRange);
      if (acceptRanges) res.setHeader('Accept-Ranges', acceptRanges);

      if (!upstream.body) {
        res.end();
        return;
      }
      const reader = upstream.body.getReader();
      req.on('close', () => {
        reader.cancel().catch(() => {});
      });
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        if (value) res.write(Buffer.from(value));
      }
      res.end();
    } catch (err) {
      res.status(502).json({
        error: err instanceof Error ? err.message : 'تعذر تمرير البث.',
      });
    }
  });

  app.get('/api/android/apk-info', (_req, res) => {
    const apk = resolveCurrentDebugApk();
    if (!apk) {
      res.json({ available: false, sizeBytes: 0, fileName: 'CifliX.apk', sha256: null });
      return;
    }
    res.json({
      available: true,
      sizeBytes: apk.sizeBytes,
      fileName: 'CifliX.apk',
      sha256: apk.sha256,
      downloadPath: '/download/CifliX.apk',
      stage1DownloadPath: '/download/CifliX-stage1.apk',
      relativePath: apk.relativePath,
    });
  });

  app.get(['/download/CifliX.apk', '/CifliX.apk', '/api/android/apk'], (req, res) => {
    const apk = resolveCurrentDebugApk();
    if (!apk) {
      res.status(404).json({
        error: 'ملف APK غير موجود حالياً.',
      });
      return;
    }
    res.setHeader('Content-Type', 'application/vnd.android.package-archive');
    res.setHeader('Content-Disposition', 'attachment; filename="CifliX.apk"');
    res.setHeader('Content-Length', String(apk.sizeBytes));
    res.setHeader('X-APK-SHA256', apk.sha256);
    res.setHeader('Cache-Control', 'no-store');
    if (req.method === 'HEAD') {
      res.status(200).end();
      return;
    }
    fs.createReadStream(apk.filePath).pipe(res);
  });

  app.get('/download/CifliX-stage1.apk', (req, res) => {
    const stage1Path = path.resolve(
      process.cwd(),
      '.backups/stage1_home_ui/CifliX-stage1-debug.apk'
    );
    if (!fs.existsSync(stage1Path)) {
      res.status(404).json({ error: 'نسخة المرحلة الأولى غير موجودة.' });
      return;
    }
    const stat = fs.statSync(stage1Path);
    res.setHeader('Content-Type', 'application/vnd.android.package-archive');
    res.setHeader('Content-Disposition', 'attachment; filename="CifliX-stage1.apk"');
    res.setHeader('Content-Length', String(stat.size));
    res.setHeader('Cache-Control', 'no-store');
    if (req.method === 'HEAD') {
      res.status(200).end();
      return;
    }
    fs.createReadStream(stage1Path).pipe(res);
  });

  app.get('/api/export/zip-info', (_req, res) => {
    try {
      const zip = buildProjectSourceZip();
      res.json({
        available: true,
        fileName: zip.fileName,
        sizeBytes: zip.sizeBytes,
        sha256: zip.sha256,
        fileCount: zip.fileCount,
        downloadPath: `/download/${zip.fileName}`,
      });
    } catch (err) {
      res.status(500).json({
        available: false,
        error: err instanceof Error ? err.message : 'تعذر تجهيز ملف ZIP للمشروع.',
      });
    }
  });

  app.get(['/download/CifliX-phase3-source.zip', '/download/CifliX-phase2-source.zip'], (req, res) => {
    try {
      const zip = buildProjectSourceZip();
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', `attachment; filename="${zip.fileName}"`);
      res.setHeader('Content-Length', String(zip.sizeBytes));
      res.setHeader('X-ZIP-SHA256', zip.sha256);
      res.setHeader('Cache-Control', 'no-store');
      if (req.method === 'HEAD') {
        res.status(200).end();
        return;
      }
      fs.createReadStream(zip.filePath).pipe(res);
    } catch (err) {
      res.status(500).json({
        error: err instanceof Error ? err.message : 'تعذر تصدير المشروع إلى ZIP.',
      });
    }
  });

  app.get('/api/android-source/files', (_req, res) => {
    const androidDir = path.resolve(process.cwd(), 'android');
    if (!fs.existsSync(androidDir)) {
      res.json({ files: [] });
      return;
    }
    const collected: Array<{ path: string; sizeBytes: number }> = [];
    const walk = (dir: string) => {
      for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        if (entry.name === '.gradle' || entry.name === 'intermediates' || entry.name === 'tmp') {
          continue;
        }
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) walk(full);
        else {
          collected.push({
            path: path.relative(process.cwd(), full),
            sizeBytes: fs.statSync(full).size,
          });
        }
      }
    };
    walk(androidDir);
    res.json({ files: collected });
  });

  if (process.env.NODE_ENV !== 'production') {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`CifliX stateless proxy & open-test server running on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start CifliX server:', err);
  process.exit(1);
});
