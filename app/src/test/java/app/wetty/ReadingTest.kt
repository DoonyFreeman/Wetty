package app.wetty

import org.junit.Assert.*
import org.junit.Test

class ReadingTest {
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
