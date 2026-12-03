# CifliX CloudStream (CS3) Compatibility Engine

يوثق هذا الملف بنية محرك التوافق الأصلي لـ CloudStream داخل **CifliX** وإصدارات الواجهات المدعومة والفروقات الأمنية والتشغيلية.

## 1. إصدارات CloudStream المدعومة
- **API Version**: `apiVersion = 1` (تنسيق حزم `.cs3` القياسي المحتوي على `manifest.json` و`classes.dex`).
- **تنسيق المستودع**: `repo.json` (`manifestVersion`, `pluginLists`, `name`, `description`, `iconUrl`) و`plugins.json` (`internalName`, `name`, `version`, `apiVersion`, `language`, `tvTypes`, `iconUrl`, `url`, `fileSize`, `status`, `authors`).
- **أنواع DEX المدعومة**: `dex\n035\x00` حتى `041`.
- **حالة الموارد المجمعة (`requiresResources`)**: الحزم التي تعتمد على `requiresResources = true` مع `resources.arsc` تُصنّف غير متوافقة في وضع العزل الحالي لأن الموارد لا تُدمج في سياق التطبيق المضيف.

## 2. الواجهات والنماذج المنفّذة (`com.lagradost.*`)
| الحزمة | الأصناف والواجهات المدعومة |
| --- | --- |
| `com.lagradost.cloudstream3.plugins` | `@CloudstreamPlugin`, `BasePlugin` (`registerMainAPI`, `registerExtractorAPI`, `load`, `beforeUnload`, `Manifest`), `Plugin` (`load(Context)`) |
| `com.lagradost.cloudstream3` | `MainAPI` (`getMainPage`, `search`, `quickSearch`, `load`, `loadLinks`, `fixUrl`, `fixUrlNull`), `APIHolder`, `TvType`, `ShowStatus`, `DubStatus`, `Score`, `SearchResponse` (`MovieSearchResponse`, `TvSeriesSearchResponse`, `AnimeSearchResponse`, `LiveSearchResponse`, `TorrentSearchResponse`), `LoadResponse` (`MovieLoadResponse`, `TvSeriesLoadResponse`, `AnimeLoadResponse`, `LoadResponse.Companion`), `Episode`, `SubtitleFile`, `HomePageList`, `HomePageResponse`, `MainPageData`, `MainPageRequest`, `Actor`, `ActorData`, `ActorRole`, `ErrorLoadingException`, `USER_AGENT` |
| `com.lagradost.cloudstream3` (`MainActivityKt` / `ParCollectionsKt`) | `app`, `insecureApp` (بفحص TLS مُفعّل), `amap`, `amapIndexed`, `apmap`, `argamap`, `runAllAsync` |
| `com.lagradost.cloudstream3.utils` | `ExtractorApi`, `ExtractorLink`, `ExtractorLinkType`, `Qualities`, `AudioFile`, `newExtractorLink`, `loadExtractor`, `extractorApis`, `M3u8Helper`, `Coroutines`, `AppUtils` (`parseJson`, `toJson`, `tryParseJson`) |
| `com.lagradost.nicehttp` | `Requests` (`get`, `post`, `head`, `put`, `delete`, `custom`), `NiceResponse` (`text`, `textLarge`, `document`, `parsed`, `parsedSafe`, `headers`, `cookies`, `code`, `url`), `ResponseParser`, `RequestBodyTypes` |
| `com.lagradost.cloudstream3.network` & `com.lagradost.api` | `CloudflareKiller` (معترض قياسي لـ User-Agent دون تجاوز أنظمة الحماية), `Log` (مع تنقيح البيانات الحساسة) |
| اعتماديات AndroidX لإضافات CS3 (مثل `ShabakatyCinemana.cs3`) | `FragmentActivity` (بدلاً من `ComponentActivity` في `MainActivity`)، و`androidx.fragment:fragment-ktx`، و`androidx.preference:preference-ktx`، و`com.google.android.material:material` (`BottomSheetDialogFragment` / `PreferenceFragmentCompat`) مع قواعد ProGuard `-keep` لإبقاء كامل واجهات التوافق في إصدار Release |

## 3. الفروقات الموثّقة والحدود الأمنية الصريحة
1. **عدم تعطيل TLS**: الخاصية `insecureApp` و`verify = false` تبقى محمية بتحقق الشهادات القياسي في Android لحماية المستخدم من هجمات الوسيط.
2. **صلاحيات التنفيذ**: على نظام Android، تحميل `classes.dex` عبر `DexClassLoader` يعمل داخل عملية التطبيق (نفس UID) ولا يوفر جهاز Android عزل VM مستقل داخل العملية نفسها؛ لذلك يفرض CifliX:
   - موافقة صريحة من المستخدم قبل تثبيت وتشغيل أي كود طرف ثالث.
   - فحص بنية ZIP لمنع Zip-Slip والحد الأقصى للحجم (25 MB) والتحقق من `fileSize` وSHA-256 ورأس DEX.
   - تعيين ملف `classes.dex` كملف **للقراءة فقط** (`setReadOnly()`) قبل التحميل (إلزامي في Android 14–16).
   - فحص استدعاءات النظام الحساسة داخل DEX وعرضها بشفافية للمستخدم.
   - حجب الروابط غير الآمنة (`file://`, `javascript:`, `data:`) وتنقيح Tokens/Cookies/Passwords من السجلات.
