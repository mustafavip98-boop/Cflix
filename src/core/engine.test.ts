import assert from 'node:assert/strict';
import test from 'node:test';
import { buildHomeSections } from './catalogClassifier';
import {
  evaluateCloudStreamInspection,
  formatCloudStreamLanguage,
  formatCloudStreamTvType,
  parseCloudStreamPluginsList,
  parseCloudStreamRepositoryManifest,
} from './cloudstreamAdapter';
import {
  detectSourceProtocol,
  isCinemetaManifest,
  normalizeMediaItemRecord,
  parseCloudStreamRepoSource,
  parseJsonSource,
  parseNuvioAddonManifest,
  parseNuvioRepositoryManifest,
} from './protocols';
import {
  classifyStreamContainer,
  deduplicateMediaItems,
  getNetworkProfile,
  isHtmlResponse,
  redactSensitiveData,
  selectAdaptiveQualityForNetwork,
} from './resolver';
import { MediaItem } from './types';

test('Nuvio Addon Protocol detects catalogs, search, meta, and stream independently', () => {
  const manifest = {
    id: 'org.test.nuvio.addon',
    name: 'Nuvio Cinema Addon',
    version: '1.2.0',
    resources: ['catalog', 'meta', 'stream'],
    types: ['movie', 'series'],
    catalogs: [
      {
        id: 'movies-latest',
        type: 'movie',
        name: 'أحدث الأفلام',
        extra: [{ name: 'skip' }, { name: 'search' }],
      },
      {
        id: 'series-latest',
        type: 'series',
        name: 'أحدث المسلسلات',
      },
    ],
    endpoints: {
      search: 'https://cdn.example.com/search?q={query}',
    },
  };
  assert.equal(detectSourceProtocol(manifest), 'nuvio_addon');
  const parsed = parseNuvioAddonManifest(manifest, 'https://cdn.example.com/manifest.json');
  assert.equal(parsed.protocol, 'nuvio_addon');
  assert.equal(parsed.catalogs.length, 2);
  assert.equal(parsed.capabilities.supportsCatalog, true);
  assert.equal(parsed.capabilities.supportsSearch, true);
  assert.equal(parsed.capabilities.supportsMeta, true);
  assert.equal(parsed.capabilities.supportsStream, true);
  assert.equal(parsed.capabilities.isMetadataOnly, false);
});

test('Nuvio Plugin Repository Protocol stays strictly separated and excludes Cinemeta from streaming', () => {
  const repoManifest = {
    id: 'org.test.repo',
    name: 'Nuvio Test Repository',
    pluginType: 'repository',
    plugins: [
      {
        id: 'com.linvo.cinemeta',
        name: 'Cinemeta',
        resources: ['catalog', 'meta', 'stream'],
        catalogs: [{ id: 'top', type: 'movie', name: 'Top Movies' }],
        endpoints: { stream: 'https://v3-cinemeta.strem.io/stream/{type}/{id}.json' },
      },
      {
        id: 'org.real.stream.addon',
        name: 'Real HTTP Stream Addon',
        resources: ['catalog', 'stream'],
        baseUrl: 'https://stream-addon.example.com',
      },
    ],
  };

  assert.equal(detectSourceProtocol(repoManifest), 'nuvio_repo');
  const parsed = parseNuvioRepositoryManifest(repoManifest, 'https://repo.example.com/repo.json');
  assert.equal(parsed.protocol, 'nuvio_repo');
  assert.equal(parsed.subPlugins?.length, 2);

  const cinemeta = parsed.subPlugins?.find((p) => p.id === 'com.linvo.cinemeta');
  const realAddon = parsed.subPlugins?.find((p) => p.id === 'org.real.stream.addon');
  assert.equal(cinemeta?.isMetadataOnly, true);
  assert.equal(cinemeta?.supportsStream, false);
  assert.equal(realAddon?.supportsStream, true);
});

