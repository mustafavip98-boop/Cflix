# CifliX — مشغل سينمائي مفتوح المصدر (Nuvio · CloudStream Repo · JSON)

**CifliX** تطبيق مفتوح المصدر ومستقل تماماً لمشاهدة الأفلام والمسلسلات عبر الإضافات التي يضيفها المستخدم بنفسه، مع تخزين محلي كامل على الجهاز دون أي خادم مركزي أو حسابات أو لوحة إدارة.

## البروتوكولات المدعومة (بمحولات مستقلة لكل نوع)
1. **Nuvio Addon Protocol (`nuvio_addon`)**: يدعم جميع الكتالوجات المعلنة مع الصفحات المتعددة، البحث، التفاصيل (`meta`)، استخراج البث (`stream`)، والترجمات (`subtitles`).
2. **Nuvio Plugin Repository Protocol (`nuvio_repo`)**: يفحص المستودعات ويستخرج الإضافات الفرعية بشكل مستقل مع عزل أي وحدة معطلة.
3. **CloudStream Repository (`cloudstream_repo`)**: يكتشف ملفات `repo.json` عبر `manifestVersion` و`pluginLists`، يحمّل قوائم `plugins.json`، ويعرض الإضافات المتاحة في صفحة مستقلة، مع فحص حقيقي لملفات `.cs3` (ZIP/Dalvik DEX) والإبلاغ الصادق عند تطلب بيئة Android CloudStream.
4. **JSON Sources (`json`)**: مصادر JSON الموثقة التي تحتوي على `items` / `movies` / `series` أو `endpoints`.

> **عزل البيانات الوصفية عن مصادر البث:** الإضافات المخصصة للبيانات الوصفية فقط (مثل `Cinemeta`) تُستخدم في عرض القوائم والتفاصيل ولا تُدرج أبداً كمصادر تشغيل فيديو.

## البنية المعمارية
- `src/core/protocols.ts` + `src/core/cloudstreamAdapter.ts`: محولات منفصلة للبروتوكولات الأربعة وحل الروابط النسبية للصور والوسائط.
- `src/server/cs3Inspector.ts` + `POST /api/cloudstream/inspect-cs3`: فحص آمن في الذاكرة لأرشيفات `.cs3` (`manifest.json` و`classes.dex`) دون تنفيذ شيفرات غير موثوقة.
- `src/engines/pluginManager.ts`: إدارة الإضافات والتحقق الحقيقي من الكتالوجات عند الإضافة والتحديث.
- `src/components/CloudStreamRepoView.tsx`: صفحة مستقلة لاستعراض إضافات مستودع CloudStream وتصفيتها وفحص توافقها.
- `src/engines/catalogEngine.ts`: جلب جميع الكتالوجات بالتوازي مع عزل الأخطاء والذاكرة المؤقتة وصفحات `عرض المزيد`.
- `src/engines/metadataEngine.ts`: استرجاع التفاصيل والمواسم والحلقات.
- `src/engines/streamResolver.ts`: استخراج وفحص روابط البث عبر كافة الإضافات الداعمة بالتوازي.
- `src/engines/imageCache.ts` + `/api/images/proxy`: تحميل وتخزين مؤقت للصور مع معالجة CORS.
- `src/components/VideoPlayerModal.tsx`: مشغل عرض سينمائي متكامل (شريط مخفي تلقائياً، تبديل الجودة والشبكة الضعيفة `360p/480p`، الترجمة `.srt/.vtt`، الصوت، السرعة، قفل الشاشة، اختصارات الكيبورد والريموت).
- `/android`: نسخة Android الأصلية (Kotlin + Jetpack Compose + Material 3 + Media3 ExoPlayer + Coil 3 + Room + Hilt).

## أمثلة الصيغ المدعومة

### 1. Nuvio Addon Manifest
```json
{
  "id": "org.example.addon",
  "name": "إضافة أفلام ومسلسلات",
  "version": "1.0.0",
  "resources": ["catalog", "meta", "stream"],
  "types": ["movie", "series"],
  "catalogs": [
    {
      "id": "movies",
      "type": "movie",
      "name": "أحدث الأفلام",
      "endpoint": "https://example.com/catalog/movie/movies.json?page={page}"
    }
  ],
  "endpoints": {
    "meta": "https://example.com/meta/{type}/{id}.json",
    "stream": "https://example.com/stream/{type}/{id}.json"
  }
}
```

### 2. Nuvio Plugin Repository
```json
{
  "id": "org.example.repo",
  "name": "مستودع Nuvio",
  "pluginType": "repository",
  "plugins": [
    {
      "id": "provider-1",
      "name": "مزود البث",
      "manifestUrl": "https://example.com/addon/manifest.json"
    }
  ]
}
```

### 3. Documented JSON Source
```json
{
  "id": "org.example.json",
  "name": "مصدر JSON المباشر",
  "version": "1.0.0",
  "movies": [
    {
      "id": "mov-1",
      "title": "اسم الفيلم",
      "year": 2024,
      "rating": 8.1,
      "genres": ["أكشن", "خيال علمي"],
      "poster": "https://example.com/poster.jpg",
      "streams": [
        {
          "name": "HLS ABR",
          "url": "https://example.com/video/master.m3u8"
        }
      ]
    }
  ]
}
```

## التشغيل والاختبار
```bash
npm install
npx --yes tsx --test src/core/engine.test.ts
npm run dev
```

## بناء نسخة Android الأصلية (APK)
يتطلب بناء ملف `.apk` فتح مجلد `/android` في **Android Studio** مع JDK 17 وAndroid SDK 35 ثم تشغيل `./gradlew assembleRelease`.
