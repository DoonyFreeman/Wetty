# Rose в Jetpack Compose — привязка к макетам

Приложение к [плану реализации](2026-12-18-wetty-rose.md). Здесь собраны ориентиры с PNG, стартовые параметры прототипа и фрагменты Kotlin. Они не компилировались в Android-проекте. Решение о сходстве принимаем по снимкам устройства и видео.

## Правило для каждого утверждённого экрана

В том же изменении, в котором фиксируем выбор, добавить сюда ссылку на неизменённый PNG, размер исходника, контрольные координаты, дерево компонентов и их файлы, состояния и действия, слои материала, отдельные ресурсы, движение и способ сравнения. Отделить замеры от предлагаемых значений. Отметить расхождения с соседними экранами и указать, какой образец имеет приоритет. До выбора сохранять только варианты.

## Координаты и общая основа

Отсчёт от верхнего левого угла PNG. Числа приблизительные, в пикселях образца. Контрольная ширина 390 dp — условие сравнения, фактическую ширину берём из ограничений Compose. Системные области вычитаем один раз. Все экраны используют одну панель из главного макета. На более высоком экране дополнительная высота остаётся у содержимого над панелью. Рост шрифта и безопасные отступы имеют приоритет над совпадением координат.

| Образец | Контрольные точки исходника | Компоновка при ширине 390 dp |
| --- | --- | --- |
| [Сегодня](../../concepts/home-rose.png) 852 × 1846 | Лента недели y 280–375. Кольцо x 75–765, y 395–1090. Кнопка x 74–778, y 1190–1310. Панель x 18–834, y 1624–1786 | Кольцо 316 dp. Кнопка 322 × 55 dp. Панель 374 × 74 dp. Зазор до системной области около 8 dp |
| [Календарь](../../concepts/calendar-diary.png) 852 × 1846 | Сетка в панели x 17–835, y 181–985. Центры столбцов x 94–756. Выдвижная карточка от y 1010 | Поля 8 dp, панель около 374 dp. Шаг столбца 50–51 dp, строки около 46 dp. В реализации стремиться к 48 dp по вертикали. Зазор до карточки 12 dp |
| [Добавить](../../concepts/quick-add-grid-compact.png) 934 × 1685 | Панель x 30–905, y 855–1480. Верх капельки y 691. Кнопка x 76–858, y 992–1082. Ряды y 1106–1248 и 1270–1415 | Поля 12 dp. Ширина панели 366 dp. Капля выступает на 68 dp. Кнопка визуально 38 dp внутри зоны касания 48 dp. Плитка около 105 × 60 dp, зазор 10 dp |
| [Дневник](../../concepts/diary-2-categories.png) 852 × 1846 | «Мои отметки» x 26–826, y 439–643. Капля x 625–775, y 306–507. Категории y 674–1564. Симптомы y 805–1107 | Поля 12 dp, сводка от 93 dp, капля 69 × 92 dp выступает на 61 dp. Зазор 14 dp. Заголовок строки 50–60 dp |
| [Аналитика](../../concepts/analytics-2-chart.png) 934 × 1684 | Фильтр x 40–896, y 200–283. График x 18–916, y 314–969. История y 995–1436 | Фильтр 358 × 35 dp в зоне касания 48 dp. Поля карточек 8 dp, высоты от 274 и 184 dp, зазор 11 dp |
| [Для тебя](../../concepts/for-you-insights.png) 853 × 1844 | Вкладки x 35–819, y 210–312. Наблюдение x 26–826, y 355–921. Статьи y 1065–1262 и 1287–1486 | Поля 12 dp, вкладки 358 × 47 dp в зоне 48 dp. Карточка от 259 dp, строки статей от 90 dp, зазор 12 dp |
| [Настройки](../../concepts/settings-groups.png) 934 × 1684 | Капля x 80–215, y 165–325. Плашка имени x 237–463, y 208–290. Панели x 30–904, y 420–659, 748–983 и 1072–1405 | Капля 56 × 67 dp, плашка высотой 34 dp внутри зоны 48 dp. Поля 12 dp, ширина групп 365 dp, высота строк от 48 dp |

