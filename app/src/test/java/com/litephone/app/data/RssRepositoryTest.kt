package com.litephone.app.data

import com.litephone.app.domain.model.RssFeedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RssRepositoryTest {

    @Test
    fun `parseFeedXml extracts clean RSS 2_0 and Atom articles`() {
        val source = RssFeedSource("hn", "Hacker News", "Tech", "https://hnrss.org/frontpage")
        val rssXml = """
            <rss version="2.0">
              <channel>
                <title>Hacker News</title>
                <item>
                  <title>Minimalist &amp; Calm Computing</title>
                  <link>https://example.com/post-1</link>
                  <description>&lt;p&gt;First &lt;b&gt;paragraph&lt;/b&gt; here.&lt;/p&gt;</description>
                  <pubDate>Sun, 22 Nov 2026 10:00:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val rssArticles = RssRepository.parseFeedXml(rssXml, source, nowEpochMs = 1_000L)
        assertEquals(1, rssArticles.size)
        assertEquals("Minimalist & Calm Computing", rssArticles.first().title)
        assertEquals("https://example.com/post-1", rssArticles.first().link)
        assertTrue(rssArticles.first().summary.contains("First paragraph here."))

        val atomXml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Atom Release</title>
                <link rel="alternate" href="https://example.com/atom-1" />
                <summary>Short summary.</summary>
                <updated>2026-11-22T09:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val atomArticles = RssRepository.parseFeedXml(atomXml, source, nowEpochMs = 2_000L)
        assertEquals(1, atomArticles.size)
        assertEquals("Atom Release", atomArticles.first().title)
        assertEquals("https://example.com/atom-1", atomArticles.first().link)
        assertEquals("Short summary.", atomArticles.first().summary)
    }
}
