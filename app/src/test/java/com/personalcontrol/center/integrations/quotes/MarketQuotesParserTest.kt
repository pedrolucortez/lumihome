package com.personalcontrol.center.integrations.quotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketQuotesParserTest {

    @Test
    fun parseResponse_returnsOrderedUsdEurBtcQuotes() {
        val raw = """
            {
              "BTCBRL": {"code":"BTC","bid":"542300","pctChange":"-1.25"},
              "USDBRL": {"code":"USD","bid":"5.8421","pctChange":"0.42"},
              "EURBRL": {"code":"EUR","bid":"6.153","pctChange":"0.00"}
            }
        """.trimIndent()

        val quotes = MarketQuotesParser.parseResponse(raw)

        assertEquals(listOf("USD", "EUR", "BTC"), quotes.map { it.code })
        assertEquals(5.8421, quotes[0].bid, 0.0001)
        assertEquals(0.42, quotes[0].pctChange, 0.0001)
        assertEquals(6.153, quotes[1].bid, 0.0001)
        assertEquals(542300.0, quotes[2].bid, 0.1)
        assertEquals(-1.25, quotes[2].pctChange, 0.0001)
    }

    @Test
    fun parseResponse_ignoresMalformedEntriesAndBadJson() {
        assertTrue(MarketQuotesParser.parseResponse("not-json").isEmpty())
        val partial = """
            {
              "USDBRL": {"bid":"5.50","pctChange":"0.10"},
              "EURBRL": {"bid":"invalid"}
            }
        """.trimIndent()
        val quotes = MarketQuotesParser.parseResponse(partial)
        assertEquals(1, quotes.size)
        assertEquals("USD", quotes.first().code)
    }

    @Test
    fun formatHelpers_useBrazilianLocale() {
        assertEquals("R$ 5,84", MarketQuotesParser.formatBrl("USD", 5.8421))
        assertEquals("R$ 542k", MarketQuotesParser.formatBrl("BTC", 542_300.0))
        assertEquals("R$ 85,5k", MarketQuotesParser.formatBrl("BTC", 85_500.0))
        assertEquals("+0,42%", MarketQuotesParser.formatPct(0.42))
        assertEquals("-1,25%", MarketQuotesParser.formatPct(-1.25))
        assertEquals("0,00%", MarketQuotesParser.formatPct(0.0))
    }
}
