package com.ciflix.app.cloudstream

import com.ciflix.app.domain.util.MediaDomainUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class FetchedCloudStreamRepo(
    val manifest: CsRepoManifest,
    val resolvedPluginLists: List<String>,
    val plugins: List<CsRemotePluginEntry>,
    val warnings: List<String>
)

@Singleton
class CloudStreamRepoClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun fetchRepository(repoUrl: String): FetchedCloudStreamRepo = withContext(Dispatchers.IO) {
        val cleanRepoUrl = repoUrl.trim()
        if (!MediaDomainUtils.isSafeHttpUrl(cleanRepoUrl)) {
            throw IllegalArgumentException("رابط المستودع غير صالح. يجب أن يبدأ بـ https:// أو http://")
        }

        val repoRaw = fetchText(cleanRepoUrl)
        val manifest = runCatching {
            json.decodeFromString(CsRepoManifest.serializer(), repoRaw)
        }.getOrElse { err ->
            throw IllegalStateException("تعذر قراءة ملف repo.json: ${err.message}")
        }

        if (manifest.pluginLists.isEmpty()) {
            throw IllegalStateException("ملف المستودع لا يحتوي على pluginLists صالحة.")
        }

        val resolvedLists = manifest.pluginLists.mapNotNull { listUrl ->
            val resolved = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(listUrl, cleanRepoUrl)
            resolved.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
        }.distinct()

        if (resolvedLists.isEmpty()) {
            throw IllegalStateException("جميع روابط plugins.json في المستودع غير صالحة.")
        }

        val merged = linkedMapOf<String, CsRemotePluginEntry>()
        val warnings = mutableListOf<String>()
        var succeededLists = 0

        for (listUrl in resolvedLists) {
            runCatching {
                val listRaw = fetchText(listUrl)
                val entries = json.decodeFromString<List<CsRemotePluginEntry>>(listRaw)
                succeededLists++
                entries.forEach { entry ->
                    val resolvedDownload = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(entry.url, listUrl)
                    val resolvedIcon = entry.iconUrl?.let {
                        MediaDomainUtils.resolveRelativeOrAbsoluteUrl(it, listUrl)
                    }
                    val safeInternal = entry.internalName.ifBlank { entry.name }
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val normalized = entry.copy(
                        internalName = safeInternal,
                        name = entry.name.ifBlank { safeInternal },
                        url = resolvedDownload,
                        iconUrl = resolvedIcon?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
                    )
                    if (normalized.internalName.isNotBlank() && MediaDomainUtils.isSafeHttpUrl(normalized.url)) {
                        merged[normalized.internalName] = normalized
                    }
                }
            }.onFailure { err ->
                warnings.add("تعذر قراءة قائمة إضافات ($listUrl): ${err.message ?: "خطأ شبكة"}")
            }
        }

        if (succeededLists == 0) {
            throw IllegalStateException(warnings.firstOrNull() ?: "فشل تحميل قوائم plugins.json")
        }

        FetchedCloudStreamRepo(
            manifest = manifest.copy(
                name = manifest.name.ifBlank { "مستودع CloudStream" },
                iconUrl = manifest.iconUrl?.let {
                    MediaDomainUtils.resolveRelativeOrAbsoluteUrl(it, cleanRepoUrl)
                        .takeIf { u -> MediaDomainUtils.isSafeHttpUrl(u) }
                }
            ),
            resolvedPluginLists = resolvedLists,
            plugins = merged.values.toList(),
            warnings = warnings
        )
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val contentType = response.header("Content-Type").orEmpty()
            val bodyText = response.body?.string().orEmpty()
            if (bodyText.isBlank()) {
                throw IOException("استجابة فارغة من الخادم")
            }
            if (MediaDomainUtils.isHtmlResponse(contentType, bodyText)) {
                throw IOException("الخادم أعاد صفحة HTML بدلاً من JSON")
            }
            return bodyText
        }
    }
}
