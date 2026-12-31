package app.wetty

internal enum class ArticleTopic(val title: String) {
    All("Все"), Cycle("Цикл"), Rest("Сон и отдых"), Wellbeing("Самочувствие"), Intimate("Интимное здоровье");

    val articles: List<Article> get() = Article.entries.filter { this == All || it.topic == this }
}

private val Article.topic: ArticleTopic get() = when (this) {
    Article.Diary, Article.History, Article.Patterns, Article.Comfort -> ArticleTopic.Cycle
    Article.Sleep, Article.WindDown, Article.Breathing -> ArticleTopic.Rest
    Article.Changes, Article.Dryness -> ArticleTopic.Intimate
    Article.Headache, Article.Bloating, Article.Nausea, Article.Dizziness,
    Article.Constipation, Article.BreastTenderness, Article.BackPain -> ArticleTopic.Wellbeing
}
