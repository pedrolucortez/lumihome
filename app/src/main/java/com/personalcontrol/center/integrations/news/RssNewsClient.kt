package com.personalcontrol.center.integrations.news

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory

data class NewsHeadline(
    val title: String,
    val summary: String,
    val link: String,
    val source: String,
    val pubDate: String,
)

data class RssNewsState(
    val feed: String = "geral",
    val items: List<NewsHeadline> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val updatedAtMs: Long = 0L,
)

data class NewsFeedDef(val id: String, val label: String, val sourceName: String, val url: String)

object RssNewsParser {
    private val htmlTagRegex = Regex("<[^>]*>")
    private val whitespaceRegex = Regex("\\s+")

    fun cleanText(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(htmlTagRegex, " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&#8211;", "–")
            .replace("&#8212;", "—")
            .replace("&#8216;", "‘")
            .replace("&#8217;", "’")
            .replace("&#8220;", "“")
            .replace("&#8221;", "”")
            .replace("&#8230;", "…")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun parse(xml: String, source: String, limit: Int = 15): List<NewsHeadline> {
        if (xml.isBlank()) return emptyList()
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml.trimStart())))
            val results = mutableListOf<NewsHeadline>()

            fun firstText(parent: Element, vararg tagNames: String): String {
                for (name in tagNames) {
                    val nodes = parent.getElementsByTagName(name)
                    if (nodes.length > 0) {
                        val content = nodes.item(0)?.textContent.orEmpty().trim()
                        if (content.isNotEmpty()) return content
                    }
                }
                return ""
            }

            fun extractLink(parent: Element): String {
                val nodes = parent.getElementsByTagName("link")
                for (i in 0 until nodes.length) {
                    val node = nodes.item(i) as? Element ?: continue
                    val href = node.getAttribute("href").trim()
                    if (href.isNotEmpty()) return href
                    val text = node.textContent.orEmpty().trim()
                    if (text.isNotEmpty()) return text
                }
                return ""
            }

            val rssItems = doc.getElementsByTagName("item")
            val entries = if (rssItems.length > 0) rssItems else doc.getElementsByTagName("entry")
            val count = minOf(entries.length, limit)
            for (i in 0 until count) {
                val el = entries.item(i) as? Element ?: continue
                val cleanTitle = cleanText(firstText(el, "title"))
                if (cleanTitle.isEmpty()) continue
                val rawSummary = firstText(el, "description", "summary", "content:encoded", "content")
                val cleanSummary = cleanText(rawSummary).take(320)
                val cleanLink = extractLink(el)
                val pubDate = firstText(el, "pubDate", "published", "updated")
                results += NewsHeadline(
                    title = cleanTitle,
                    summary = cleanSummary,
                    link = cleanLink,
                    source = source,
                    pubDate = pubDate,
                )
            }
            results
        }.getOrDefault(emptyList())
    }
}

@Singleton
class RssNewsClient @Inject constructor(
    private val httpClient: HttpClient,
) {
    private val _state = MutableStateFlow(RssNewsState())
    val state: StateFlow<RssNewsState> = _state.asStateFlow()

    private val cache = mutableMapOf<String, Pair<Long, List<NewsHeadline>>>()

    suspend fun refresh(feed: String = _state.value.feed, force: Boolean = false) = withContext(Dispatchers.IO) {
        val def = feeds.firstOrNull { it.id == feed } ?: feeds.first()
        val now = System.currentTimeMillis()
        val cached = cache[def.id]
        if (!force && cached != null && now - cached.first < CACHE_TTL_MS && cached.second.isNotEmpty()) {
            _state.value = RssNewsState(
                feed = def.id,
                items = cached.second,
                loading = false,
                error = null,
                updatedAtMs = cached.first,
            )
            return@withContext
        }
        _state.update {
            it.copy(
                feed = def.id,
                loading = true,
                error = null,
                items = if (it.feed == def.id) it.items else cached?.second.orEmpty(),
            )
        }
        try {
            val response = httpClient.get(def.url) {
                header(HttpHeaders.UserAgent, "LumiHome/1.0")
                header(HttpHeaders.Accept, "application/rss+xml, application/atom+xml, application/xml, text/xml")
            }
            if (!response.status.isSuccess()) {
                throw IllegalStateException("HTTP ${response.status.value}")
            }
            val parsed = RssNewsParser.parse(response.bodyAsText(), def.sourceName)
            if (parsed.isEmpty()) {
                throw IllegalStateException("Sem manchetes no feed")
            }
            cache[def.id] = now to parsed
            _state.value = RssNewsState(
                feed = def.id,
                items = parsed,
                loading = false,
                error = null,
                updatedAtMs = now,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = false,
                    error = if (it.items.isEmpty()) "Falha ao carregar ${def.sourceName}" else null,
                )
            }
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 15L * 60_000L

        val feeds = listOf(
            NewsFeedDef("geral", "Geral", "G1", "https://g1.globo.com/rss/g1/"),
            NewsFeedDef("tech", "Tech", "Tecnoblog", "https://tecnoblog.net/feed/"),
            NewsFeedDef("economia", "Economia", "InfoMoney", "https://www.infomoney.com.br/feed/"),
        )
    }
}
