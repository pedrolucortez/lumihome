package com.personalcontrol.center.integrations.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RssNewsParserTest {

    @Test
    fun parse_rssFeedStripsHtmlAndDecodesEntities() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Teste</title>
                <item>
                  <title>Novo &quot;tablet&quot; chega ao Brasil &amp; surpreende</title>
                  <description><![CDATA[<p>Resumo <b>importante</b> sobre o lançamento.</p>]]></description>
                  <link>https://example.com/noticia-1</link>
                  <pubDate>Tue, 30 Dec 2026 12:00:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = RssNewsParser.parse(xml, "FonteTeste")
        assertEquals(1, items.size)
        assertEquals("Novo \"tablet\" chega ao Brasil & surpreende", items[0].title)
        assertEquals("Resumo importante sobre o lançamento.", items[0].summary)
        assertEquals("https://example.com/noticia-1", items[0].link)
        assertEquals("FonteTeste", items[0].source)
    }

    @Test
    fun parse_atomFeedReadsEntryHrefLink() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Atualização de energia</title>
                <summary>Economia de 20% com automação residencial.</summary>
                <link rel="alternate" href="https://example.com/atom-1" />
                <updated>2026-12-30T10:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()

        val items = RssNewsParser.parse(xml, "AtomFonte")
        assertEquals(1, items.size)
        assertEquals("Atualização de energia", items[0].title)
        assertEquals("https://example.com/atom-1", items[0].link)
        assertTrue(items[0].summary.contains("automação"))
    }
}
