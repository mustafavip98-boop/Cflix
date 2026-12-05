package com.ciflix.app.metadata

import com.ciflix.app.BuildConfig
import com.ciflix.app.domain.model.CastMember
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class TmdbEnrichmentData(
    val tmdbId: String,
    val imdbId: String? = null,
    val localizedTitle: String? = null,
    val originalTitle: String? = null,
    val description: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val ratingVoteCount: Int? = null,
    val runtimeMinutes: Int? = null,
    val ageRating: String? = null,
    val country: String? = null,
    val language: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val directors: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val recommendationTitles: List<String> = emptyList()
)

@Singleton
class TmdbMetadataClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val cache = ConcurrentHashMap<String, TmdbEnrichmentData>()

    suspend fun enrichIfAvailable(
        item: MediaItem,
        apiKeyOverride: String = BuildConfig.TMDB_API_KEY,
        baseUrlOverride: String = TMDB_BASE_URL
    ): TmdbEnrichmentData? = withContext(Dispatchers.IO) {
        val apiKey = apiKeyOverride.trim()
        if (apiKey.isEmpty()) return@withContext null

        val cacheKey = "${item.pluginId}::${item.id}::${item.tmdbId ?: item.imdbId ?: item.title}::${item.year ?: 0}"
        cache[cacheKey]?.let { return@withContext it }

        val cleanBase = baseUrlOverride.trimEnd('/')
        val isSeries = item.type == MediaType.SERIES || item.type == MediaType.ANIME
        val mediaKind = if (isSeries) "tv" else "movie"

        val resolvedIdPair: Pair<String, String>? = when {
            !item.tmdbId.isNullOrBlank() && item.tmdbId.all { it.isDigit() } -> {
                mediaKind to item.tmdbId
            }
            !item.imdbId.isNullOrBlank() && item.imdbId.startsWith("tt") -> {
                resolveByImdbId(cleanBase, apiKey, item.imdbId, isSeries)
            }
            else -> {
                searchStrictMatch(cleanBase, apiKey, item, mediaKind)
            }
        }

        val (resolvedKind, resolvedTmdbId) = resolvedIdPair ?: return@withContext null
        val enriched = fetchDetails(cleanBase, apiKey, resolvedKind, resolvedTmdbId)
        if (enriched != null) {
            cache[cacheKey] = enriched
        }
        enriched
    }

    private fun resolveByImdbId(
        baseUrl: String,
        apiKey: String,
        imdbId: String,
        preferTv: Boolean
    ): Pair<String, String>? {
        val url = "$baseUrl/find/${URLEncoder.encode(imdbId, "UTF-8")}?api_key=${URLEncoder.encode(apiKey, "UTF-8")}&external_source=imdb_id"
        val obj = getJsonObject(url) ?: return null
        val movieHit = (obj["movie_results"] as? JsonArray)?.firstOrNull()?.let { it as? JsonObject }
        val tvHit = (obj["tv_results"] as? JsonArray)?.firstOrNull()?.let { it as? JsonObject }
        val chosen = if (preferTv) (tvHit ?: movieHit) else (movieHit ?: tvHit)
        val kind = if (chosen === tvHit) "tv" else "movie"
        val id = chosen?.get("id")?.jsonPrimitive?.contentOrNull ?: return null
        return kind to id
    }

    private fun searchStrictMatch(
        baseUrl: String,
        apiKey: String,
        item: MediaItem,
        mediaKind: String
    ): Pair<String, String>? {
        val queryCandidates = listOfNotNull(
            item.originalTitle?.trim()?.takeIf { it.isNotEmpty() },
            item.title.trim().takeIf { it.isNotEmpty() }
        ).distinct()

        for (queryTitle in queryCandidates) {
            val encodedQuery = URLEncoder.encode(queryTitle, "UTF-8")
            val yearParam = if (item.year != null) {
                if (mediaKind == "movie") "&year=${item.year}" else "&first_air_date_year=${item.year}"
            } else ""
            val url = "$baseUrl/search/$mediaKind?api_key=${URLEncoder.encode(apiKey, "UTF-8")}&query=$encodedQuery$yearParam"
            val root = getJsonObject(url) ?: continue
            val results = root["results"] as? JsonArray ?: continue

            val matched = results.mapNotNull { it as? JsonObject }.firstOrNull { cand ->
                isConfidentCandidateMatch(cand, item, mediaKind)
            }
            val matchedId = matched?.get("id")?.jsonPrimitive?.contentOrNull
            if (matchedId != null) {
                return mediaKind to matchedId
            }
        }
        return null
    }

    internal fun isConfidentCandidateMatch(
        candidate: JsonObject,
        item: MediaItem,
        mediaKind: String
    ): Boolean {
        val dateStr = if (mediaKind == "tv") {
            candidate["first_air_date"]?.jsonPrimitive?.contentOrNull
        } else {
            candidate["release_date"]?.jsonPrimitive?.contentOrNull
        }
        val candYear = dateStr?.take(4)?.toIntOrNull()
        if (item.year != null && candYear != null && abs(item.year - candYear) > 1) {
            return false
        }

        val itemTitles = listOfNotNull(item.title, item.originalTitle)
            .map(::normalizeTitle)
            .filter { it.isNotEmpty() }
        val candTitles = listOfNotNull(
            candidate["title"]?.jsonPrimitive?.contentOrNull,
            candidate["original_title"]?.jsonPrimitive?.contentOrNull,
            candidate["name"]?.jsonPrimitive?.contentOrNull,
            candidate["original_name"]?.jsonPrimitive?.contentOrNull
        ).map(::normalizeTitle).filter { it.isNotEmpty() }

        return itemTitles.any { itTitle ->
            candTitles.any { cTitle ->
                itTitle == cTitle ||
                    (itTitle.length >= 4 && cTitle.length >= 4 && (itTitle.contains(cTitle) || cTitle.contains(itTitle)))
            }
        }
    }

    private fun fetchDetails(
        baseUrl: String,
        apiKey: String,
        mediaKind: String,
        tmdbId: String
    ): TmdbEnrichmentData? {
        val append = if (mediaKind == "movie") {
            "credits,release_dates,external_ids,recommendations"
        } else {
            "credits,content_ratings,external_ids,recommendations"
        }
        val arUrl = "$baseUrl/$mediaKind/$tmdbId?api_key=${URLEncoder.encode(apiKey, "UTF-8")}&language=ar&append_to_response=$append"
        val arObj = getJsonObject(arUrl) ?: return null

        val arOverview = arObj["overview"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val enObj = if (arOverview.isEmpty()) {
            getJsonObject("$baseUrl/$mediaKind/$tmdbId?api_key=${URLEncoder.encode(apiKey, "UTF-8")}&language=en-US")
        } else null

        val localizedTitle = arObj["title"]?.jsonPrimitive?.contentOrNull
            ?: arObj["name"]?.jsonPrimitive?.contentOrNull
        val originalTitle = arObj["original_title"]?.jsonPrimitive?.contentOrNull
            ?: arObj["original_name"]?.jsonPrimitive?.contentOrNull
        val overview = arOverview.ifEmpty {
            enObj?.get("overview")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        }.takeIf { it.isNotBlank() }

        val posterPath = arObj["poster_path"]?.jsonPrimitive?.contentOrNull
        val backdropPath = arObj["backdrop_path"]?.jsonPrimitive?.contentOrNull
        val dateStr = arObj["release_date"]?.jsonPrimitive?.contentOrNull
            ?: arObj["first_air_date"]?.jsonPrimitive?.contentOrNull
        val year = dateStr?.take(4)?.toIntOrNull()

        val voteAvg = arObj["vote_average"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
        val voteCount = arObj["vote_count"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }

        val runtimeMinutes = if (mediaKind == "movie") {
            arObj["runtime"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        } else {
            (arObj["episode_run_time"] as? JsonArray)
                ?.firstOrNull()?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        }

        val ageRating = extractAgeRating(arObj, mediaKind)
        val country = extractCountry(arObj)
        val lang = formatLanguageCode(arObj["original_language"]?.jsonPrimitive?.contentOrNull)

        val genres = (arObj["genres"] as? JsonArray)
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val credits = arObj["credits"] as? JsonObject
        val cast = (credits?.get("cast") as? JsonArray)?.mapNotNull { el ->
            val obj = el.jsonObject
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: return@mapNotNull null
            val character = obj["character"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            val profile = obj["profile_path"]?.jsonPrimitive?.contentOrNull?.let { "$TMDB_IMG_W342$it" }
            CastMember(name = name, role = character, profileImageUrl = profile)
        }?.take(20).orEmpty()

        val crew = (credits?.get("crew") as? JsonArray)?.map { it.jsonObject }.orEmpty()
        val directorsFromCrew = crew.filter {
            it["job"]?.jsonPrimitive?.contentOrNull.equals("Director", ignoreCase = true)
        }.mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull?.trim() }.distinct()
        val directors = if (directorsFromCrew.isNotEmpty()) {
            directorsFromCrew
        } else {
            (arObj["created_by"] as? JsonArray)
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
                ?.distinct()
                .orEmpty()
        }

        val writers = crew.filter { obj ->
            val job = obj["job"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val dept = obj["department"]?.jsonPrimitive?.contentOrNull.orEmpty()
            dept.equals("Writing", ignoreCase = true) ||
                job.equals("Writer", ignoreCase = true) ||
                job.equals("Screenplay", ignoreCase = true) ||
                job.equals("Story", ignoreCase = true)
        }.mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull?.trim() }.distinct().take(6)

        val imdbId = (arObj["external_ids"] as? JsonObject)
            ?.get("imdb_id")?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("tt") }

        val recTitles = ((arObj["recommendations"] as? JsonObject)?.get("results") as? JsonArray)
            ?.mapNotNull {
                val r = it.jsonObject
                r["title"]?.jsonPrimitive?.contentOrNull ?: r["name"]?.jsonPrimitive?.contentOrNull
            }
            .orEmpty()

        return TmdbEnrichmentData(
            tmdbId = tmdbId,
            imdbId = imdbId,
            localizedTitle = localizedTitle?.takeIf { it.isNotBlank() },
            originalTitle = originalTitle?.takeIf { it.isNotBlank() },
            description = overview,
            posterUrl = posterPath?.let { "$TMDB_IMG_W500$it" },
            backdropUrl = backdropPath?.let { "$TMDB_IMG_W1280$it" },
            year = year,
            rating = voteAvg,
            ratingVoteCount = voteCount,
            runtimeMinutes = runtimeMinutes,
            ageRating = ageRating,
            country = country,
            language = lang,
            genres = genres,
            cast = cast,
            directors = directors,
            writers = writers,
            recommendationTitles = recTitles
        )
    }

    private fun extractAgeRating(obj: JsonObject, mediaKind: String): String? {
        if (mediaKind == "movie") {
            val results = ((obj["release_dates"] as? JsonObject)?.get("results") as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                .orEmpty()
            val preferredRegions = listOf("US", "GB", "EG", "SA", "AE")
            for (region in preferredRegions) {
                val match = results.firstOrNull { it["iso_3166_1"]?.jsonPrimitive?.contentOrNull == region }
                val cert = (match?.get("release_dates") as? JsonArray)
                    ?.mapNotNull { it.jsonObject["certification"]?.jsonPrimitive?.contentOrNull?.trim() }
                    ?.firstOrNull { it.isNotEmpty() }
                if (!cert.isNullOrBlank()) return cert
            }
            return null
        } else {
            val results = ((obj["content_ratings"] as? JsonObject)?.get("results") as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                .orEmpty()
            val preferredRegions = listOf("US", "GB", "EG", "SA")
            for (region in preferredRegions) {
                val cert = results.firstOrNull {
                    it["iso_3166_1"]?.jsonPrimitive?.contentOrNull == region
                }?.get("rating")?.jsonPrimitive?.contentOrNull?.trim()
                if (!cert.isNullOrBlank()) return cert
            }
            return results.firstNotNullOfOrNull {
                it["rating"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { r -> r.isNotEmpty() }
            }
        }
    }

    private fun extractCountry(obj: JsonObject): String? {
        val prodCountries = (obj["production_countries"] as? JsonArray)
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        if (prodCountries.isNotEmpty()) return prodCountries.take(2).joinToString("، ")

        val originCodes = (obj["origin_country"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return originCodes.take(2).joinToString("، ").takeIf { it.isNotBlank() }
    }

    private fun formatLanguageCode(code: String?): String? = when (code?.trim()?.lowercase()) {
        null, "" -> null
        "en" -> "الإنجليزية"
        "ar" -> "العربية"
        "ja" -> "اليابانية"
        "ko" -> "الكورية"
        "tr" -> "التركية"
        "fr" -> "الفرنسية"
        "es" -> "الإسبانية"
        "de" -> "الألمانية"
        "hi" -> "الهندية"
        else -> code.uppercase()
    }

    private fun getJsonObject(url: String): JsonObject? {
        return runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string()?.trim().orEmpty()
                if (body.isEmpty()) return@use null
                json.parseToJsonElement(body).jsonObject
            }
        }.getOrNull()
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase().replace(Regex("[^\\p{L}\\p{Nd}]"), "")

    companion object {
        const val TMDB_BASE_URL = "https://api.themoviedb.org/3"
        const val TMDB_IMG_W342 = "https://image.tmdb.org/t/p/w342"
        const val TMDB_IMG_W500 = "https://image.tmdb.org/t/p/w500"
        const val TMDB_IMG_W1280 = "https://image.tmdb.org/t/p/w1280"

        fun mergeMetadata(base: MediaItem, tmdb: TmdbEnrichmentData): MediaItem {
            val baseHasArabicTitle = base.title.any { it in '\u0600'..'\u06FF' }
            val tmdbLocalTitle = tmdb.localizedTitle
            val tmdbOrigTitle = tmdb.originalTitle

            val resolvedTitle = when {
                baseHasArabicTitle -> base.title
                !tmdbLocalTitle.isNullOrBlank() -> tmdbLocalTitle
                else -> base.title
            }
            val resolvedOriginal = base.originalTitle?.takeIf { it.isNotBlank() }
                ?: tmdbOrigTitle?.takeIf { !it.equals(resolvedTitle, ignoreCase = true) }
                ?: tmdbLocalTitle?.takeIf { !it.equals(resolvedTitle, ignoreCase = true) }

            val resolvedRating = base.rating?.takeIf { it > 0.0 } ?: tmdb.rating
            val resolvedRatingSource = when {
                base.rating != null && base.rating > 0.0 -> base.ratingSource ?: if (base.imdbId != null) "IMDb" else base.pluginName
                tmdb.rating != null -> "TMDB"
                else -> null
            }

            return base.copy(
                title = resolvedTitle,
                originalTitle = resolvedOriginal,
                posterUrl = base.posterUrl ?: tmdb.posterUrl,
                backdropUrl = base.backdropUrl?.takeIf { it != base.posterUrl } ?: tmdb.backdropUrl ?: base.backdropUrl ?: tmdb.posterUrl,
                description = base.description?.takeIf { it.isNotBlank() } ?: tmdb.description,
                year = base.year ?: tmdb.year,
                rating = resolvedRating,
                ratingSource = resolvedRatingSource,
                ratingVoteCount = base.ratingVoteCount ?: tmdb.ratingVoteCount,
                runtimeMinutes = base.runtimeMinutes ?: tmdb.runtimeMinutes,
                ageRating = base.ageRating?.takeIf { it.isNotBlank() } ?: tmdb.ageRating,
                country = base.country?.takeIf { it.isNotBlank() } ?: tmdb.country,
                language = base.language?.takeIf { it.isNotBlank() } ?: tmdb.language,
                genres = base.genres.ifEmpty { tmdb.genres },
                cast = base.cast.ifEmpty { tmdb.cast },
                directors = base.directors.ifEmpty { tmdb.directors },
                writers = base.writers.ifEmpty { tmdb.writers },
                imdbId = base.imdbId ?: tmdb.imdbId,
                tmdbId = base.tmdbId ?: tmdb.tmdbId,
                qualityTags = base.qualityTags
            )
        }
    }
}
