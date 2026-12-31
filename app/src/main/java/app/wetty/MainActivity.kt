package app.wetty

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val draft by viewModels<OnboardingViewModel>()
    private val transfer by viewModels<TransferViewModel>()
    internal val updates by viewModels<UpdateViewModel>()
    internal val cycleReport by viewModels<CycleReportViewModel>()
    internal val floImport by viewModels<FloImportViewModel>()
    internal val diary by viewModels<DiaryViewModel>()
    internal val appLock by viewModels<AppLockViewModel>()
    private lateinit var appLockHost: AppLockHost
    internal var openReminderDiary by mutableStateOf(false)
        private set

    internal var openCycle by mutableStateOf<CycleReminder?>(null)
        private set

    private fun readReminder(intent: Intent) {
        if (intent.action == DiaryReminder.OPEN_CYCLE) {
            val kind = intent.getStringExtra(DiaryReminder.EXTRA_KIND)
            openCycle = CycleReminder.entries.firstOrNull { it.id == kind }
            openReminderDiary = false
            intent.action = Intent.ACTION_MAIN
        }
        if (intent.action == DiaryReminder.OPEN_DIARY) {
            openCycle = null
            openReminderDiary = true
            intent.action = Intent.ACTION_MAIN
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readReminder(intent)
    }

    internal fun reminderOpened() {
        openCycle = null
        openReminderDiary = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appLockHost = AppLockHost(this, appLock)
        readReminder(intent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        val store = (application as WettyApplication).profileStore
        setContent {
            // A new Compose dialog must never appear above the lock window on recreation.
            val content = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            if (!appLock.state.locked) {
                content.SaveableStateProvider("unlocked") { WettyApp(store, this, draft, transfer) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLockHost.started()
    }

    override fun onResume() {
        super.onResume()
        appLockHost.resumed()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!appLock.grace && appLock.state.pending == null) appLockHost.stopped(false)
    }

    override fun onPause() {
        appLockHost.paused()
        super.onPause()
    }

    override fun onStop() {
        appLockHost.stopped(isChangingConfigurations)
        super.onStop()
    }

    override fun onDestroy() {
        appLockHost.destroyed()
        super.onDestroy()
    }

    internal fun changeAppLock(enabled: Boolean) = appLockHost.changeProtection(enabled)
    internal fun appLockDeviceSecure() = appLockHost.deviceSecure
    internal fun appLockSecuritySettings() = appLockHost.securitySettings()
    internal fun clearAppLock() = appLockHost.profileDeleted()
}

private val onboardingButton = Modifier.fillMaxWidth().padding(horizontal = 26.dp)
internal val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun WettyApp(store: ProfileStore, activity: MainActivity, draft: OnboardingViewModel, transfer: TransferViewModel) {
    var profile by remember { mutableStateOf<Profile?>(null) }
    val palette = profile?.preferences?.palette ?: WettyPalette.Rose
    val showPreview = profile?.preferences?.hideRecentPreview == false && !activity.appLock.state.enabled
    LaunchedEffect(activity, showPreview) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(showPreview)
        }
    }
    CompositionLocalProvider(
        LocalWettyPalette provides palette,
        LocalWettyMotion provides (profile?.preferences?.animateWetty ?: true)
    ) {
        MaterialTheme(colorScheme = lightColorScheme(primary = Berry, onSurface = Plum, surface = palette.backdrop[1])) {
            CompositionLocalProvider(
                LocalIndication provides RoseIndication,
                LocalRippleConfiguration provides RippleConfiguration(color = Berry)
            ) {
                Box(
                    Modifier.fillMaxSize().roseBackdrop(palette).safeDrawingPadding().imePadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Setup(store, profile, draft, transfer, onProfileChange = { profile = it })
                }
            }
        }
    }
}

@Composable
private fun Setup(
    store: ProfileStore,
    saved: Profile?,
    draft: OnboardingViewModel,
    transfer: TransferViewModel,
    onProfileChange: (Profile?) -> Unit
) {
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var updatingProfile by remember { mutableStateOf(false) }
    val saving = updatingProfile || draft.saving
    var retry by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var showTransfer by rememberSaveable { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var showFloImport by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycle = androidx.activity.compose.LocalActivity.current as MainActivity
    suspend fun syncReminders(reset: Boolean = false) {
        try {
            DiaryReminder.refresh(lifecycle.applicationContext, store, reset)
        } catch (_: IOException) {
            // Profile data may be unavailable while Android is restoring access to storage.
        }
    }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
                scope.launch { syncReminders() }
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        val dateChanges = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                today = LocalDate.now()
            }
        }
        lifecycle.registerReceiver(dateChanges, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        onDispose {
            lifecycle.unregisterReceiver(dateChanges)
            lifecycle.lifecycle.removeObserver(observer)
        }
    }

    fun currentStep() = when {
        !loaded -> Step.Loading
        saved != null -> Step.Today
        else -> draft.step
    }

    LaunchedEffect(retry) {
        error = false
        try {
            var previous: Profile? = null
            store.profile.distinctUntilChanged().collect { profile ->
                // Imports and restores can change the schedule outside the screen's save action.
                if (previous != null && previous?.periods != profile?.periods) syncReminders(reset = true)
                previous = profile
                if (profile != null) draft.reset() else lifecycle.diary.clear()
                if (profile == null) {
                    lifecycle.updates.reset()
                    lifecycle.clearAppLock()
                }
                onProfileChange(profile)
                loaded = true
            }
        } catch (_: IOException) {
            loaded = false
            error = true
        }
    }
    fun persist(onFailure: (() -> Unit)? = null, onSuccess: () -> Unit = {}, transform: (Profile?) -> Profile?) {
        if (updatingProfile || draft.saving) return
        updatingProfile = true
        error = false
        scope.launch {
            try {
                withContext(NonCancellable) {
                    val profile = store.update(transform)
                    if (saved?.preferences != profile?.preferences || saved?.periods != profile?.periods) {
                        syncReminders(reset = true)
                    }
                }
                onSuccess()
            } catch (_: IOException) {
                if (onFailure == null) error = true else onFailure()
            } finally { updatingProfile = false }
        }
    }
    fun back() {
        if (updatingProfile || draft.saving) return
        if (currentStep() == Step.Date) {
            draft.error = false
            draft.step = Step.Name
        } else draft.reset()
    }
    val step = currentStep()
    BackHandler(step == Step.Name || step == Step.Date || saving) { back() }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Label("Удалить профиль?", 22, true) },
            text = { Label("Имя, даты, дневник, закладки и настройки будут удалены из Wetty. Копии, PDF и исходные файлы Flo останутся в выбранных папках.") },
            confirmButton = { TextButton({ confirm = false; persist { null } }) { Label("Удалить", bold = true) } },
            dismissButton = { TextButton({ confirm = false }) { Label("Отмена") } })
    }

    val onboarding = updateTransition(step, label = "onboarding")
    onboarding.AnimatedContent(transitionSpec = {
        (fadeIn(tween(130, delayMillis = 130)) + slideInVertically(tween(160, delayMillis = 130)) { it / 28 })
            .togetherWith(fadeOut(tween(110, delayMillis = 72)))
    }) { page ->
        fun acceptsPrimaryAction() = currentStep() == page && onboarding.currentState == page
        if (page == Step.Welcome) {
            Welcome(
                playing = step == Step.Welcome && !showTransfer,
                onRestore = { if (acceptsPrimaryAction()) showTransfer = true },
                onContinue = { if (acceptsPrimaryAction()) draft.step = Step.Name }
            )
            return@AnimatedContent
        }
        if (page == Step.Name) {
            NameStep(
                name = draft.name,
                onNameChange = { if (it.length <= 48) draft.name = it },
                onBack = { if (acceptsPrimaryAction()) back() },
                onContinue = {
                    if (acceptsPrimaryAction() && !saving) draft.step = Step.Date
                }
            )
            return@AnimatedContent
        }
        if (page == Step.Date) {
            DateStep(
                today = today,
                start = draft.start,
                saving = saving,
                error = draft.error,
                onSelect = { if (acceptsPrimaryAction() && !draft.saving) draft.start = it },
                onBack = { if (acceptsPrimaryAction()) back() },
                onContinue = {
                    if (acceptsPrimaryAction()) {
                        val currentDate = LocalDate.now()
                        val profile = profileFrom(draft.name, draft.start, currentDate)
                        if (profile != null) {
                            draft.complete(store, profile)
                        } else today = currentDate
                    }
                }
            )
            return@AnimatedContent
        }
        if (page == Step.Today) {
            saved?.let { profile ->
                val modalOpen = confirm || showTransfer || showFloImport || showReport
                MainScreen(
                    store, profile, today, saving, error, lifecycle.diary, lifecycle.updates,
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
                    onDelete = { if (acceptsPrimaryAction() && !saving) confirm = true },
                    onTransfer = {
                        if (acceptsPrimaryAction() && !saving && !lifecycle.diary.saving && lifecycle.diary.pending == null) {
                            lifecycle.diary.clear()
                            showTransfer = true
                        }
                    },
                    onImportFlo = { if (acceptsPrimaryAction() && !saving) showFloImport = true },
                    onReport = { range ->
                        if (acceptsPrimaryAction() && !saving) {
                            lifecycle.cycleReport.reset(range)
                            showReport = true
                        }
                    },
                    modalOpen = modalOpen,
                    openCycle = lifecycle.openCycle?.takeIf { acceptsPrimaryAction() && !modalOpen },
                    openReminderDiary = lifecycle.openReminderDiary && acceptsPrimaryAction() && !modalOpen,
                    onReminderOpened = lifecycle::reminderOpened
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
    if (showTransfer) {
        TransferDialog(store, transfer, saved != null) { showTransfer = false }
    }
    if (showReport) {
        CycleReportDialog(store, lifecycle.cycleReport, today) { showReport = false }
    }
    if (showFloImport) {
        FloImportDialog(store, lifecycle.floImport) { showFloImport = false }
    }
}
