import zlib from 'node:zlib';
import { CloudStreamCs3Inspection } from '../core/types';
import { assertSafeOutboundUrl } from './netGuard';

const MAX_CS3_BYTES = 12 * 1024 * 1024; // 12 MB safety cap
const MAX_UNCOMPRESSED_MANIFEST_BYTES = 512 * 1024;

interface ZipEntryMeta {
  fileName: string;
  compressionMethod: number;
  compressedSize: number;
  uncompressedSize: number;
  localHeaderOffset: number;
}

function parseZipCentralDirectory(buf: Buffer): ZipEntryMeta[] | null {
  // Locate End of Central Directory (0x06054b50) scanning backwards from the end
  const minOffset = Math.max(0, buf.length - 65557);
  let eocdOffset = -1;
  for (let i = buf.length - 22; i >= minOffset; i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) {
      eocdOffset = i;
      break;
    }
  }
  if (eocdOffset === -1) return null;

  const totalEntries = buf.readUInt16LE(eocdOffset + 10);
  const cdOffset = buf.readUInt32LE(eocdOffset + 16);
  if (cdOffset >= buf.length) return null;

  const entries: ZipEntryMeta[] = [];
  let cursor = cdOffset;
  for (let n = 0; n < totalEntries && cursor + 46 <= buf.length; n++) {
    if (buf.readUInt32LE(cursor) !== 0x02014b50) break;
    const compressionMethod = buf.readUInt16LE(cursor + 10);
    const compressedSize = buf.readUInt32LE(cursor + 20);
    const uncompressedSize = buf.readUInt32LE(cursor + 24);
    const fileNameLen = buf.readUInt16LE(cursor + 28);
    const extraLen = buf.readUInt16LE(cursor + 30);
    const commentLen = buf.readUInt16LE(cursor + 32);
    const localHeaderOffset = buf.readUInt32LE(cursor + 42);

    const nameEnd = cursor + 46 + fileNameLen;
    if (nameEnd > buf.length) break;
    const fileName = buf.subarray(cursor + 46, nameEnd).toString('utf8');

    entries.push({
      fileName,
      compressionMethod,
      compressedSize,
      uncompressedSize,
      localHeaderOffset,
    });

    cursor = nameEnd + extraLen + commentLen;
  }

  return entries;
}

function extractZipEntryBuffer(buf: Buffer, entry: ZipEntryMeta, maxBytes: number): Buffer | null {
  const lh = entry.localHeaderOffset;
  if (lh + 30 > buf.length || buf.readUInt32LE(lh) !== 0x04034b50) return null;
  if (entry.uncompressedSize > maxBytes) return null;

  const fnameLen = buf.readUInt16LE(lh + 26);
  const extraLen = buf.readUInt16LE(lh + 28);
  const dataStart = lh + 30 + fnameLen + extraLen;
  const dataEnd = dataStart + entry.compressedSize;
  if (dataEnd > buf.length) return null;

  const slice = buf.subarray(dataStart, dataEnd);
  if (entry.compressionMethod === 0) {
    return slice.subarray(0, maxBytes);
  }
  if (entry.compressionMethod === 8) {
    return zlib.inflateRawSync(slice, { maxOutputLength: maxBytes });
  }
  return null;
}

export interface Cs3ServerInspectionResponse {
  inspection: CloudStreamCs3Inspection;
  jsonPayload?: unknown;
}

/**
 * Safely fetches and inspects a CloudStream `.cs3` archive or compatible manifest URL in memory.
 * NEVER executes bytecode, scripts, or DEX files and NEVER writes downloaded artifacts to disk.
 */
