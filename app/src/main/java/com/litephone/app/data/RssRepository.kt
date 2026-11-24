package com.litephone.app.data

import android.content.Context
import com.litephone.app.domain.model.RssArticle
import com.litephone.app.domain.model.RssFeedSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory

@Serializable
private data class RssDiskCache(
    val articles: List<RssArticle> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)

/**
 * Fetches and offline-caches RSS 2.0 and Atom feeds using standard [HttpURLConnection]
 * and [XmlPullParser] with zero extra dependencies.
 */
class RssRepository(context: Context) {

    private val appContext: Context = context.applicationContext
    private val cacheFile = File(appContext.filesDir, "rss_cache.json")

    private val _articles = MutableStateFlow<List<RssArticle>>(emptyList())
    val articles: StateFlow<List<RssArticle>> = _articles.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        loadFromDiskCache()
    }

    suspend fun refreshFeeds(
        sources: List<RssFeedSource>,
        force: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        if (sources.isEmpty()) {
            _articles.value = emptyList()
            return@withContext
        }
        val lastFetched = _articles.value.firstOrNull()?.fetchedAtEpochMs ?: 0L
        val now = System.currentTimeMillis()
        if (!force && _articles.value.isNotEmpty() && now - lastFetched < CACHE_FRESH_MS) {
            return@withContext
        }

        _isRefreshing.value = true
        try {
            val fetchedAll = coroutineScope {
                sources.take(12).map { source ->
                    async {
                        runCatching { fetchSingleFeed(source, now) }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten()
            }
            if (fetchedAll.isNotEmpty()) {
                val sorted = fetchedAll
                    .distinctBy { "${it.sourceName}|${it.link.ifBlank { it.title }}" }
                    .take(MAX_CACHED_ARTICLES)
                _articles.value = sorted
                saveToDiskCache(sorted, now)
            }
        } finally {
            _isRefreshing.value = false
        }
    }

    private fun fetchSingleFeed(source: RssFeedSource, nowEpochMs: Long): List<RssArticle> {
        val conn = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 7_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "LitePhoneReader/1.0")
        }
        return try {
            if (conn.responseCode !in 200..299) {
                emptyList()
            } else {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseFeedXml(body, source, nowEpochMs)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun loadFromDiskCache() {
        if (!cacheFile.exists()) return
        runCatching {
            val raw = cacheFile.readText()
            if (raw.isNotBlank()) {
                val decoded = FocusPersistedStateSerializer.json.decodeFromString(
                    RssDiskCache.serializer(),
                    raw,
                )
                _articles.value = decoded.articles
            }
        }
    }

    private fun saveToDiskCache(list: List<RssArticle>, nowEpochMs: Long) {
        runCatching {
            cacheFile.writeText(
                FocusPersistedStateSerializer.json.encodeToString(
                    RssDiskCache.serializer(),
                    RssDiskCache(articles = list, updatedAtEpochMs = nowEpochMs),
                ),
            )
        }
    }

    companion object {
        private const val CACHE_FRESH_MS = 20 * 60_000L
        private const val MAX_ITEMS_PER_FEED = 12
        private const val MAX_CACHED_ARTICLES = 100

        /** Parses RSS 2.0 `<item>` or Atom `<entry>` XML into clean plain-text [RssArticle]s. */
        internal fun parseFeedXml(
            xml: String,
            source: RssFeedSource,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): List<RssArticle> {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isExpandEntityReferences = false
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = runCatching {
                factory.newDocumentBuilder().parse(InputSource(StringReader(xml.trim())))
            }.getOrNull() ?: return emptyList()

            val rssNodes = doc.getElementsByTagName("item")
            val nodes = if (rssNodes.length > 0) rssNodes else doc.getElementsByTagName("entry")
            val results = ArrayList<RssArticle>(MAX_ITEMS_PER_FEED)

            for (i in 0 until nodes.length) {
                if (results.size >= MAX_ITEMS_PER_FEED) break
                val element = nodes.item(i) as? Element ?: continue
                val title = cleanHtmlText(firstChildText(element, listOf("title")))
                if (title.isBlank()) continue

                val link = extractLink(element)
                val summaryRaw = listOf("description", "summary", "content:encoded", "content")
                    .mapNotNull { firstChildText(element, listOf(it)).takeIf(String::isNotBlank) }
                    .maxByOrNull { it.length }
                    .orEmpty()
                val summary = cleanHtmlText(summaryRaw).take(600)
                val pubDate = firstChildText(element, listOf("pubDate", "published", "updated", "dc:date"))
                    .trim()
                    .take(32)
                val id = "${source.id}_${(link.ifBlank { title }).hashCode()}"
                results.add(
                    RssArticle(
                        id = id,
                        title = title,
                        link = link,
                        sourceName = source.name,
                        category = source.category,
                        summary = summary,
                        pubDateText = pubDate,
                        fetchedAtEpochMs = nowEpochMs,
                    ),
                )
            }
            return results
        }

        private fun firstChildText(parent: Element, tagNames: List<String>): String {
            for (tag in tagNames) {
                val list = parent.getElementsByTagName(tag)
                if (list.length > 0) {
                    val value = list.item(0)?.textContent?.trim().orEmpty()
                    if (value.isNotEmpty()) return value
                }
            }
            return ""
        }

        private fun extractLink(parent: Element): String {
            val links = parent.getElementsByTagName("link")
            for (i in 0 until links.length) {
                val el = links.item(i) as? Element ?: continue
                val href = el.getAttribute("href").trim()
                if (href.isNotEmpty()) return href
                val text = el.textContent.trim()
                if (text.isNotEmpty()) return text
            }
            return ""
        }

        internal fun cleanHtmlText(raw: String): String {
            return raw
                .replace(Regex("<[^>]*>"), " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
