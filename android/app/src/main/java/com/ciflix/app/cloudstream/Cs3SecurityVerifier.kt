package com.ciflix.app.cloudstream

import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Cs3SecurityVerifier @Inject constructor(
    private val json: Json
) {
    companion object {
        const val MAX_CS3_ARCHIVE_BYTES = 25 * 1024 * 1024 // 25 MB
        const val MAX_ENTRY_BYTES = 20 * 1024 * 1024 // 20 MB
        const val MAX_ZIP_ENTRIES = 128
        private val VALID_DEX_MAGIC_VERSIONS = setOf("035", "037", "038", "039", "040", "041")
        private val CLASS_NAME_REGEX = Regex("""^[A-Za-z_][A-Za-z0-9_$.]*$""")

        private val RISKY_DEX_SIGNATURES = listOf(
            "Ljava/lang/Runtime;->exec" to "تنفيذ أوامر نظام (Runtime.exec)",
            "Ljava/lang/ProcessBuilder;" to "تشغيل عمليات خارجية (ProcessBuilder)",
            "Landroid/telephony/TelephonyManager;" to "قراءة معلومات الهاتف/الشبكة",
            "Landroid/provider/ContactsContract;" to "الوصول إلى جهات الاتصال",
            "Landroid/provider/Settings\$Secure;" to "قراءة معرّفات النظام الحساسة",
            "Ldalvik/system/DexClassLoader;" to "تحميل كود DEX إضافي متداخل"
        )
    }

    fun inspectArchive(
        archiveBytes: ByteArray,
        expectedApiVersion: Int = 1,
        declaredFileSize: Long? = null
    ): CsVerifiedArchive {
        if (archiveBytes.isEmpty()) {
            throw SecurityException("حزمة CS3 فارغة.")
        }
        if (archiveBytes.size > MAX_CS3_ARCHIVE_BYTES) {
            throw SecurityException("حجم حزمة CS3 يتجاوز الحد المسموح (25 MB).")
        }
        if (declaredFileSize != null && declaredFileSize > 0L && archiveBytes.size.toLong() != declaredFileSize) {
            throw SecurityException("عدم تطابق حجم الحزمة المُنزّلة (${archiveBytes.size} بايت) مع الحجم المعلن في المستودع ($declaredFileSize بايت).")
        }

        var manifestBytes: ByteArray? = null
        var dexBytes: ByteArray? = null
        var hasResDir = false
        var entryCount = 0
        var totalUncompressed = 0L

        ZipInputStream(ByteArrayInputStream(archiveBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw SecurityException("حزمة CS3 تحتوي على عدد مفرط من الملفات.")
                }

                val name = entry.name
                if (isUnsafeZipPath(name)) {
                    throw SecurityException("تم رفض مسار غير آمن داخل الحزمة: $name")
                }

                if (!entry.isDirectory) {
                    val content = readBoundedEntry(zis, MAX_ENTRY_BYTES)
                    totalUncompressed += content.size
                    if (totalUncompressed > MAX_CS3_ARCHIVE_BYTES) {
                        throw SecurityException("الحجم الكلي لمحتوى الحزمة يتجاوز الحد المسموح.")
                    }
                    when (name) {
                        "manifest.json" -> manifestBytes = content
                        "classes.dex" -> dexBytes = content
                        else -> if (name.startsWith("res/") || name == "resources.arsc") {
                            hasResDir = true
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val rawManifest = manifestBytes
            ?: throw SecurityException("حزمة CS3 تفتقد إلى ملف manifest.json.")
        val rawDex = dexBytes
            ?: throw SecurityException("حزمة CS3 تفتقد إلى ملف classes.dex التنفيذي.")

        val manifest = runCatching {
            json.decodeFromString(Cs3PackageManifest.serializer(), rawManifest.toString(Charsets.UTF_8))
        }.getOrElse { err ->
            throw SecurityException("تعذر تحليل manifest.json داخل CS3: ${err.message}")
        }

        val pluginClass = manifest.pluginClassName?.trim().orEmpty()
        if (pluginClass.isEmpty() || !CLASS_NAME_REGEX.matches(pluginClass)) {
            throw SecurityException("اسم الصنف الرئيسي pluginClassName غير صالح في manifest.json.")
        }

        val dexVersion = verifyDexHeader(rawDex)
        val flagged = scanDexForRiskyApis(rawDex)
        val archiveSha256 = sha256Hex(archiveBytes)
        val dexSha256 = sha256Hex(rawDex)

        val (compatStatus, compatReason) = when {
            expectedApiVersion != 1 -> {
                CsCompatibilityStatus.INCOMPATIBLE_API_VERSION to
                    "إصدار API غير مدعوم (apiVersion=$expectedApiVersion، المدعوم حالياً apiVersion=1)."
            }
            manifest.requiresResources && hasResDir -> {
                CsCompatibilityStatus.REQUIRES_RESOURCES_UNSUPPORTED to
                    "الإضافة تتطلب موارد Android مجمّعة (requiresResources=true) غير مدعومة في وضع العزل."
            }
            else -> CsCompatibilityStatus.COMPATIBLE to null
        }

        return CsVerifiedArchive(
            manifest = manifest,
            dexBytes = rawDex,
            scanResult = Cs3SecurityScanResult(
                archiveSha256 = archiveSha256,
                dexSha256 = dexSha256,
                archiveSizeBytes = archiveBytes.size.toLong(),
                dexSizeBytes = rawDex.size.toLong(),
                dexVersionTag = dexVersion,
                flaggedApis = flagged,
                manifest = manifest
            ),
            compatibility = compatStatus,
            incompatibilityReason = compatReason
        )
    }

    private fun isUnsafeZipPath(path: String): Boolean {
        if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")) return true
        val normalized = path.replace('\\', '/')
        return normalized.split('/').any { it == ".." } || path.contains('\u0000')
    }

    private fun readBoundedEntry(zis: ZipInputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zis.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw SecurityException("ملف داخل حزمة CS3 يتجاوز الحجم الآمن.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun verifyDexHeader(dex: ByteArray): String {
        if (dex.size < 112) {
            throw SecurityException("ملف classes.dex تالف أو أصغر من رأس DEX الصالح.")
        }
        val magicPrefix = String(dex, 0, 4, Charsets.US_ASCII)
        val version = String(dex, 4, 3, Charsets.US_ASCII)
        if (magicPrefix != "dex\n" || dex[7] != 0.toByte() || version !in VALID_DEX_MAGIC_VERSIONS) {
            throw SecurityException("توقيع DEX غير صالح في classes.dex.")
        }
        return "DEX-$version"
    }

    private fun scanDexForRiskyApis(dex: ByteArray): List<String> {
        val ascii = String(dex, Charsets.ISO_8859_1)
        return RISKY_DEX_SIGNATURES.mapNotNull { (needle, label) ->
            if (ascii.contains(needle)) label else null
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