test('Cinemeta standalone manifest is always treated as metadata-only and never a stream source', () => {
  assert.equal(isCinemetaManifest('com.linvo.cinemeta', 'Cinemeta', 'https://v3-cinemeta.strem.io/manifest.json'), true);
  const parsed = parseNuvioAddonManifest(
    {
      id: 'com.linvo.cinemeta',
      name: 'Cinemeta',
      resources: ['catalog', 'meta', 'stream'],
      catalogs: [{ id: 'top', type: 'movie', name: 'Popular' }],
    },
    'https://v3-cinemeta.strem.io/manifest.json'
  );
  assert.equal(parsed.capabilities.supportsStream, false);
  assert.equal(parsed.capabilities.isMetadataOnly, true);
});

test('Nuvio unsafe script-only provider is blocked cleanly without crashing', () => {
  const scriptProvider = {
    id: 'org.test.unsafe',
    name: 'Script Provider',
    engine: 'nuvio',
    providers: [{ id: 'p1', scriptUrl: 'https://evil.example.com/run.js' }],
  };
  const parsed = parseNuvioAddonManifest(scriptProvider, 'https://example.com/nuvio.json');
  assert.equal(parsed.capabilities.supportsStream, false);
  assert.ok(parsed.capabilities.runtimeConstraint?.includes('حظر'));
});

test('JSON Source parser resolves relative poster URLs, movies, series seasons/episodes, and direct streams', () => {
  const jsonSource = {
    id: 'org.test.json',
    name: 'Open Movies JSON',
    movies: [
      {
        id: 'mov-1',
        title: 'Sintel',
        year: 2010,
        rating: 7.6,
        popularity: 91,
        genres: ['Adventure'],
        poster: '/posters/sintel.jpg',
        backdrop: 'backdrops/sintel.jpg',
        streams: [
          {
            name: 'Mux HLS',
            url: 'https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8',
            headers: { Referer: 'https://player.example.com/' },
          },
        ],
      },
    ],
    series: [
      {
        id: 'ser-1',
        title: 'Open Series',
        year: 2020,
        genres: ['Sci-Fi'],
        seasons: [
          {
            season: 1,
            episodes: [
              {
                id: 'ser-1:1:1',
                episode: 1,
                title: 'الحلقة 1',
                streamUrl: 'https://media.w3.org/2010/05/sintel/trailer.mp4',
              },
            ],
          },
        ],
      },
    ],
  };

  assert.equal(detectSourceProtocol(jsonSource), 'json');
  const parsed = parseJsonSource(jsonSource, 'https://example.com/feeds/source.json');
  assert.equal(parsed.capabilities.supportsCatalog, true);
  assert.equal(parsed.capabilities.supportsStream, true);
  assert.equal(parsed.inlineItems?.length, 2);

  const movie = parsed.inlineItems?.find((i) => i.type === 'movie');
  assert.equal(movie?.poster, '/posters/sintel.jpg');
  assert.equal(movie?.backdrop, 'https://example.com/feeds/backdrops/sintel.jpg');

  const series = parsed.inlineItems?.find((i) => i.type === 'series');
  assert.equal(series?.seasons?.[0].episodes[0].streams?.[0].container, 'mp4');
});

test('Arbitrary plain JSON without media items or endpoints is marked non-runnable', () => {
  const arbitrary = { foo: 'bar', count: 12 };
  const parsed = parseJsonSource(arbitrary, 'https://example.com/random.json');
  assert.equal(parsed.capabilities.runnable, false);
  assert.equal(parsed.capabilities.supportsCatalog, false);
  assert.equal(parsed.capabilities.supportsStream, false);
});

