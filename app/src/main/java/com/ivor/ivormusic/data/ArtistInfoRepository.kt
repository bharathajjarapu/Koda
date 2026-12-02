package com.ivor.ivormusic.data

import android.content.Context
import android.os.SystemClock
import com.ivor.ivormusic.BuildConfig
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject

object ArtistInfoRepository {
    val ALLOWED_HOSTS: Set<String> =
        setOf("musicbrainz.org", "www.wikidata.org", "en.wikipedia.org", "upload.wikimedia.org")

    /** Wikimedia refuses OkHttp's default User-Agent (403); both lookups and photos send this. */
    val USER_AGENT = "KodaLocal/${BuildConfig.VERSION_NAME} (https://github.com/ivorisnoob/Koda)"

    private const val MUSICBRAINZ = "musicbrainz.org"
    private const val MUSICBRAINZ_ATTEMPTS = 3
    private const val MAX_RETRY_WAIT_MS = 5_000L
    private const val WIKIPEDIA = "en.wikipedia.org"
    private const val WIKIMEDIA_UPLOAD = "upload.wikimedia.org"
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pending = mutableMapOf<String, Deferred<ArtistInfo?>>()
    private val musicBrainzLock = Mutex()
    private var lastMusicBrainzCallAt = -1_000L
    private val retryAfterByHost = ConcurrentHashMap<String, Long>()
    private val mbidPattern = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)
    private val wikidataPath = Regex("/wiki/(Q[1-9][0-9]*)")

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addInterceptor { chain ->
            val request = chain.request()
            val host = request.url.host
            if (!request.url.isHttps || host !in ALLOWED_HOSTS) {
                throw IOException("Artist metadata host is not allowed")
            }
            if (SystemClock.elapsedRealtime() < (retryAfterByHost[host] ?: 0L)) {
                throw IOException("Artist metadata host is rate limited")
            }
            val response = chain.proceed(request)
            if (response.code == 429 || response.code == 503) {
                val retryAfter = response.header("Retry-After")
                val waitMs = retryAfter?.toLongOrNull()?.let { TimeUnit.SECONDS.toMillis(it) }
                    ?: retryAfter?.let {
                        runCatching {
                            ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME)
                                .toInstant().toEpochMilli() - System.currentTimeMillis()
                        }.getOrNull()
                    }
                    ?: 30_000L
                retryAfterByHost[host] = SystemClock.elapsedRealtime() + waitMs.coerceIn(1_000L, Long.MAX_VALUE / 2)
            }
            response
        }
        .build()

    suspend fun photoUrl(context: Context, artistName: String): String? =
        info(context, artistName)?.photoUrl

    suspend fun info(context: Context, artistName: String): ArtistInfo? {
        val name = artistName.trim().takeUnless { isUnknownArtist(it) } ?: return null
        val key = name.lowercase()
        val appContext = context.applicationContext
        // Either screen can leave while another caller still needs the same lookup.
        val lookup = synchronized(pending) {
            pending[key] ?: scope.async {
                load(appContext, key, name)
            }.also { request ->
                pending[key] = request
                request.invokeOnCompletion {
                    synchronized(pending) { pending.remove(key) }
                }
            }
        }
        return lookup.await()
    }

    private suspend fun load(context: Context, key: String, name: String): ArtistInfo? {
        try {
            val prefs = context.getSharedPreferences("artist_info_cache", Context.MODE_PRIVATE)
            val cached = prefs.getString(key, null)?.let {
                try {
                    JSONObject(it)
                } catch (_: JSONException) {
                    null
                }
            }
            if (cached != null) {
                val cachedName = cached.string("name")
                val ttl = if (cachedName == null) 7 * DAY_MS else 30 * DAY_MS
                val age = System.currentTimeMillis() - cached.optLong("timestamp")
                if (age in 0 until ttl) {
                    return cachedName?.let {
                        ArtistInfo(
                            name = it,
                            bio = cached.string("bio").orEmpty(),
                            photoUrl = cached.string("photoUrl"),
                            wikipediaUrl = cached.string("wikipediaUrl")
                        )
                    }
                }
            }

            val info = resolve(name)
            val record = JSONObject().put("timestamp", System.currentTimeMillis())
                .put("name", info?.name)
                .put("bio", info?.bio)
                .put("photoUrl", info?.photoUrl)
                .put("wikipediaUrl", info?.wikipediaUrl)
            prefs.edit().putString(key, record.toString()).apply()
            return info
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
    }

    private suspend fun resolve(name: String): ArtistInfo? {
        val escaped = buildString {
            for (char in name) {
                if (char in "+-!(){}[]^\"~*?:\\/|&") append('\\')
                append(char)
            }
        }
        val search = "https://musicbrainz.org/ws/2/artist".toHttpUrl().newBuilder()
            .addQueryParameter("query", "artist:\"$escaped\"")
            .addQueryParameter("fmt", "json")
            .addQueryParameter("limit", "1")
            .build()
        val artist = getJson(search)?.optJSONArray("artists")?.optJSONObject(0) ?: return null
        val matchedName = artist.string("name") ?: return null
        if (artist.optInt("score") < 90 || matchedName.comparable() != name.comparable()) return null
        val mbid = artist.string("id")?.takeIf(mbidPattern::matches) ?: return null

        val relations = getJson("https://musicbrainz.org/ws/2/artist/$mbid?inc=url-rels&fmt=json".toHttpUrl())
            ?.optJSONArray("relations") ?: return null
        val qids = buildSet {
            for (index in 0 until relations.length()) {
                val relation = relations.optJSONObject(index) ?: continue
                if (relation.optString("type") != "wikidata" || relation.optBoolean("ended")) continue
                val url = relation.optJSONObject("url")?.string("resource")?.toHttpUrlOrNull() ?: continue
                if (!url.isHttps || url.host != "www.wikidata.org") continue
                wikidataPath.matchEntire(url.encodedPath)?.groupValues?.get(1)?.let { add(it) }
            }
        }
        val qid = qids.singleOrNull() ?: return null
        val title = getJson("https://www.wikidata.org/wiki/Special:EntityData/$qid.json".toHttpUrl())
            ?.optJSONObject("entities")?.optJSONObject(qid)
            ?.optJSONObject("sitelinks")?.optJSONObject("enwiki")?.string("title") ?: return null

        val summaryUrl = "https://en.wikipedia.org/api/rest_v1/page/summary".toHttpUrl().newBuilder()
            .addPathSegment(title.replace(' ', '_'))
            .build()
        val summary = getJson(summaryUrl) ?: return null
        if (summary.optString("type") != "standard" || summary.optString("wikibase_item") != qid) return null
        val photo = photoSource(summary.optJSONObject("thumbnail"))
            ?: photoSource(summary.optJSONObject("originalimage"))
        val wikipediaUrl = summary.optJSONObject("content_urls")?.optJSONObject("desktop")
            ?.string("page")?.toHttpUrlOrNull()
            ?.takeIf { it.isHttps && it.host == WIKIPEDIA }?.toString()
        val bio = summary.string("extract").orEmpty()
        return ArtistInfo(matchedName, bio, photo, wikipediaUrl)
    }

    private fun photoSource(image: JSONObject?): String? {
        val url = image?.string("source")?.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return null
        if (url.host == WIKIMEDIA_UPLOAD) return url.toString()
        // Wikimedia also serves the same thumbnail path on its upload host.
        if (url.host == "thumb.wikimedia.org" && url.encodedPath.startsWith("/wikipedia/")) {
            return url.newBuilder().host(WIKIMEDIA_UPLOAD).query(null).build().toString()
        }
        return null
    }

    private suspend fun getJson(url: HttpUrl): JSONObject? {
        if (url.host != MUSICBRAINZ) return requestJson(url)
        // MusicBrainz sheds load with a 503 and "Retry-After: 1"; one such answer
        // should not cost the artist page its photo and bio.
        var attempt = 1
        while (true) {
            try {
                return musicBrainzLock.withLock {
                    val readyAt = maxOf(lastMusicBrainzCallAt + 1_000L, retryAfterByHost[MUSICBRAINZ] ?: 0L)
                    val waitMs = readyAt - SystemClock.elapsedRealtime()
                    if (waitMs > MAX_RETRY_WAIT_MS) throw IOException("MusicBrainz asked for a long pause")
                    if (waitMs > 0) delay(waitMs)
                    lastMusicBrainzCallAt = SystemClock.elapsedRealtime()
                    requestJson(url)
                }
            } catch (e: BusyException) {
                if (++attempt > MUSICBRAINZ_ATTEMPTS) throw e
            }
        }
    }

    private class BusyException : IOException("Artist metadata host is busy")

    private fun requestJson(url: HttpUrl): JSONObject? {
        val request = Request.Builder().url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (response.code == 429 || response.code == 503) throw BusyException()
            if (!response.isSuccessful) throw IOException("Artist metadata HTTP ${response.code}")
            JSONObject(response.body?.string().orEmpty())
        }
    }

    /** MusicBrainz writes "Shankar–Ehsaan–Loy" and "Guns N’ Roses"; tags usually type the ASCII marks. */
    private fun String.comparable(): String =
        lowercase().replace(Regex("[\u2010-\u2015]"), "-").replace(Regex("[\u2018\u2019]"), "'")

    private fun JSONObject.string(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}

data class ArtistInfo(val name: String, val bio: String, val photoUrl: String?, val wikipediaUrl: String?)
