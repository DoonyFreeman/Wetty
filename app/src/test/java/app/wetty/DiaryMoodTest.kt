package app.wetty

import org.junit.Assert.assertEquals
import org.junit.Test

class DiaryMoodTest {
    @Test fun moodReplacesPreviousChoiceAndCanBeClearedWithoutChangingOtherEntries() {
        val original = DayEntry(mapOf(DiaryCategory.Note to listOf("test")))
        val sad = original.withMood("Грусть")
        val calm = sad.withMood("Спокойствие")
        assertEquals(listOf("Спокойствие"), calm[DiaryCategory.Mood])
        assertEquals(calm, calm.withMood("Спокойствие"))
        assertEquals(original, calm.withMood(null))
        val legacy = original.with(DiaryCategory.Mood, listOf("Грусть", "Радость", "Грусть"))
        assertEquals(sad, legacy.withMood("Грусть"))
    }
}
