package app.wetty

import org.junit.Assert.*
import org.junit.Test

class ReadingTest {
    @Test fun topicsCoverTheLibraryOnceAndKeepItsOrder() {
        assertEquals(Article.entries, ArticleTopic.All.articles)
        val groups = ArticleTopic.entries.filter { it != ArticleTopic.All }
        assertTrue(groups.all { it.articles.isNotEmpty() })
        assertEquals(Article.entries.size, groups.sumOf { it.articles.size })
        assertEquals(Article.entries.toSet(), groups.flatMap { it.articles }.toSet())
        assertEquals(listOf(Article.Sleep, Article.WindDown, Article.Breathing), ArticleTopic.Rest.articles)
        assertEquals(listOf(Article.Changes, Article.Dryness), ArticleTopic.Intimate.articles)
        assertTrue(ArticleTopic.Cycle.articles.containsAll(listOf(Article.Diary, Article.History, Article.Patterns)))
        assertTrue(ArticleTopic.Wellbeing.articles.containsAll(listOf(Article.Headache, Article.Nausea, Article.BackPain)))
    }

    @Test fun libraryKeepsOldBookmarksAndEachNewArticleCanBeSavedSeparately() {
        val byId = Article.entries.associateBy { it.id }
        assertEquals(Article.entries.size, byId.size)
        assertEquals(listOf(Article.Sleep, Article.Diary, Article.History),
            listOf("sleep", "diary", "history").map(byId::get))
        assertTrue(byId.size >= 10)
        for (article in byId.values) {
            assertTrue(article.address.startsWith("https://"))
            assertTrue(article.paragraphs.size >= 3)
        }
    }
}
