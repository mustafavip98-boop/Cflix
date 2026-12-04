package com.ciflix.app.update

import kotlinx.serialization.json.Json
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

object UpdateLogic {

    private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")

    fun parseAndValidateManifest(rawJson: String, json: Json): UpdateManifest {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("ملف التحديث فارغ.")
        }
        val parsed = runCatching { json.decodeFromString(UpdateManifest.serializer(), trimmed) }
            .getOrElse { throw IllegalArgumentException("تنسيق ملف التحديث غير صالح.") }

        val cleanVersionName = parsed.versionName.trim()
        val cleanDownloadUrl = parsed.downloadUrl.trim()
        val cleanSha = parsed.sha256.trim().lowercase(Locale.ROOT)
        val cleanNotes = parsed.releaseNotes.trim()

        if (parsed.versionCode <= 0) {
            throw IllegalArgumentException("رقم الإصدار (versionCode) غير صالح في ملف التحديث.")
        }
        if (cleanVersionName.isEmpty()) {
            throw IllegalArgumentException("اسم الإصدار (versionName) مفقود في ملف التحديث.")
        }
        if (!isValidUpdateUrl(cleanDownloadUrl)) {
            throw IllegalArgumentException("رابط تنزيل التحديث غير آمن أو غير صالح.")
        }
        if (!SHA256_HEX_REGEX.matches(cleanSha)) {
            throw IllegalArgumentException("بصمة التحقق SHA-256 غير صالحة في ملف التحديث.")
        }

        return parsed.copy(
            versionName = cleanVersionName,
            downloadUrl = cleanDownloadUrl,
            releaseNotes = cleanNotes,
            sha256 = cleanSha
        )
    }

    fun isValidUpdateUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host.isBlank()) return false
        if (scheme == "https") return true
        // Allow plain HTTP strictly for loopback unit tests (MockWebServer)
        return scheme == "http" && (host == "127.0.0.1" || host == "localhost" || host == "::1")
    }

    fun isUpdateAvailable(installedVersionCode: Int, manifest: UpdateManifest): Boolean {
        return manifest.versionCode > installedVersionCode
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return toLowerHex(digest.digest())
    }

    fun computeBytesSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return toLowerHex(digest.digest(bytes))
    }

    fun verifyFileSha256(file: File, expectedSha256: String): Boolean {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return false
        val cleanExpected = expectedSha256.trim().lowercase(Locale.ROOT)
        if (!SHA256_HEX_REGEX.matches(cleanExpected)) return false
        val actual = runCatching { computeFileSha256(file) }.getOrNull() ?: return false
        return constantTimeEquals(actual, cleanExpected)
    }

    fun verifyApkCompatibility(
        installed: InstalledAppInfo,
        archive: ApkArchiveMetadata,
        expectedVersionCode: Int,
        deviceSdkInt: Int
    ): ApkCompatibilityResult {
        if (archive.packageName != installed.packageName) {
            return ApkCompatibilityResult.Incompatible(
                "حزمة التحديث (${archive.packageName}) لا تطابق التطبيق المثبت (${installed.packageName})."
            )
        }
        if (archive.versionCode <= installed.versionCode) {
            return ApkCompatibilityResult.Incompatible(
                "إصدار حزمة التحديث (${archive.versionCode}) ليس أحدث من الإصدار المثبت (${installed.versionCode})."
            )
        }
        if (archive.versionCode < expectedVersionCode) {
            return ApkCompatibilityResult.Incompatible(
                "إصدار الملف المنزّل (${archive.versionCode}) لا يطابق رقم الإصدار المعلن ($expectedVersionCode)."
            )
        }
        if (archive.minSdkVersion > deviceSdkInt) {
            return ApkCompatibilityResult.Incompatible(
                "هذا التحديث يتطلب نظام Android API ${archive.minSdkVersion} أو أحدث."
            )
        }
        if (installed.signingCertSha256Set.isEmpty() || archive.signingCertSha256Set.isEmpty()) {
            return ApkCompatibilityResult.Incompatible(
                "تعذر قراءة توقيع الحزمة الرقمي للتحقق من الموثوقية."
            )
        }
        val sharesSigner = installed.signingCertSha256Set.intersect(archive.signingCertSha256Set).isNotEmpty()
        if (!sharesSigner) {
            return ApkCompatibilityResult.Incompatible(
                "توقيع ملف APK لا يطابق توقيع التطبيق المثبت؛ تم رفض التثبيت لحماية بياناتك."
            )
        }
        return ApkCompatibilityResult.Compatible
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) {
            return String.format(Locale.US, "%.1f MB", mb)
        }
        val kb = (bytes / 1024.0).coerceAtLeast(1.0)
        return String.format(Locale.US, "%.0f KB", kb)
    }

    private fun toLowerHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
