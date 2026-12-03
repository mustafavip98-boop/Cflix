import test from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {
  buildProjectSourceZip,
  collectSourceZipFiles,
  shouldIncludeInSourceZip,
} from './projectZip';

test('shouldIncludeInSourceZip keeps Android Phase 2 + GitHub Actions and filters heavy/secret paths', () => {
  assert.equal(
    shouldIncludeInSourceZip('android/app/src/main/java/com/ciflix/app/ui/detail/DetailScreen.kt'),
    true
  );
  assert.equal(
    shouldIncludeInSourceZip('android/app/src/main/java/com/ciflix/app/metadata/TmdbMetadataClient.kt'),
    true
  );
  assert.equal(shouldIncludeInSourceZip('.github/workflows/android-apk.yml'), true);
  assert.equal(shouldIncludeInSourceZip('android/gradlew'), true);
  assert.equal(shouldIncludeInSourceZip('.env.example'), true);

  assert.equal(shouldIncludeInSourceZip('node_modules/vite/index.js'), false);
  assert.equal(shouldIncludeInSourceZip('.backups/phase1_baseline/CifliX-phase1-debug.apk'), false);
  assert.equal(shouldIncludeInSourceZip('.exports/CifliX-phase2-source.zip'), false);
  assert.equal(shouldIncludeInSourceZip('.aistudio/state.json'), false);
  assert.equal(shouldIncludeInSourceZip('android/app/build/outputs/apk/debug/app-debug.apk'), false);
  assert.equal(shouldIncludeInSourceZip('.env'), false);
  assert.equal(shouldIncludeInSourceZip('android/local.properties'), false);
});

test('buildProjectSourceZip packages real workspace source files cleanly with gradlew +x bit', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'ciflix-zip-test-'));
  try {
    fs.mkdirSync(path.join(tmpDir, 'android'), { recursive: true });
    fs.mkdirSync(path.join(tmpDir, '.github/workflows'), { recursive: true });
    fs.mkdirSync(path.join(tmpDir, '.backups'), { recursive: true });
    fs.mkdirSync(path.join(tmpDir, 'node_modules/pkg'), { recursive: true });

    fs.writeFileSync(path.join(tmpDir, 'android/gradlew'), '#!/bin/sh\necho ok\n', { mode: 0o644 });
    fs.writeFileSync(path.join(tmpDir, '.github/workflows/android-apk.yml'), 'name: Build\n');
    fs.writeFileSync(path.join(tmpDir, '.backups/keep.apk'), 'binary');
    fs.writeFileSync(path.join(tmpDir, 'node_modules/pkg/index.js'), 'module.exports = 1;');

    const collected = collectSourceZipFiles(tmpDir);
    assert.deepEqual(collected, ['.github/workflows/android-apk.yml', 'android/gradlew']);

    const result = buildProjectSourceZip(tmpDir, 'test-export.zip');
    assert.equal(result.fileCount, 2);
    assert.ok(result.sizeBytes > 100);
    assert.match(result.sha256, /^[a-f0-9]{64}$/);
    assert.equal(fs.existsSync(result.filePath), true);

    const inspectOut = execFileSync(
      'python3',
      [
        '-c',
        'import json, sys, zipfile; zf = zipfile.ZipFile(sys.argv[1]); print(json.dumps({i.filename: (i.external_attr >> 16) & 0o777 for i in zf.infolist()}))',
        result.filePath,
      ],
      { encoding: 'utf8' }
    );
    const entries = JSON.parse(inspectOut) as Record<string, number>;
    assert.equal(entries['android/gradlew'], 0o755);
    assert.ok('.github/workflows/android-apk.yml' in entries);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