Использовать масштаб только для начальной настройки графики. Не умножать координаты y на отношение высот экранов. Для сравнения нижних панелей совмещать нижнюю кромку. При одном и том же размере экрана и шрифта стартовый допуск — 4 dp для ключевых границ и центров. Блики и цвет сверять отдельно. Это предложенный порог, не результат замеров на A56.

## Материал и ресурсы

В `core/designsystem/rose/GlassSurface.kt` разделить внешний слой тени, внутреннюю заливку с кромкой и содержимое. Обрезать только заливку. Лапки и внешнюю тень рисовать вне обрезки. В `RoseTokens.kt` хранить значения для светлого стекла, насыщенной кнопки и выбранной линзы. Ниже пример внутреннего слоя из [drawWithCache](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers). Координаты внутри DrawScope в px. Значение progress меняется от 0 до 1, читается в отрисовке.

```kotlin
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.roseGlass(radius: Dp, progress: () -> Float): Modifier =
    drawWithCache {
        val r = radius.toPx().coerceIn(0f, size.minDimension / 2f)
        val corner = CornerRadius(r, r)
        val fill = Brush.verticalGradient(listOf(
            Color(0xE6FFFBFE), Color(0xA6FFE2EC), Color(0xCCFFD6E6)
        ))
        val rim = Brush.linearGradient(listOf(
            Color.White, Color(0x99F9C6F8), Color(0xD9FFFFFF)
        ))
        val stroke = Stroke(width = 1.dp.toPx())
        val shine = Brush.horizontalGradient(listOf(
            Color.Transparent, Color.White, Color.Transparent
        ), 0f, size.width * 0.32f)
        onDrawBehind {
            drawRoundRect(fill, cornerRadius = corner)
            drawRoundRect(rim, cornerRadius = corner, style = stroke)
            val x = size.width * (0.18f + 0.30f * progress().coerceIn(0f, 1f))
            val y = 2.dp.toPx()
            drawContext.canvas.save()
            try {
                drawContext.canvas.translate(x, y)
                drawLine(shine, Offset.Zero, Offset(size.width * 0.32f, 0f), 1.5.dp.toPx())
            } finally {
                drawContext.canvas.restore()
            }
        }
    }
```

Пример рассчитан на широкую панель. Для маленьких круглых кнопок вести отражение по дуге. Добавить тень до обрезки, затем внутреннюю тень, не закрывая подписи. Если прямой блик на прототипе выглядит полоской, заменить его маской отражения с прозрачным краем, снятой с отдельного рендера стекла. Проверить на скриншоте с увеличением 200%.

Маскот, семь предметных иконок и их тени требуют собственных прозрачных ресурсов. Подготовить из одной сцены с общим светом. Первым сверить один рендер капельки и одну плитку «Симптомы». Точную форму глаз, лапок, бликов и пузырьков нельзя восстановить из PNG автоматически. В Compose оставить текст, выделение, линии графиков и календарную сетку. Не запекать их в картинки. Для повторного использования фона стекла с растяжением оставить кромки фиксированными.

## Раскладка и поведение

**Сегодня.** В `feature/home/TodayScreen.kt` использовать Box с неподвижной RoseBottomBar снизу и LazyColumn с отступом на высоту панели. Кольцо — квадратный Box по центру. Внутри Canvas, затем вертикальная группа из персонажа, заголовка, счётчика и дат. При ширине 390 dp высота персонажа около 158 dp. Не привязывать текст к пикселям Canvas. Для номера дня от 1 до N угол маркера в градусах равен −90 + 360 × (день − 1) / N при начале отсчёта сверху. На рисунке маркер условный. При отсутствии N оставить фон кольца без маркера.

**Календарь.** В `feature/calendar/MonthGrid.kt` разбить месяц на недели с понедельника. В каждой строке фоновый Canvas и поверх семь равных кнопок. Для каждой полосы ограничить индексы текущей неделей. В строке 7–13 декабря прогноз 7–10 занимает столбцы 0–3. Диапазон 24–28 переносится через воскресенье. Обводка прогноза через PathEffect.dashPathEffect, выбранная дата отдельной линзой, сердечко на переднем плане. Под сеткой DaySheet с заголовком и реальными отметками. При шести неделях дать списку прокрутку. Переключение дня за 160 мс, без повторного появления панели.

