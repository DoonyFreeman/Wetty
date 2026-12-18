package app.wetty

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    companion object { private var shared: ProfileStore? = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = shared ?: ProfileStore(applicationContext).also { shared = it }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Berry, onSurface = Plum, surface = Rose)) {
                Box(Modifier.fillMaxSize().roseBackdrop().safeDrawingPadding().imePadding(),
                    contentAlignment = Alignment.Center) {
                    Setup(store)
                }
            }
        }
    }
}

private enum class Step { Loading, Welcome, Name, Date, Today }
private val onboardingButton = Modifier.fillMaxWidth().padding(horizontal = 26.dp)
private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))

@Composable
private fun Setup(store: ProfileStore) {
    var step by remember { mutableStateOf(Step.Loading) }
    var saved by remember { mutableStateOf<Profile?>(null) }
    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf<LocalDate?>(null) }
    var error by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycle = androidx.activity.compose.LocalActivity.current as MainActivity
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }

    fun showProfile(profile: Profile?) {
        saved = profile
        name = profile?.name.orEmpty()
        start = profile?.lastStart
        step = if (profile == null) Step.Welcome else Step.Today
    }

    LaunchedEffect(retry) {
        error = false
        try { showProfile(store.profile.first()) } catch (_: IOException) { error = true }
    }
    fun persist(profile: Profile?) {
        if (saving) return
        saving = true
        error = false
        scope.launch {
            try {
                store.save(profile)
                showProfile(profile)
            } catch (_: IOException) {
                error = true
            } finally { saving = false }
        }
    }
    fun back() {
        if (saving) return
        error = false
        if (step == Step.Date) step = Step.Name else showProfile(saved)
    }
    BackHandler(step == Step.Name || step == Step.Date || saving) { back() }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Label("Удалить профиль?", 22, true) },
            text = { Label("Имя и дата начала месячных будут удалены с этого устройства.") },
            confirmButton = { TextButton({ confirm = false; persist(null) }) { Label("Удалить", bold = true) } },
            dismissButton = { TextButton({ confirm = false }) { Label("Отмена") } })
    }

    val onboarding = updateTransition(step, label = "onboarding")
    onboarding.AnimatedContent(transitionSpec = {
        (fadeIn(tween(130, delayMillis = 130)) + slideInVertically(tween(160, delayMillis = 130)) { it / 28 })
            .togetherWith(fadeOut(tween(110, delayMillis = 72)))
    }) { page ->
        fun acceptsPrimaryAction() = step == page && onboarding.currentState == page
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(12.dp))
            if (error) Label("Не удалось получить доступ к данным. Попробуй ещё раз.", 16, true)
            when (page) {
                Step.Loading -> if (error) RoseButton("Повторить", onboardingButton) { if (acceptsPrimaryAction()) retry++ } else CircularProgressIndicator()
                Step.Welcome -> {
                    Label("Wetty", 36)
                    Sunrise()
                    Label("Привет, я Ветти!", 36)
                    Box(Modifier.padding(horizontal = 32.dp, vertical = 18.dp)) {
                        Label("Помогу следить за циклом и замечать, как меняется самочувствие.", 20, true)
                    }
                    Spacer(Modifier.height(14.dp))
                    RoseButton("Давай познакомимся  →", onboardingButton) { if (acceptsPrimaryAction()) step = Step.Name }
                    Spacer(Modifier.height(18.dp))
                    Label("Данные хранятся на телефоне", 15)
                }
                Step.Name -> {
                    Label("Wetty", 30)
                    Sunrise(.68f)
                    Label("Как тебя называть?", 29)
                    Spacer(Modifier.height(10.dp))
                    Label("Подойдёт имя или прозвище", 16)
                    OutlinedTextField(name, { if (it.length <= 48) name = it },
                        modifier = Modifier.fillMaxWidth().padding(26.dp),
                        singleLine = true, shape = Capsule, textStyle = TextStyle(fontFamily = Nunito, fontSize = 19.sp),
                        placeholder = { Label("Твоё имя") })
                    RoseButton(if (name.isBlank()) "Продолжить без имени" else "Дальше  →", onboardingButton) { if (acceptsPrimaryAction()) step = Step.Date }
                    TextButton({ back() }) { Label("Назад") }
                }
                Step.Date -> {
                    Label("Когда начались\nпоследние месячные?", 28)
                    Spacer(Modifier.height(12.dp))
                    Label("Если не помнишь, можно пропустить.", 16)
                    DateGrid(today, start) { start = it }
                    Label(start?.format(fullDate) ?: "Дата не выбрана", 18, true)
                    Spacer(Modifier.height(18.dp))
                    RoseButton(if (start == null) "Продолжить без даты" else "Сохранить", onboardingButton, enabled = !saving) {
                        if (!acceptsPrimaryAction()) return@RoseButton
                        val profile = profileFrom(name, start, LocalDate.now())
                        if (profile != null) persist(profile) else today = LocalDate.now()
                    }
                    if (start != null) TextButton({ start = null }) { Label("Убрать дату") }
                    TextButton({ back() }) { Label("Назад") }
                }
                Step.Today -> {
                    Label("Wetty", 30)
                    Sunrise(.8f)
                    Box(Modifier.padding(horizontal = 24.dp)) {
                        Label(saved?.name?.let { "Привет, $it!" } ?: "Привет!", 28)
                    }
                    Column(Modifier.fillMaxWidth().padding(22.dp).glass().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(today.format(fullDate), 17, true)
                        val day = saved?.dayOn(today)
                        if (day == null) Label("Дата начала не указана", 20, true)
                        else {
                            Label("День цикла", 18)
                            Label(day.toString(), 38, true, Berry)
                            Label("Начало — " + saved?.lastStart?.format(fullDate), 16)
                        }
                    }
                    RoseButton("Изменить данные", onboardingButton, enabled = !saving) {
                        if (!acceptsPrimaryAction()) return@RoseButton
                        error = false
                        step = Step.Name
                    }
                    TextButton({ confirm = true }, enabled = !saving) { Label("Удалить профиль", 15) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Sunrise(width: Float = 1f) {
    Box(Modifier.fillMaxWidth(width).aspectRatio(4f / 3)) {
        Image(painterResource(R.drawable.sunrise), null, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Rose, .14f to Color.Transparent, .86f to Color.Transparent, 1f to Rose
        )))
        if (width < 1f) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            0f to Rose, .16f to Color.Transparent, .84f to Color.Transparent, 1f to Rose
        )))
    }
}
