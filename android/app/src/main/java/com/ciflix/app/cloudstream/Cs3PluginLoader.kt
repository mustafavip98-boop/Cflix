package com.ciflix.app.cloudstream

import android.content.Context
import com.ciflix.app.domain.util.MediaDomainUtils
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis
import dagger.hilt.android.qualifiers.ApplicationContext
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class Cs3InstallArtifact(
    val archivePath: String,
    val dexPath: String,
    val verifiedArchive: CsVerifiedArchive
)

@Singleton
class Cs3PluginLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val verifier: Cs3SecurityVerifier
) {
    private val loadedRuntimes = ConcurrentHashMap<String, CsLoadedPluginRuntime>()
    private val loadLock = Any()

    private fun pluginDirectory(pluginKey: String): File {
        val safeName = pluginKey.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val root = File(context.filesDir, "cs3_plugins").apply { mkdirs() }
        val dir = File(root, safeName)
        if (!dir.canonicalPath.startsWith(root.canonicalPath + File.separator)) {
            throw SecurityException("Invalid confined plugin directory path")
        }
        return dir
    }

    suspend fun downloadAndVerify(entry: CsRemotePluginEntry, pluginKey: String): Cs3InstallArtifact =
        withContext(Dispatchers.IO) {
            if (!MediaDomainUtils.isSafeHttpUrl(entry.url)) {
                throw SecurityException("رابط تنزيل CS3 غير صالح.")
            }

            val req = Request.Builder()
                .url(entry.url)
                .header("Accept", "application/octet-stream, application/zip, */*")
                .build()

            val archiveBytes = okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("فشل تنزيل حزمة CS3 (HTTP ${resp.code})")
                }
                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.contains("text/html", ignoreCase = true)) {
                    throw IOException("رابط CS3 أعاد صفحة HTML بدلاً من ملف الحزمة.")
                }
                val body = resp.body ?: throw IOException("ملف الحزمة فارغ.")
                val bytes = body.bytes()
                if (bytes.size > Cs3SecurityVerifier.MAX_CS3_ARCHIVE_BYTES) {
                    throw SecurityException("حجم حزمة CS3 يتجاوز الحد المسموح.")
                }
                bytes
            }

            val verified = verifier.inspectArchive(
                archiveBytes = archiveBytes,
                expectedApiVersion = entry.apiVersion,
                declaredFileSize = entry.fileSize
            )

            if (verified.compatibility != CsCompatibilityStatus.COMPATIBLE) {
                throw IllegalStateException(
                    verified.incompatibilityReason ?: "الحزمة غير متوافقة مع محرك CifliX."
                )
            }

            val dir = pluginDirectory(pluginKey)
            if (dir.exists()) dir.deleteRecursively()
            dir.mkdirs()

            val archiveFile = File(dir, "plugin.cs3")
            val dexFile = File(dir, "classes.dex")

            archiveFile.writeBytes(archiveBytes)
            archiveFile.setReadOnly()

            dexFile.writeBytes(verified.dexBytes)
            // Mandatory on Android 14/15/16 (API 34-36): dynamically loaded DEX must be read-only
            if (!dexFile.setReadOnly()) {
                dexFile.setWritable(false, false)
            }

            Cs3InstallArtifact(
                archivePath = archiveFile.absolutePath,
                dexPath = dexFile.absolutePath,
                verifiedArchive = verified
            )
        }

    suspend fun loadInstalledPlugin(
        pluginKey: String,
        pluginName: String,
        version: Int,
        dexPath: String,
        pluginClassName: String
    ): CsLoadedPluginRuntime = withContext(Dispatchers.IO) {
        synchronized(loadLock) {
            loadedRuntimes[pluginKey]?.let { return@synchronized it }

            val dexFile = File(dexPath)
            val root = File(context.filesDir, "cs3_plugins")
            if (!dexFile.canonicalPath.startsWith(root.canonicalPath + File.separator)) {
                throw SecurityException("مسار DEX خارج نطاق التخزين المعزول.")
            }
            if (!dexFile.exists() || !dexFile.canRead()) {
                throw IllegalStateException("ملف classes.dex غير موجود. أعد تثبيت الإضافة.")
            }
            if (dexFile.canWrite()) {
                dexFile.setReadOnly()
            }

            val classLoader = DexClassLoader(
                dexFile.absolutePath,
                null,
                null,
                context.classLoader
            )

            val loadedClass = classLoader.loadClass(pluginClassName)
            val constructor = loadedClass.getDeclaredConstructor().apply { isAccessible = true }
            val instance = constructor.newInstance() as? BasePlugin
                ?: throw IllegalStateException("الصنف $pluginClassName لا يرث من BasePlugin.")

            instance.filename = pluginKey

            val beforeProviders = APIHolder.allProviders.withLock { it.toSet() }
            val beforeExtractors = extractorApis.withLock { it.toSet() }

            try {
                if (instance is Plugin) {
                    instance.load(context)
                } else {
                    instance.load()
                }
            } catch (t: Throwable) {
                APIHolder.clearPluginProviders(pluginKey)
                extractorApis.withLock { list -> list.removeAll { it.sourcePlugin == pluginKey } }
                throw IllegalStateException("فشل تشغيل الإضافة داخل بيئة التوافق: ${t.message ?: t.javaClass.simpleName}", t)
            }

            val registeredProviders = APIHolder.allProviders.withLock { list ->
                list.filter { it !in beforeProviders || it.sourcePlugin == pluginKey }
            }
            val registeredExtractors = extractorApis.withLock { list ->
                list.filter { it !in beforeExtractors || it.sourcePlugin == pluginKey }
            }

            val runtime = CsLoadedPluginRuntime(
                pluginKey = pluginKey,
                pluginName = pluginName,
                version = version,
                pluginInstance = instance,
                providers = registeredProviders,
                extractors = registeredExtractors,
                classLoader = classLoader
            )
            loadedRuntimes[pluginKey] = runtime
            runtime
        }
    }

    fun getLoadedRuntime(pluginKey: String): CsLoadedPluginRuntime? = loadedRuntimes[pluginKey]

    fun getAllLoadedProviders(): List<Pair<String, MainAPI>> {
        return loadedRuntimes.values.flatMap { rt ->
            rt.providers.map { api -> rt.pluginKey to api }
        }
    }

    fun unloadPlugin(pluginKey: String) {
        synchronized(loadLock) {
            val runtime = loadedRuntimes.remove(pluginKey)
            runCatching { runtime?.pluginInstance?.beforeUnload() }
            APIHolder.clearPluginProviders(pluginKey)
            extractorApis.withLock { list ->
                list.removeAll { it.sourcePlugin == pluginKey }
            }
        }
    }

    fun deletePluginFiles(pluginKey: String) {
        unloadPlugin(pluginKey)
        runCatching {
            val dir = pluginDirectory(pluginKey)
            if (dir.exists()) dir.deleteRecursively()
        }
    }
}
