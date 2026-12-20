package app.wetty

import android.os.Build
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        val store = shared ?: ProfileStore(applicationContext).also { shared = it }
        setContent { WettyApp(store, this) }
    }
}

private enum class Step { Loading, Welcome, Name, Date, Today }
private val onboardingButton = Modifier.fillMaxWidth().padding(horizontal = 26.dp)
internal val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))

@Composable
private fun WettyApp(store: ProfileStore, activity: MainActivity) {
    var profile by remember { mutableStateOf<Profile?>(null) }
    val palette = profile?.preferences?.palette ?: WettyPalette.Rose
    val showPreview = profile?.preferences?.hideRecentPreview == false
    LaunchedEffect(activity, showPreview) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(showPreview)
        }
    }
    CompositionLocalProvider(LocalWettyPalette provides palette) {
        MaterialTheme(colorScheme = lightColorScheme(primary = Berry, onSurface = Plum, surface = palette.backdrop[1])) {
            Box(
                Modifier.fillMaxSize().roseBackdrop(palette).safeDrawingPadding().imePadding(),
                contentAlignment = Alignment.Center
            ) {
                Setup(store, profile, onProfileChange = { profile = it })
            }
        }
    }
}

@Composable
private fun Setup(store: ProfileStore, saved: Profile?, onProfileChange: (Profile?) -> Unit) {
    var step by remember { mutableStateOf(Step.Loading) }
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
        onProfileChange(profile)
        name = profile?.name.orEmpty()
        start = profile?.lastStart
        step = if (profile == null) Step.Welcome else Step.Today
    }

    LaunchedEffect(retry) {
        error = false
        try { showProfile(store.profile.first()) } catch (_: IOException) { error = true }
    }
    fun persist(onFailure: (() -> Unit)? = null, onSuccess: () -> Unit = {}, transform: (Profile?) -> Profile?) {
        if (saving) return
        saving = true
        error = false
        scope.launch {
            try {
                showProfile(store.update(transform))
                onSuccess()
            } catch (_: IOException) {
                if (onFailure == null) error = true else onFailure()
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
            text = { Label("Имя, даты, дневник, закладки и настройки будут удалены с этого устройства.") },
            confirmButton = { TextButton({ confirm = false; persist { null } }) { Label("Удалить", bold = true) } },
            dismissButton = { TextButton({ confirm = false }) { Label("Отмена") } })
    }

    val onboarding = updateTransition(step, label = "onboarding")
    onboarding.AnimatedContent(transitionSpec = {
        (fadeIn(tween(130, delayMillis = 130)) + slideInVertically(tween(160, delayMillis = 130)) { it / 28 })
            .togetherWith(fadeOut(tween(110, delayMillis = 72)))
    }) { page ->
        fun acceptsPrimaryAction() = step == page && onboarding.currentState == page
        if (page == Step.Welcome) {
            Welcome(playing = step == Step.Welcome) { if (acceptsPrimaryAction()) step = Step.Name }
            return@AnimatedContent
        }
        if (page == Step.Name) {
            NameStep(
                name = name,
                onNameChange = { if (it.length <= 48) name = it },
                onBack = { if (acceptsPrimaryAction()) back() },
                onContinue = {
                    if (acceptsPrimaryAction() && !saving) step = Step.Date
                }
            )
            return@AnimatedContent
        }
        if (page == Step.Date) {
            DateStep(
                today = today,
                start = start,
                saving = saving,
                error = error,
                onSelect = { if (acceptsPrimaryAction() && !saving) start = it },
                onBack = { if (acceptsPrimaryAction()) back() },
                onContinue = {
                    if (acceptsPrimaryAction()) {
                        val currentDate = LocalDate.now()
                        val profile = profileFrom(name, start, currentDate)
                        if (profile != null) {
                            persist { current -> current ?: profile }
                        } else today = currentDate
                    }
                }
            )
            return@AnimatedContent
        }
        if (page == Step.Today) {
            saved?.let { profile ->
                MainScreen(
                    store, profile, today, saving, error,
                    onPeriodChange = { original, replacement, onFailure, onSuccess ->
                        if (acceptsPrimaryAction()) {
                            today = LocalDate.now()
                            persist(onFailure, onSuccess) { current ->
                                val value = current ?: throw IOException("Profile is unavailable")
                                if ((original != null && original !in value.periods) ||
                                    (replacement != null && value.periods.periodError(replacement, original, today) != null)
                                ) throw IOException("Period cannot be updated")
                                val remaining = value.periods.filterNot { it == original }
                                value.copy(periods = (remaining + listOfNotNull(replacement)).sortedBy { it.start })
                            }
                        }
                    },
                    onSaveName = { rawName, onSuccess ->
                        if (acceptsPrimaryAction()) {
                            val newName = rawName.trim().ifEmpty { null }
                            persist(onSuccess = onSuccess) { current ->
                                current?.copy(name = newName) ?: throw IOException("Profile is unavailable")
                            }
                        }
                    },
                    onPreferences = { preferences ->
                        if (acceptsPrimaryAction()) {
                            persist { current ->
                                current?.copy(preferences = preferences) ?: throw IOException("Profile is unavailable")
                            }
                        }
                    },
                    onDelete = { if (acceptsPrimaryAction() && !saving) confirm = true }
                )
            }
            return@AnimatedContent
        }
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (error) {
                Label("Не удалось получить доступ к данным. Попробуй ещё раз.", 16, true)
                RoseButton("Повторить", onboardingButton) { if (acceptsPrimaryAction()) retry++ }
            } else {
                CircularProgressIndicator()
            }
        }
    }
}