**Быстрое меню.** В `feature/quickadd/QuickAddSheet.kt` поместить карточку над доком, в отдельном Box поверх приглушённого предыдущего экрана. Родитель резервирует 68 dp над карточкой для персонажа. Нижняя панель видна, на время раскрытия доступно закрытие крестиком или системным возвратом. Высота определяется детьми. Для сетки использовать две Row, по три элемента с weight(1f). При узком экране или увеличенном шрифте разрешить рост плиток. Пример раскладки шести действий без жёстких координат.

```kotlin
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun RoseQuickGrid(tile: @Composable (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(2) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { col ->
                    Box(Modifier.weight(1f).heightIn(min = 60.dp)) {
                        tile(row * 3 + col)
                    }
                }
            }
        }
    }
}
```

Внутри плитки разместить действие с fillMaxWidth и высотой минимум 60 dp. Последовательность индексов — симптомы, настроение, близость, лекарства, показатели, заметка. Кнопка «Месячные» располагается над сеткой. На длинной подписи проверить отсутствие обрезки. В момент появления капли в меню скрывать её копию на фоне или замораживать исходный кадр, чтобы не проигрывать два клипа.

### Дневник — «Мои отметки»

В `feature/diary/DiaryScreen.kt` собрать LazyColumn из заголовка со статусом, даты со стрелками, дня цикла, сводки и единой стеклянной карточки. Внешний Box сводки не обрезать. Небольшой рендер капли с лапками закрепить справа, поверх кромки, зарезервировать под него место только в строке заголовка. Выбранные плашки разместить в FlowRow ниже, с переносом. При пустом выборе показывать «Пока нет отметок».

В карточке шесть строк в порядке образца — настроение, симптомы, близость, лекарства, показатели, заметка. Слева те же объёмные иконки, что в меню, около 36 dp. Справа шеврон. Внутренние отступы 20 dp, разделитель 1 dp. У раскрытого раздела светлая подложка с мятным оттенком, варианты «Сонливость», «Усталость», «Боль», «Вздутие», «Ещё». Выбор отмечать малиновой заливкой и галочкой. Сводка и раздел получают один набор идентификаторов на дату. После смены даты показывать статус сохранения только для текущей версии записи.

Пример поведения заголовка в `feature/diary/DiaryCategory.kt`. Родитель хранит идентификатор открытой категории. Передавать актуальные подписи состояния для TalkBack. При отключённом движении применять нулевую длительность.

```kotlin
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

@Composable
fun DiaryCategory(
    expanded: Boolean, motion: Boolean, stateLabel: String,
    toggle: () -> Unit, title: @Composable () -> Unit,
    arrow: @Composable () -> Unit, options: @Composable () -> Unit
) {
    val ms = if (motion) 180 else 0
    val angle by animateFloatAsState(
        if (expanded) 180f else 0f, tween(ms), label = "categoryArrow"
    )
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .semantics { stateDescription = stateLabel }
                .clickable(role = Role.Button, onClick = toggle)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) { title() }
            Box(Modifier.rotate(angle)) { arrow() }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(ms), expandFrom = Alignment.Top),
            exit = shrinkVertically(tween(ms), shrinkTowards = Alignment.Top)
        ) { options() }
    }
}
```

### Аналитика — линия с точками и история циклов

В `feature/analytics/AnalyticsScreen.kt` использовать LazyColumn с отступом под общую навигацию. Заголовок и экспорт, затем линза выбора периода, карточка со средним и линией, карточка истории. Легенда внизу. На образце выбраны шесть месяцев и ноябрь. Без персонажа и без столбчатой диаграммы. Для контрольной ширины 390 dp взять среднее 36 sp, заголовки 21 sp и подписи осей 12 sp.

