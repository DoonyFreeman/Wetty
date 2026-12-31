package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

private enum class LibraryTab(val title: String) {
    Featured("Подборка"), Articles("Статьи"), Saved("Сохранённое")
}

@Composable
internal fun ForYouScreen(
    store: ProfileStore,
    periods: List<Period>,
    today: LocalDate,
    overlayOpen: Boolean,
    openDiary: (LocalDate) -> Unit
) {
    val windows = remember(periods, today) { periods.observationWindows(today).takeLast(recentObservationCycles) }
    val read = rememberRead(store, windows, today) { store.observeForYou(windows, today) }
    val loadFailed = read.failed
    var bookmarkFailed by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var section by rememberSaveable { mutableStateOf(LibraryTab.Featured) }
    var topic by rememberSaveable { mutableStateOf(ArticleTopic.All) }
    val topicsScroll = rememberScrollState()
    var article by rememberSaveable { mutableStateOf<Article?>(null) }
    var evidence by rememberSaveable { mutableStateOf<DiarySymptom?>(null) }
    val lists = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()

    fun toggle(item: Article) {
        if (writing || read.data == null) return
        writing = true
        bookmarkFailed = false
        scope.launch {
            try {
                withContext(NonCancellable) {
                    store.toggleArticleSaved(item)
                }
            } catch (_: IOException) {
                bookmarkFailed = true
            } finally {
                writing = false
            }
        }
    }

    fun back() {
        when {
            article != null -> article = null
            evidence != null -> evidence = null
            else -> section = LibraryTab.Featured
        }
    }

    BackHandler(!overlayOpen && (article != null || evidence != null || section != LibraryTab.Featured), onBack = ::back)

    Column(Modifier.fillMaxSize().contentEntrance(Triple(section, topic, article ?: evidence))) {
        val currentArticle = article
        val currentEvidence = evidence
        val content = read.data
        val canBookmark = content != null && !writing && !overlayOpen
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentArticle != null || currentEvidence != null) {
                IconButton(onClick = ::back) {
                    Icon(
                        painterResource(R.drawable.ic_welcome_arrow), "Назад",
                        Modifier.size(21.dp).graphicsLayer { scaleX = -1f }, tint = Plum
                    )
                }
            }
            EditorialText(
                when {
                    currentArticle != null -> currentArticle.title
                    currentEvidence != null -> "Исходные записи"
                    else -> "Для тебя"
                },
                if (currentArticle != null || currentEvidence != null) 24 else 31,
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, bold = true
            )
            when {
                currentArticle != null -> BookmarkButton(
                    currentArticle, currentArticle.id in content?.bookmarks.orEmpty(),
                    canBookmark, onClick = { toggle(currentArticle) }
                )
                currentEvidence == null -> IconButton(onClick = { section = LibraryTab.Saved }) {
                    Icon(
                        painterResource(R.drawable.ic_article_bookmark), "Открыть сохранённое",
                        Modifier.size(25.dp), tint = Plum
                    )
                }
            }
        }
        if (loadFailed || bookmarkFailed) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorialText(
                    if (loadFailed) "Не удалось загрузить закладки и отметки."
                    else "Не удалось изменить закладку. Нажми на неё ещё раз.",
                    14, Modifier.weight(1f), color = Berry
                )
                if (loadFailed) TextButton(onClick = read::retry) { Label("Повторить", 14, true, Berry) }
            }
        }
        when {
            currentArticle != null -> key(currentArticle) { ArticleReader(currentArticle) }
            currentEvidence != null -> ObservationSources(
                content?.observation?.takeIf { it.symptom == currentEvidence },
                loading = read.loading,
                openDiary = openDiary
            )
            else -> {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 7.dp)) {
                    RoseSegments(
                        LibraryTab.entries.map { it.title }, section.ordinal, !overlayOpen,
                        weights = listOf(1f, .75f, 1.25f)
                    ) {
                        section = LibraryTab.entries[it]
                    }
                }
                if (section == LibraryTab.Articles) {
                    val palette = LocalWettyPalette.current
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(topicsScroll).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ArticleTopic.entries.forEach { option ->
                            val selected = option == topic
                            val requester = remember { BringIntoViewRequester() }
                            if (selected) {
                                LaunchedEffect(LocalDensity.current, topicsScroll.viewportSize) {
                                    requester.bringIntoView()
                                }
                            }
                            FilterChip(
                                modifier = Modifier.bringIntoViewRequester(requester),
                                selected = selected, enabled = !overlayOpen, onClick = { topic = option },
                                label = { Label(option.title, 14, selected, if (selected) Color.White else Plum) },
                                shape = Capsule,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = palette.glassTint.copy(alpha = .46f), selectedContainerColor = Berry
                                )
                            )
                        }
                    }
                }
                lists.SaveableStateProvider(if (section == LibraryTab.Articles) "articles-${topic.name}" else section.name) {
                    if (section == LibraryTab.Featured && read.loading) {
                        EditorialText(
                            "Загружаем подборку…", 15,
                            Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        return@SaveableStateProvider
                    }
                    val viewport = remember { LayoutBoundsHolder() }
                    LazyColumn(
                        Modifier.fillMaxSize().layoutBounds(viewport),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (section == LibraryTab.Featured) {
                            content?.observation?.let { observation ->
                                item("observation") { InsightCard(observation, viewport) { evidence = observation.symptom } }
                            }
                            if (content?.recordsUnavailable == true) {
                                item("unavailable") { EditorialText("Не удалось прочитать некоторые отметки дневника.", 14) }
                            }
                            item("heading") {
                                EditorialText(
                                    "Почитать сегодня", 23,
                                    Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() }, bold = true
                                )
                            }
                        }
                        val picks = when (section) {
                            LibraryTab.Featured -> content?.picks ?: readingPicks(today) { null }
                            LibraryTab.Articles -> topic.articles.map { ReadingPick(it) }
                            LibraryTab.Saved -> Article.entries.filter { it.id in content?.bookmarks.orEmpty() }
                                .map { ReadingPick(it) }
                        }
                        items(picks, key = { it.article.id }) { pick ->
                            val item = pick.article
                            ArticleRow(pick, item.id in content?.bookmarks.orEmpty(), canBookmark,
                                open = { article = item }, toggle = { toggle(item) })
                        }
                        if (section == LibraryTab.Saved && picks.isEmpty() && !loadFailed) {
                            item("empty") {
                                Box(Modifier.fillMaxWidth().roseFramedGlass().padding(16.dp)) {
                                    EditorialText(
                                        if (content == null) "Загружаем закладки…"
                                        else "Здесь появятся статьи, которые ты сохранишь.",
                                        16
                                    )
                                }
                            }
                        }
                        if (section == LibraryTab.Featured) {
                            item("all") {
                                TextButton(
                                    onClick = { section = LibraryTab.Articles },
                                    modifier = Modifier.fillMaxWidth().background(Color(0xFFFFD8E9), Capsule)
                                ) { Label("Все материалы  ›", 16, true) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleRow(pick: ReadingPick, saved: Boolean, canBookmark: Boolean, open: () -> Unit, toggle: () -> Unit) {
    val article = pick.article
    Row(
        Modifier.fillMaxWidth().roseFramedGlass().padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = open)
                .padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (LocalDensity.current.fontScale < 1.3f) {
                ArticleCover(article, Modifier.size(70.dp))
            }
            Column(Modifier.weight(1f)) {
                EditorialText(article.title, 18, bold = true)
                if (pick.reason != null && pick.date != null) {
                    EditorialText("По отметке «${pick.reason}» · ${pick.date.format(fullDate)}",
                        14, Modifier.padding(top = 4.dp))
                }
                Row(
                    Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.ic_article_clock), null, Modifier.size(16.dp), tint = Plum)
                    EditorialText("1 мин", 13)
                }
            }
        }
        BookmarkButton(article, saved, canBookmark, toggle)
    }
}

@Composable
private fun BookmarkButton(article: Article, saved: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(if (saved) R.drawable.ic_article_bookmarked else R.drawable.ic_article_bookmark),
            if (saved) "Убрать из сохранённого: ${article.title}" else "Сохранить статью: ${article.title}",
            Modifier.size(23.dp), tint = if (saved) Berry else Plum.copy(alpha = if (enabled) 1f else .45f)
        )
    }
}

