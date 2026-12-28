package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val shortObservationDate = DateTimeFormatter.ofPattern("d MMMM", analyticsLocale)

@Composable
internal fun InsightCard(observation: CycleObservation, viewport: LayoutBoundsHolder, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp)) {
        EditorialText("Ветти заметила", 23, Modifier.semantics { heading() }, bold = true)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 7.dp)) {
            @Composable
            fun Reading(modifier: Modifier) {
                WettyArtwork(R.drawable.wetty_read_look, R.drawable.wetty_read_look_static,
                    modifier, viewport = viewport, entry = R.drawable.wetty_read_look_entry)
            }
            val summary =
                "Ты отмечала ${observation.symptom.inSentence} перед месячными в ${observation.matchingCycles} " +
                    "из ${observation.recordedCycles} циклов с отметками этого симптома."
            val width = maxWidth
            val fontScale = LocalDensity.current.fontScale
            if (width / fontScale >= 240.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        EditorialText(summary, 18)
                        EvidenceButton(open)
                    }
                    Reading(
                        Modifier.width(width * .46f).aspectRatio(.89f).graphicsLayer {
                            scaleX = 1.30f
                            scaleY = 1.30f
                        }
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EditorialText(summary, 17, Modifier.weight(1f))
                        Reading(Modifier.width(width * .32f).aspectRatio(1f))
                    }
                    EvidenceButton(open)
                }
            }
        }
    }
}

@Composable
private fun EvidenceButton(open: () -> Unit) {
    TextButton(onClick = open, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)) {
        Box(Modifier.background(Color(0xFFFAC9E1), Capsule).padding(horizontal = 8.dp, vertical = 5.dp)) {
            Label("Посмотреть записи  ›", 13, true)
        }
    }
}

@Composable
internal fun ObservationSources(
    observation: CycleObservation?,
    loading: Boolean,
    openDiary: (LocalDate) -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (observation == null) {
            item {
                EditorialText(if (loading) "Загружаем записи…" else "Это наблюдение больше не доступно.", 16)
            }
        } else {
            item {
                Column(Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp)) {
                    EditorialText(observation.symptom.title, 22, bold = true)
                    val from = observation.start
                    val to = observation.end
                    val firstDate = from.format(if (from.year == to.year) shortObservationDate else fullDate)
                    EditorialText(
                        "$firstDate — ${to.format(fullDate)} · ${observation.matchingCycles} из " +
                            "${observation.recordedCycles} циклов с отметками об этом симптоме",
                        15, Modifier.padding(vertical = 5.dp)
                    )
                    EditorialText(
                        "Учитываются записи за пять дней до отмеченного начала. Пропуски исключены. " +
                            "Каждый цикл считается один раз. Ниже — дни с этой отметкой.",
                        15
                    )
                }
            }
            items(observation.dates, key = { it.toEpochDay() }) { date ->
                TextButton(
                    onClick = { openDiary(date) },
                    modifier = Modifier.fillMaxWidth().glass(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        EditorialText(date.format(fullDate), 17, Modifier.weight(1f), bold = true)
                        Label("›", 22, true, Berry)
                    }
                }
            }
        }
    }
}
