import dns from 'node:dns/promises';
import net from 'node:net';

export function isInternalTestAddonPath(rawUrl: string): boolean {
  const trimmed = rawUrl.trim();
  return (
    trimmed.startsWith('/api/test-addon/') ||
    trimmed === '/api/test-addon' ||
    /^ciflix:\/\/test-addon(\/|$)/i.test(trimmed)
  );
}

function isPrivateOrBlockedIp(ip: string): boolean {
  if (net.isIPv4(ip)) {
    const parts = ip.split('.').map(Number);
    if (parts.length !== 4 || parts.some((n) => Number.isNaN(n))) return true;
    const [a, b] = parts;
    if (a === 0) return true;
    if (a === 10) return true;
    if (a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
    if (a >= 224) return true;
    return false;
  }
  if (net.isIPv6(ip)) {
    const lower = ip.toLowerCase();
    if (lower === '::1' || lower === '::') return true;
    if (lower.startsWith('fc') || lower.startsWith('fd')) return true;
    if (lower.startsWith('fe80:')) return true;
    if (lower.startsWith('::ffff:')) {
      return isPrivateOrBlockedIp(lower.slice(7));
    }
    return false;
  }
  return true;
}

export async function assertSafeOutboundUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl.trim());
  } catch {
    throw new Error('الرابط المدخل غير صالح.');
  }

  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('يُسمح فقط ببروتوكولات HTTP و HTTPS.');
  }

  const host = parsed.hostname.toLowerCase();
  if (
    host === 'localhost' ||
    host.endsWith('.localhost') ||
    host.endsWith('.local') ||
    host === 'metadata.google.internal'
  ) {
    throw new Error('تم حظر الاتصال بالعناوين المحلية أو عناوين البيانات الوصفية الداخلية.');
  }

  if (net.isIP(host)) {
    if (isPrivateOrBlockedIp(host)) {
      throw new Error('تم حظر الاتصال بعناوين الشبكة الخاصة أو المحلية.');
    }
    return parsed;
  }

  try {
    const records = await dns.lookup(host, { all: true });
    if (records.length === 0) {
      throw new Error('تعذر حل اسم النطاق (DNS).');
    }
    for (const rec of records) {
      if (isPrivateOrBlockedIp(rec.address)) {
        throw new Error('تم حظر النطاق لأنه يشير إلى عنوان شبكة خاص أو داخلي.');
      }
    }
  } catch (err) {
    if (err instanceof Error && err.message.includes('تم حظر')) {
      throw err;
    }
    throw new Error(`فشل فحص DNS للنطاق: ${host}`);
  }

  return parsed;
}
