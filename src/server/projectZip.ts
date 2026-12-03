import { execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

export interface ProjectZipDescriptor {
  filePath: string;
  fileName: string;
  sizeBytes: number;
  sha256: string;
  fileCount: number;
}

const EXCLUDED_DIRS = new Set([
  'node_modules',
  '.backups',
  '.exports',
  '.aistudio',
  '.git',
  '.gradle',
  '.playwright-cli',
  'dist',
  'build',
  'intermediates',
  '__pycache__',
]);

const EXCLUDED_EXTS = new Set(['.apk', '.aab', '.jks', '.keystore']);

export function shouldIncludeInSourceZip(relativePosixPath: string): boolean {
  const normalized = relativePosixPath.replace(/\\/g, '/').replace(/^\/+/, '');
  if (!normalized || normalized === '.') return false;
  if (normalized.startsWith('public/assets/aistudio/')) return false;

  const parts = normalized.split('/');
  for (const part of parts.slice(0, -1)) {
    if (EXCLUDED_DIRS.has(part)) return false;
  }
  const baseName = parts[parts.length - 1];
  if (EXCLUDED_DIRS.has(baseName)) return false;
  if (baseName.startsWith('.env') && baseName !== '.env.example') return false;
  if (baseName === 'keystore.properties' || baseName === 'local.properties') return false;

  const dotIdx = baseName.lastIndexOf('.');
  if (dotIdx >= 0) {
    const ext = baseName.slice(dotIdx).toLowerCase();
    if (EXCLUDED_EXTS.has(ext)) return false;
  }
  return true;
}

export function collectSourceZipFiles(rootDir: string): string[] {
  const files: string[] = [];

  const walk = (dir: string) => {
    const entries = fs.readdirSync(dir, { withFileTypes: true });
    for (const entry of entries) {
      const fullPath = path.join(dir, entry.name);
      const relPosix = path.relative(rootDir, fullPath).split(path.sep).join('/');
      if (entry.isDirectory()) {
        if (!EXCLUDED_DIRS.has(entry.name)) {
          walk(fullPath);
        }
      } else if (entry.isFile() && shouldIncludeInSourceZip(relPosix)) {
        files.push(relPosix);
      }
    }
  };

  walk(rootDir);
  files.sort();
  return files;
}

export function buildProjectSourceZip(
  rootDir = process.cwd(),
  fileName = 'CifliX-phase3-source.zip'
): ProjectZipDescriptor {
  const exportDir = path.join(rootDir, '.exports');
  fs.mkdirSync(exportDir, { recursive: true });
  const zipPath = path.join(exportDir, fileName);
  const tempZipPath = path.join(exportDir, `${fileName}.tmp`);
  const files = collectSourceZipFiles(rootDir);

  const pythonScript = `
import json, os, stat, sys, zipfile

root_dir = sys.argv[1]
out_zip = sys.argv[2]
files = json.loads(sys.stdin.read())

with zipfile.ZipFile(out_zip, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
    for rel in files:
        full = os.path.join(root_dir, rel)
        st = os.stat(full)
        info = zipfile.ZipInfo.from_file(full, rel)
        mode = stat.S_IMODE(st.st_mode)
        if rel.endswith('gradlew') or rel.endswith('.sh'):
            mode = 0o755
        info.external_attr = (stat.S_IFREG | mode) << 16
        with open(full, 'rb') as fp:
            zf.writestr(info, fp.read(), compress_type=zipfile.ZIP_DEFLATED)
`;

  execFileSync('python3', ['-c', pythonScript, rootDir, tempZipPath], {
    input: JSON.stringify(files),
    stdio: ['pipe', 'pipe', 'pipe'],
  });

  fs.renameSync(tempZipPath, zipPath);
  const buffer = fs.readFileSync(zipPath);
  const sha256 = crypto.createHash('sha256').update(buffer).digest('hex');

  return {
    filePath: zipPath,
    fileName,
    sizeBytes: buffer.byteLength,
    sha256,
    fileCount: files.length,
  };
}