test('Resolver rejects HTML pages and selects 360p/480p safely under weak-network profiles', () => {
  assert.equal(isHtmlResponse('text/html; charset=utf-8', '<html>...</html>'), true);
  assert.equal(isHtmlResponse('application/octet-stream', '<!DOCTYPE html><html>'), true);
  assert.equal(classifyStreamContainer('https://cdn.example.com/page', 'text/html'), 'html_rejected');
  assert.equal(classifyStreamContainer('https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8'), 'hls');
  assert.equal(classifyStreamContainer('https://cdn.example.com/manifest.mpd'), 'dash');
  assert.equal(classifyStreamContainer('https://media.w3.org/2010/05/sintel/trailer.mp4'), 'mp4');

  const levels = [
    { index: 0, height: 240, bitrate: 350_000 },
    { index: 1, height: 360, bitrate: 700_000 },
    { index: 2, height: 480, bitrate: 1_200_000 },
    { index: 3, height: 720, bitrate: 2_500_000 },
    { index: 4, height: 1080, bitrate: 5_000_000 },
  ];
  assert.equal(selectAdaptiveQualityForNetwork(levels, getNetworkProfile('low')), 1);
  assert.equal(selectAdaptiveQualityForNetwork(levels, getNetworkProfile('medium')), 2);
  assert.equal(selectAdaptiveQualityForNetwork(levels, getNetworkProfile('high')), 3);
  assert.equal(selectAdaptiveQualityForNetwork(levels, getNetworkProfile('auto')), -1);
});

test('Deduplication retains matchingSources and HomeSections generates all 6 cinema sections', () => {
  const itemA = normalizeMediaItemRecord(
    { id: 'tt001', title: 'Test Movie', year: 2024, genres: ['Action'] },
    'p1',
    'Cinemeta Metadata',
    'nuvio_addon'
  )!;
  const itemB = normalizeMediaItemRecord(
    {
      id: 'tt001',
      title: 'Test Movie',
      year: 2024,
      rating: 8.5,
      popularity: 120,
      poster: 'https://img.example.com/p.jpg',
      backdrop: 'https://img.example.com/b.jpg',
      description: 'Detailed plot',
      genres: ['Action', 'Sci-Fi'],
    },
    'p2',
    'Stream Addon B',
    'json'
  )!;

  const seriesItem = normalizeMediaItemRecord(
    { id: 'tt002', type: 'series', title: 'Test Series', year: 2025, genres: ['Sci-Fi'] },
    'p2',
    'Stream Addon B',
    'json'
  )!;

  const deduped: MediaItem[] = deduplicateMediaItems(
    [itemA, itemB, seriesItem],
    new Set(['p2'])
  );
  assert.equal(deduped.length, 2);
  const mergedMovie = deduped.find((d) => d.id === 'tt001')!;
  assert.equal(mergedMovie.pluginName, 'Stream Addon B');
  assert.equal(mergedMovie.matchingSources?.length, 2);

  const sections = buildHomeSections(deduped, [], [seriesItem]);
  assert.equal(sections.featured?.id, 'tt001');
  assert.equal(sections.latestMovies.length, 1);
  assert.equal(sections.latestSeries.length, 1);
  assert.equal(sections.mostWatched.length, 2);
  assert.equal(sections.categories.length, 2);
  assert.equal(sections.recommended.length, 2);

  const redacted = redactSensitiveData('GET https://x.test/s?token=secret99&key=abc Bearer xyz123');
  assert.equal(redacted.includes('secret99'), false);
  assert.equal(redacted.includes('xyz123'), false);
});