В `CycleChart.kt` сначала выделить область под подписи и выноску. На PNG центры крайних точек x 182 и 811, шкала y 574–876 от 34 до 24 дней. Определять границы шкалы из данных с запасом, для одинаковых значений добавлять по два дня в каждую сторону. Пример построения кривой по центрам точек в локальных координатах Canvas. Горизонтальные касательные удерживают сегмент между значениями соседних точек.

```kotlin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path

fun cyclePoints(days: List<Int>, low: Int, high: Int, w: Float, h: Float): List<Offset> {
    require(high > low && w >= 0f && h >= 0f)
    return days.mapIndexed { i, value ->
        require(value in low..high)
        val x = if (days.size == 1) w / 2f else w * i / days.lastIndex
        Offset(x, h * (high - value) / (high - low))
    }
}

fun cyclePath(points: List<Offset>) = Path().apply {
    points.firstOrNull()?.let { moveTo(it.x, it.y) }
    points.zipWithNext { a, b ->
        val mid = (a.x + b.x) / 2f
        cubicTo(mid, a.y, mid, b.y, b.x, b.y)
    }
}
```

В drawWithCache сохранить путь и отдельную его копию, замкнутую до нижней оси для заливки от полупрозрачного розового к прозрачному. Линия 3 dp, точки радиусом 7 dp с радиальным бликом сверху слева. Для выделения рисовать вертикальный пунктир и выноску над числом. По касанию выбрать ближайший x, ограничить положение выноски краями карточки. При смене точки сдвигать выноску за 160 мс. Пустая серия даёт пояснение без среднего, одиночная — точку без линии. Не соединять разрывы в истории. При плотных данных разрешить горизонтальную прокрутку. Предоставить текстовые значения для TalkBack.

В `CycleHistory.kt` выводить последние три завершённых цикла по убыванию даты начала. Ширина полосы равна доступной ширине, умноженной на отношение длины цикла к максимуму в группе. Розовый участок занимает долю подтверждённых дней месячных, остальное лавандовое. Неизвестную длительность отметить отдельно. Если названия месяцев повторяются, уточнять даты начала. Для проверки взять 28, 29, 27, 30, 28, 32 дня. Среднее 29. При шкале 24–34 точки 28 должны лежать на 60% высоты от верха.

### Для тебя — «Ветти заметила»

В `feature/foryou/ForYouScreen.kt` использовать LazyColumn с отступом под общую навигацию. Каждой вкладке назначить свой LazyListState. В верхнем переключателе линза Rose движется к измеренным границам выбранного текста с полями за 220 мс. По возврату из статьи сохранить вкладку и позицию. Нижняя навигация остаётся на «Для тебя».

В `InsightCard.kt` применить общий GlassSurface. Внутренние поля слева и сверху 24 dp. Заголовок 22 sp, основной текст 18 sp. Справа отдельный прозрачный рендер капельки с книгой шириной около 164 dp и мягкой контактной тенью. Предложение для анимации — при первом показе Ветти один раз переводит взгляд с книги на читателя, затем остаётся в покое. При отключении движения показывать статичный кадр. При крупном шрифте перенести персонажа под текст и дать карточке вырасти.

Пример внутренней раскладки карточки. Заголовок занимает отдельную строку над текстом, используя свободное место слева от кончика капельки. Проверить на длинных строках. Контент и управление закладками живут отдельно от рисунка.

```kotlin
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun InsightLayout(
    heading: @Composable () -> Unit,
    textAndAction: @Composable () -> Unit,
    mascot: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 259.dp)) {
        if (maxWidth < 340.dp || LocalDensity.current.fontScale > 1.15f) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                heading()
                Spacer(Modifier.height(12.dp))
                textAndAction()
                Box(Modifier.align(Alignment.CenterHorizontally).width(120.dp)) { mascot() }
            }
        } else {
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 22.dp)
                .width(164.dp)) { mascot() }
            Column(Modifier.fillMaxWidth().padding(start = 24.dp, top = 24.dp, bottom = 18.dp)) {
                Box(Modifier.padding(end = 132.dp)) { heading() }
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().padding(end = 182.dp)) { textAndAction() }
            }
        }
    }
}
```

