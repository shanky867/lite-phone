package com.litephone.app.data

import com.litephone.app.domain.model.RssFeedSource

/**
 * Curated directory of 54 calm, high-signal RSS feeds across categories so users can
 * subscribe without leaving the launcher.
 */
object RssCatalog {

    val categories: List<String> = listOf(
        "Tech",
        "World News",
        "Science",
        "Finance",
        "Design",
        "Culture",
        "Productivity",
        "Sports",
    )

    val curatedFeeds: List<RssFeedSource> = listOf(
        // Tech (10)
        RssFeedSource("hn", "Hacker News", "Tech", "https://hnrss.org/frontpage"),
        RssFeedSource("verge", "The Verge", "Tech", "https://www.theverge.com/rss/index.xml"),
        RssFeedSource("ars", "Ars Technica", "Tech", "https://feeds.arstechnica.com/arstechnica/index"),
        RssFeedSource("techcrunch", "TechCrunch", "Tech", "https://techcrunch.com/feed/"),
        RssFeedSource("wired", "WIRED", "Tech", "https://www.wired.com/feed/rss"),
        RssFeedSource("lobsters", "Lobsters", "Tech", "https://lobste.rs/rss"),
        RssFeedSource("404media", "404 Media", "Tech", "https://www.404media.co/rss/"),
        RssFeedSource("android_dev", "Android Developers", "Tech", "https://android-developers.googleblog.com/feeds/posts/default"),
        RssFeedSource("simonw", "Simon Willison", "Tech", "https://simonwillison.net/atom/everything/"),
        RssFeedSource("eff", "EFF Deeplinks", "Tech", "https://www.eff.org/rss/updates.xml"),

        // World News (8)
        RssFeedSource("bbc_world", "BBC World", "World News", "https://feeds.bbci.co.uk/news/world/rss.xml"),
        RssFeedSource("npr_world", "NPR News", "World News", "https://feeds.npr.org/1001/rss.xml"),
        RssFeedSource("guardian", "The Guardian", "World News", "https://www.theguardian.com/world/rss"),
        RssFeedSource("aljazeera", "Al Jazeera", "World News", "https://www.aljazeera.com/xml/rss/all.xml"),
        RssFeedSource("ap_top", "AP Top News", "World News", "https://rsshub.app/apnews/topics/apf-topnews"),
        RssFeedSource("reuters_world", "DW World", "World News", "https://rss.dw.com/rdf/rss-en-world"),
        RssFeedSource("france24", "France 24", "World News", "https://www.france24.com/en/rss"),
        RssFeedSource("csmonitor", "Christian Science Monitor", "World News", "https://rss.csmonitor.com/feeds/all"),

        // Science (8)
        RssFeedSource("nature", "Nature", "Science", "https://www.nature.com/nature.rss"),
        RssFeedSource("quanta", "Quanta Magazine", "Science", "https://api.quantamagazine.org/feed/"),
        RssFeedSource("nasa", "NASA Breaking News", "Science", "https://www.nasa.gov/rss/dyn/breaking_news.rss"),
        RssFeedSource("sciencedaily", "ScienceDaily", "Science", "https://www.sciencedaily.com/rss/all.xml"),
        RssFeedSource("newscientist", "New Scientist", "Science", "https://www.newscientist.com/feed/home/"),
        RssFeedSource("physorg", "Phys.org", "Science", "https://phys.org/rss-feed/"),
        RssFeedSource("mit_news", "MIT News", "Science", "https://news.mit.edu/rss/topic/science-technology-and-society"),
        RssFeedSource("space", "Space.com", "Science", "https://www.space.com/feeds/all"),

        // Finance (6)
        RssFeedSource("ft_home", "Financial Times", "Finance", "https://www.ft.com/rss/home"),
        RssFeedSource("economist", "The Economist", "Finance", "https://www.economist.com/finance-and-economics/rss.xml"),
        RssFeedSource("cnbc_top", "CNBC Top News", "Finance", "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114"),
        RssFeedSource("wsj_world", "WSJ World", "Finance", "https://feeds.a.dj.com/rss/RSSWorldNews.xml"),
        RssFeedSource("morningbrew", "MarketWatch", "Finance", "https://feeds.content.dowjones.io/public/rss/mw_topstories"),
        RssFeedSource("marginalrev", "Marginal Revolution", "Finance", "https://feeds.feedburner.com/marginalrevolution/feed"),

        // Design (6)
        RssFeedSource("smashing", "Smashing Magazine", "Design", "https://www.smashingmagazine.com/feed/"),
        RssFeedSource("css_tricks", "CSS-Tricks", "Design", "https://css-tricks.com/feed/"),
        RssFeedSource("dezeen", "Dezeen", "Design", "https://www.dezeen.com/feed/"),
        RssFeedSource("itsnicethat", "It's Nice That", "Design", "https://www.itsnicethat.com/rss"),
        RssFeedSource("kottke", "kottke.org", "Design", "https://feeds.kottke.org/main"),
        RssFeedSource("swissmiss", "swissmiss", "Design", "https://www.swiss-miss.com/feed"),

        // Culture (6)
        RssFeedSource("aeon", "Aeon Essays", "Culture", "https://aeon.co/feed.rss"),
        RssFeedSource("brainpickings", "The Marginalian", "Culture", "https://www.themarginalian.org/feed/"),
        RssFeedSource("newyorker", "The New Yorker", "Culture", "https://www.newyorker.com/feed/everything"),
        RssFeedSource("atlantic", "The Atlantic", "Culture", "https://www.theatlantic.com/feed/all/"),
        RssFeedSource("longreads", "Longreads", "Culture", "https://longreads.com/feed/"),
        RssFeedSource("openculture", "Open Culture", "Culture", "https://www.openculture.com/feed"),

        // Productivity & Deep Work (5)
        RssFeedSource("calnewport", "Cal Newport", "Productivity", "https://calnewport.com/feed/"),
        RssFeedSource("zenhabits", "Zen Habits", "Productivity", "https://zenhabits.net/feed/"),
        RssFeedSource("farnamstreet", "Farnam Street", "Productivity", "https://fs.blog/feed/"),
        RssFeedSource("paulgraham", "Paul Graham Essays", "Productivity", "http://www.aaronsw.com/2002/feeds/pgessays.rss"),
        RssFeedSource("jamesclear", "James Clear", "Productivity", "https://jamesclear.com/feed"),

        // Sports (5)
        RssFeedSource("espn_top", "ESPN Top Headlines", "Sports", "https://www.espn.com/espn/rss/news"),
        RssFeedSource("bbc_sport", "BBC Sport", "Sports", "https://feeds.bbci.co.uk/sport/rss.xml"),
        RssFeedSource("f1_autosport", "Autosport F1", "Sports", "https://www.autosport.com/rss/f1/news/"),
        RssFeedSource("nba_espn", "ESPN NBA", "Sports", "https://www.espn.com/espn/rss/nba/news"),
        RssFeedSource("soccer_guardian", "Guardian Football", "Sports", "https://www.theguardian.com/football/rss"),
    )

    fun allAvailableFeeds(customFeeds: List<RssFeedSource>): List<RssFeedSource> =
        curatedFeeds + customFeeds
}