test('CloudStream Repository repo.json is strictly classified as cloudstream_repo and never json', () => {
  const csRepoJson = {
    name: 'CS-AR',
    description: 'اضافات عربية لكلاود ستريم',
    iconUrl: 'https://raw.githubusercontent.com/mo7AmMeD64/cs-ar/main/repo/icon.png',
    manifestVersion: 1,
    pluginLists: [
      'https://raw.githubusercontent.com/mo7AmMeD64/cs-ar/main/repo/plugins.json',
    ],
  };

  assert.equal(detectSourceProtocol(csRepoJson), 'cloudstream_repo');

  const parsed = parseCloudStreamRepoSource(
    csRepoJson,
    'https://raw.githubusercontent.com/mo7AmMeD64/cs-cinemana/main/repo/repo.json'
  );
  assert.equal(parsed.protocol, 'cloudstream_repo');
  assert.equal(parsed.name, 'CS-AR');
  assert.equal(parsed.cloudstreamManifestVersion, 1);
  assert.deepEqual(parsed.cloudstreamPluginLists, [
    'https://raw.githubusercontent.com/mo7AmMeD64/cs-ar/main/repo/plugins.json',
  ]);
  assert.equal(parsed.capabilities.supportsCatalog, false);
  assert.equal(parsed.capabilities.supportsStream, false);

  const repoMeta = parseCloudStreamRepositoryManifest(
    csRepoJson,
    'https://raw.githubusercontent.com/mo7AmMeD64/cs-cinemana/main/repo/repo.json'
  );
  assert.equal(repoMeta.pluginLists.length, 1);
});

test('CloudStream plugins.json parser extracts plugin metadata and rejects fake execution for .cs3 DEX', () => {
  const pluginsListJson = [
    {
      iconUrl: 'https://example.com/icon.jpg',
      apiVersion: 1,
      repositoryUrl: 'https://github.com/mo7AmMeD64/cs-ar',
      fileSize: 53774,
      status: 1,
      language: 'ar',
      authors: ['mo7AmMeD64'],
      tvTypes: ['Movie', 'TvSeries', 'Anime'],
      version: 5,
      internalName: 'ShabakatyCinemana',
      url: 'https://raw.githubusercontent.com/mo7AmMeD64/cs-ar/main/repo/ShabakatyCinemana.cs3',
      name: 'Shabakaty Cinemana',
    },
    {
      name: 'Broken JS URL Plugin',
      url: 'javascript:alert(1)',
      internalName: 'Evil',
    },
  ];

  const parsed = parseCloudStreamPluginsList(
    pluginsListJson,
    'https://raw.githubusercontent.com/mo7AmMeD64/cs-ar/main/repo/plugins.json'
  );
  assert.equal(parsed.length, 1);
  assert.equal(parsed[0].name, 'Shabakaty Cinemana');
  assert.equal(parsed[0].internalName, 'ShabakatyCinemana');
  assert.equal(parsed[0].version, '5');
  assert.equal(parsed[0].language, 'ar');
  assert.deepEqual(parsed[0].tvTypes, ['Movie', 'TvSeries', 'Anime']);
  assert.equal(formatCloudStreamTvType('TvSeries'), 'مسلسلات');
  assert.equal(formatCloudStreamLanguage('ar'), 'العربية (ar)');

  const dexEval = evaluateCloudStreamInspection({
    isZipArchive: true,
    hasManifest: true,
    hasClassesDex: true,
    dexMagic: 'dex\\n035',
    pluginClassName: 'com.cinemana.CinemanaPlugin',
    entries: ['manifest.json', 'classes.dex'],
    actualSizeBytes: 53774,
    runtimeSupportedInWeb: false,
    reason: 'حزمة .cs3 مترجمة لبيئة Android Dalvik DEX',
  });
  assert.equal(dexEval.compatibilityStatus, 'requires_android_cs_runtime');
  assert.equal(dexEval.installed, false);

  const httpEval = evaluateCloudStreamInspection(
    {
      isZipArchive: false,
      hasManifest: true,
      hasClassesDex: false,
      entries: ['manifest.json'],
      actualSizeBytes: 512,
      runtimeSupportedInWeb: true,
      reason: 'JSON متوافق',
    },
    {
      endpoints: { stream: 'https://example.com/stream/{type}/{id}.json' },
      catalogs: [{ id: 'movies', type: 'movie', name: 'Movies' }],
    }
  );
  assert.equal(httpEval.compatibilityStatus, 'compatible_http');
  assert.equal(httpEval.installed, true);
});