В `ArticleRow.kt` поставить слева обложку 94 × 76 dp со скруглением 14 dp, по центру Column с весом 1 для названия и времени, справа IconToggleButton с зоной касания 48 dp. Касание закладки меняет только сохранённость по ID статьи. Для пустого «Сохранённого» предложить перейти к статьям. Сравнить с PNG на примере «Сон и цикл» и «Как вести дневник». Для наблюдения проверить два состояния — есть подтверждающие записи и данных недостаточно. Во втором случае убрать карточку вместе с отступом.

### Настройки — компактный профиль и три группы

В `feature/settings/SettingsScreen.kt` разместить в LazyColumn заголовок с кнопкой возврата, Row с прозрачным рендером капли и плашкой имени, затем три пары из заголовка и GlassSurface. Порядок и подписи взять из [спецификации](../../discussion.md#профиль-и-настройки). Снизу учесть общую панель навигации. Имя и карандаш образуют одну кнопку. Если имя пустое, предложить «Указать имя». Длинное имя переносить, оставляя карандаш видимым.

В `SettingsGroup.kt` начать со скругления 28 dp, белой внутренней кромки, розовой контактной тени и разделителей толщиной 1 dp с полями 18 dp. Использовать семь отдельных объёмных иконок с прозрачным фоном. На ширине 390 dp центры иконок находятся около x 56 dp, начало текста x 92 dp, центры шевронов x 348 dp. Заголовки групп и строки 17 sp, значения 14 sp. По нажатию подсвечивать только строку на 120 мс без сдвига соседей. При отключённом движении менять состояние сразу.

Пример расположения содержимого строки. Весь ряд открывает один раздел. Образцы палитры и шеврон декоративны, название текущей палитры озвучивать через семантику строки. Для крупного шрифта и узкого окна переносить значение под заголовок.

```kotlin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun SettingsRow(
    open: () -> Unit,
    icon: @Composable () -> Unit,
    title: @Composable () -> Unit,
    arrow: @Composable () -> Unit,
    value: (@Composable () -> Unit)? = null
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 350.dp || LocalDensity.current.fontScale > 1.15f
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = open)
                .padding(start = 25.dp, end = 20.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(17.dp))
            Column(Modifier.weight(1f)) {
                title()
                if (stacked) value?.invoke()
            }
            if (!stacked) value?.invoke()
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { arrow() }
        }
    }
}
```

Для контрольного кадра воспроизвести три цветных кружка диаметром 21 dp с зазором 6 dp. Состояние уведомлений выводить из разрешения и включённых напоминаний. После возврата из системных настроек перечитать разрешение. При сравнении снимков отдельно проверить блики на кромках, выравнивание стрелок и отсутствие перекрытия подписи «Перенос данных».

## Проверка после каждого выбора

1. Синтетическая запись за 18 декабря. Сравнить расположение при обычном размере текста. Отдельно проверить длинное имя, пустую историю, шрифт 200% и высоту в шесть недель.
2. Сравнить зоны по отдельности — навигация, панель, персонаж, текст. Убрать из сравнения системные часы и индикаторы. Не растягивать PNG. При расхождении записать «эталон / факт / поправка» и приложить снимок после исправления.
3. Для открытия меню фиксировать кадры 0, 140 и 280 мс с помощью [часов Compose](https://developer.android.com/develop/ui/compose/testing/synchronization). Для клипа WebP отдельно проверять запись на устройстве, часы Compose не управляют декодером. Проверить отмену движения на середине.
4. Утверждённый снимок работающей сборки при фиксированных размерах использовать для регрессии. Сгенерированный PNG остаётся визуальной целью. Артефакты генерации, например неверное число делений и подписи системной области, не переносить в код.

## Приветствие — Розовый рассвет

[Эталон, фактический снимок, геометрия и состояния RoseButton](../../rose-acceptance.md). Текущий код Welcome и Sunrise находится в MainActivity.kt, материал в Rose.kt. Визуальная приёмка открыта.