export async function inspectCloudStreamPluginBinary(
  rawUrl: string
): Promise<Cs3ServerInspectionResponse> {
  const parsed = await assertSafeOutboundUrl(rawUrl);
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 14000);

  try {
    const res = await fetch(parsed.toString(), {
      signal: controller.signal,
      headers: {
        'User-Agent': 'CifliX-CloudStreamInspector/1.0',
        Accept: '*/*',
      },
    });

    if (!res.ok) {
      throw new Error(`تعذر تحميل ملف الإضافة (HTTP ${res.status}).`);
    }

    const declaredLength = Number(res.headers.get('content-length') ?? 0);
    if (declaredLength > MAX_CS3_BYTES) {
      throw new Error('حجم ملف الإضافة يتجاوز الحد الآمن المسموح (12 MB).');
    }

    const arrayBuf = await res.arrayBuffer();
    const buf = Buffer.from(arrayBuf);
    if (buf.length > MAX_CS3_BYTES) {
      throw new Error('حجم ملف الإضافة المستلم يتجاوز الحد الآمن (12 MB).');
    }

    // Check if ZIP archive (`PK\x03\x04`)
    const isZip = buf.length >= 4 && buf.readUInt32LE(0) === 0x04034b50;

    if (!isZip) {
      // Check if it's actually a JSON HTTP-compatible plugin descriptor
      const text = buf.toString('utf8').trim();
      if (text.startsWith('{') || text.startsWith('[')) {
        try {
          const jsonPayload = JSON.parse(text);
          return {
            jsonPayload,
            inspection: {
              isZipArchive: false,
              hasManifest: true,
              hasClassesDex: false,
              entries: ['manifest.json'],
              actualSizeBytes: buf.length,
              runtimeSupportedInWeb: true,
              reason: 'ملف JSON متوافق قابل للقراءة عبر HTTP.',
            },
          };
        } catch {
          // Fall through as unrecognized binary
        }
      }

      return {
        inspection: {
          isZipArchive: false,
          hasManifest: false,
          hasClassesDex: false,
          entries: [],
          actualSizeBytes: buf.length,
          runtimeSupportedInWeb: false,
          reason: 'الملف المحمّل ليس أرشيف .cs3 صالحاً ولا ملف JSON متوافقاً.',
        },
      };
    }

    const entries = parseZipCentralDirectory(buf) ?? [];
    const entryNames = entries.map((e) => e.fileName);

    const manifestEntry = entries.find(
      (e) => e.fileName === 'manifest.json' || e.fileName.endsWith('/manifest.json')
    );
    const dexEntry = entries.find(
      (e) => e.fileName === 'classes.dex' || e.fileName.endsWith('.dex')
    );

    let pluginClassName: string | undefined;
    let requiresResources: boolean | undefined;
    let manifestName: string | undefined;
    let manifestVersion: number | undefined;

    if (manifestEntry) {
      try {
        const manifestBuf = extractZipEntryBuffer(
          buf,
          manifestEntry,
          MAX_UNCOMPRESSED_MANIFEST_BYTES
        );
        if (manifestBuf) {
          const parsedManifest = JSON.parse(manifestBuf.toString('utf8')) as Record<
            string,
            unknown
          >;
          if (typeof parsedManifest.pluginClassName === 'string') {
            pluginClassName = parsedManifest.pluginClassName;
          }
          if (typeof parsedManifest.requiresResources === 'boolean') {
            requiresResources = parsedManifest.requiresResources;
          }
          if (typeof parsedManifest.name === 'string') {
            manifestName = parsedManifest.name;
          }
          if (typeof parsedManifest.version === 'number') {
            manifestVersion = parsedManifest.version;
          }
        }
      } catch {
        // Malformed manifest inside .cs3; keep honest diagnostics
      }
    }

    let dexMagic: string | undefined;
    if (dexEntry) {
      try {
        // Inspect up to 4MB max just to verify Dalvik magic header ("dex\n035") safely
        const dexBuf = extractZipEntryBuffer(buf, dexEntry, 4 * 1024 * 1024);
        if (dexBuf && dexBuf.length >= 8) {
          const rawHeader = dexBuf.subarray(0, 8).toString('ascii');
          if (rawHeader.startsWith('dex\n')) {
            dexMagic = rawHeader.replace(/\n/g, '\\n').replace(/\0/g, '').trim();
          }
        }
      } catch {
        dexMagic = 'dex (compressed)';
      }
    }

    const hasClassesDex = Boolean(dexEntry);
    const classNote = pluginClassName ? ` (${pluginClassName})` : '';
    const reason = hasClassesDex
      ? `حزمة .cs3 مترجمة بلغة Kotlin/Android Dalvik DEX${classNote}. لا يمكن تشغيل شيفرات DEX داخل المتصفح/Node.js، وتتطلب محرك Android CloudStream متوافق مع MainAPI.`
      : 'أرشيف .cs3 لا يحتوي على نقاط HTTP قابلة للتشغيل في هذه البيئة.';

    return {
      inspection: {
        isZipArchive: true,
        hasManifest: Boolean(manifestEntry),
        hasClassesDex,
        dexMagic,
        pluginClassName,
        requiresResources,
        manifestName,
        manifestVersion,
        entries: entryNames.slice(0, 30),
        actualSizeBytes: buf.length,
        runtimeSupportedInWeb: false,
        reason,
      },
    };
  } finally {
    clearTimeout(timer);
  }
}
