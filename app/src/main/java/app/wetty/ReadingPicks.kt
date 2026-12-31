package app.wetty

import java.time.LocalDate

internal data class ReadingPick(val article: Article, val reason: String? = null, val date: LocalDate? = null)

private fun DiarySymptom.reading(): Article? = when (this) {
    DiarySymptom.Insomnia -> Article.WindDown
    DiarySymptom.Sleepiness, DiarySymptom.Fatigue -> Article.Sleep
    DiarySymptom.Headache -> Article.Headache
    DiarySymptom.Bloating -> Article.Bloating
    DiarySymptom.Cramps -> Article.Comfort
    DiarySymptom.Itching, DiarySymptom.Burning -> Article.Changes
    DiarySymptom.Nausea -> Article.Nausea
    DiarySymptom.Dizziness -> Article.Dizziness
    DiarySymptom.Constipation -> Article.Constipation
    DiarySymptom.BreastTenderness -> Article.BreastTenderness
    DiarySymptom.Dryness -> Article.Dryness
    DiarySymptom.BackPain -> Article.BackPain
    else -> null
}

internal fun readingPicks(today: LocalDate, entryOn: (LocalDate) -> DayEntry?): List<ReadingPick> {
    val picks = linkedMapOf<Article, ReadingPick>()
    for (offset in 0L..13L) {
        val date = today.minusDays(offset)
        val day = entryOn(date) ?: continue
        for (symptom in day.presentSymptoms) {
            val article = symptom.reading() ?: continue
            picks.putIfAbsent(article, ReadingPick(article, symptom.title, date))
        }
        val mood = day[DiaryCategory.Mood].firstOrNull { it == "Тревога" || it == "Раздражение" || it == "Злость" }
        if (mood != null) picks.putIfAbsent(Article.Breathing, ReadingPick(Article.Breathing, mood, date))
        if (picks.size >= 3) break
    }
    // Rotate general reading without storing a reading history or inferring anything from gaps.
    val general = listOf(Article.Diary, Article.Patterns, Article.History, Article.Sleep, Article.Breathing)
    val start = Math.floorMod(today.toEpochDay(), general.size.toLong()).toInt()
    for (article in general.drop(start) + general.take(start)) {
        if (picks.size >= 3) break
        picks.putIfAbsent(article, ReadingPick(article))
    }
    return picks.values.take(3)
}