@Composable
private fun ArticleReader(article: Article) {
    val viewport = remember { LayoutBoundsHolder() }
    Column(
        Modifier.fillMaxSize().layoutBounds(viewport).verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val artworkSize = 92.dp
            when (article) {
                Article.Sleep -> WettyArtwork(R.drawable.wetty_sleepy_hug, R.drawable.wetty_sleepy_hug_static,
                    displaySize = artworkSize, viewport = viewport, entry = R.drawable.wetty_sleepy_hug_entry)
                Article.Diary -> WettyArtwork(R.drawable.wetty_support, R.drawable.wetty_support_static,
                    displaySize = artworkSize, viewport = viewport, entry = R.drawable.wetty_blink_static)
                else -> ArticleCover(article, Modifier.size(artworkSize))
            }
            EditorialText("1 мин чтения", 15)
        }
        article.paragraphs.forEach { EditorialText(it, 17) }
        Column(Modifier.fillMaxWidth().roseFramedGlass().padding(14.dp)) {
            EditorialText(article.source, 15, bold = true)
            SelectionContainer { EditorialText(article.address, 13, color = Berry) }
            EditorialText("Источник сверён $articlesReviewed", 13, Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun ArticleCover(article: Article, modifier: Modifier) {
    val resource = when (article) {
        Article.Nausea -> R.drawable.quick_note
        Article.Dizziness -> R.drawable.wetty_support_static
        Article.Constipation -> R.drawable.quick_symptoms
        Article.BreastTenderness -> R.drawable.quick_period
        Article.Dryness -> R.drawable.wetty_mood_calm_static
        Article.BackPain -> R.drawable.wetty_support_static
        Article.Sleep -> R.drawable.article_sleep
        Article.Diary -> R.drawable.article_diary
        Article.History -> R.drawable.quick_period
        Article.WindDown -> R.drawable.wetty_sleepy_hug_static
        Article.Breathing -> R.drawable.wetty_mood_calm_static
        Article.Headache -> R.drawable.quick_note
        Article.Comfort -> R.drawable.wetty_support_static
        Article.Bloating -> R.drawable.quick_symptoms
        Article.Patterns -> R.drawable.quick_metrics
        Article.Changes -> R.drawable.wetty_read_look_static
    }
    Image(
        painterResource(resource), null,
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
            .background(Color(0xFFF9D2EA)),
        contentScale = ContentScale.Fit
    )
}

@Composable
internal fun EditorialText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    color: Color = Plum
) {
    Text(
        text, modifier, fontFamily = Nunito, color = color, fontSize = size.sp,
        fontWeight = when {
            bold && size >= 28 -> FontWeight.Black
            bold -> FontWeight.Bold
            else -> FontWeight.Normal
        },
        lineHeight = (size * 1.22f).sp
    )
}
