package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun DateStep(
    today: LocalDate,
    start: LocalDate?,
    saving: Boolean,
    error: Boolean,
    onSelect: (LocalDate?) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    val futureStart = start != null && start > today
    BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
        val sectionGap = (maxHeight * .043f).coerceIn(18.dp, 38.dp)
        val buttonHeight = maxOf(60.dp, maxWidth * .151f)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = onBack,
                    enabled = !saving,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 11.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_welcome_arrow), "Назад",
                        Modifier.size(23.dp).graphicsLayer { scaleX = -1f }, tint = Plum
                    )
                }
                Label("Wetty", 37)
            }
            Spacer(Modifier.height(sectionGap))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.semantics { heading() }) {
                    Label("Когда начались\nпоследние месячные?", 29)
                }
                Spacer(Modifier.height(8.dp))
                Label("Выбери первый день. Если не помнишь, можно пропустить.", 17)
            }
            Spacer(Modifier.height(sectionGap))
            DateGrid(
                today, start.takeUnless { futureStart },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                select = onSelect
            )
            FlowRow(
                Modifier.fillMaxWidth(.86f).heightIn(min = 52.dp),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (start != null) {
                    Label(start.format(fullDate), 17, true)
                    TextButton(onClick = { onSelect(null) }, enabled = !saving) { Label("Убрать дату", 15) }
                }
            }
            if (error || futureStart) {
                Box(Modifier.fillMaxWidth(.86f).padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Label(
                        if (futureStart) "Выбери сегодняшнюю или прошедшую дату."
                        else "Не удалось сохранить данные. Попробуй ещё раз.",
                        16, true
                    )
                }
            }
            RoseButton(
                if (start == null) "Продолжить без даты" else "Сохранить",
                Modifier.fillMaxWidth(.86f).heightIn(min = buttonHeight),
                enabled = !saving && !futureStart,
                trailingIcon = {
                    Icon(painterResource(R.drawable.ic_welcome_arrow), null, Modifier.size(24.dp), tint = Color.White)
                },
                onClick = onContinue
            )
        }
    }
}
