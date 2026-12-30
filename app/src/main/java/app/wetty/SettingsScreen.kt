package app.wetty

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

internal enum class SettingsPage(val title: String, val icon: Int? = null) {
    Groups("Настройки"),
    Name("Имя или прозвище"),
    Cycle("Мой цикл", R.drawable.settings_cycle),
    Notifications("Уведомления", R.drawable.settings_bell),
    Appearance("Оформление", R.drawable.settings_palette),
    Wetty("Ветти", R.drawable.wetty_blink_static),
    Privacy("Приватность", R.drawable.settings_privacy),
    Transfer("Перенос данных", R.drawable.settings_transfer),
    About("О приложении", R.drawable.settings_about)
}

@Composable
internal fun SettingsScreen(
    page: SettingsPage,
    store: ProfileStore,
    updates: UpdateViewModel,
    profile: Profile,
    enabled: Boolean,
    back: () -> Unit,
    open: (SettingsPage) -> Unit,
    saveName: (String) -> Unit,
    setPreferences: (WettyPreferences) -> Unit,
    editPeriod: () -> Unit,
    openHistory: () -> Unit,
    deleteProfile: () -> Unit,
    transfer: () -> Unit,
    importFlo: () -> Unit
) {
    val preferences = profile.preferences
    val notificationsAllowed = rememberNotificationsAllowed()
    val viewport = remember { LayoutBoundsHolder() }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = back, enabled = enabled) {
                Icon(
                    painterResource(R.drawable.ic_welcome_arrow), "Назад",
                    Modifier.size(21.dp).graphicsLayer { scaleX = -1f }, tint = Plum
                )
            }
            EditorialText(page.title, 28, Modifier.weight(1f).semantics { heading() }, bold = true)
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).layoutBounds(viewport).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                SettingsPage.Groups -> SettingsGroups(profile, enabled, notificationsAllowed, open)
                SettingsPage.Name -> NameSettings(profile.name, enabled, saveName)
                SettingsPage.Cycle -> SettingsCard {
                    val lastStart = profile.lastStart
                    EditorialText(
                        if (lastStart == null) "Добавь начало последних месячных."
                        else "Последнее начало · " + lastStart.format(fullDate),
                        18, bold = true
                    )
                    TextButton(onClick = editPeriod, enabled = enabled) {
                        Label(if (lastStart == null) "Добавить дату" else "Изменить даты", 16, true, Berry)
                    }
                    TextButton(onClick = openHistory, enabled = enabled) { Label("История циклов", 16, true, Berry) }
                    SettingsToggle("Прогноз цикла", preferences.calendarForecast, enabled) {
                        setPreferences(preferences.copy(calendarForecast = it))
                    }
                    EditorialText(
                        "Включай только для естественного цикла. Если используешь гормональную контрацепцию " +
                            "или другие средства, влияющие на цикл, оставь прогноз выключенным. " +
                            "Оценка по датам не подходит для контрацепции.",
                        15
                    )
                }
                SettingsPage.Notifications -> NotificationSettings(
                    preferences, enabled, notificationsAllowed, setPreferences
                )
                SettingsPage.Appearance -> SettingsCard {
                    QuickSettingsButton(store, enabled, "Настроить панель «+»")
                    Column(Modifier.selectableGroup()) {
                        WettyPalette.entries.forEach { palette ->
                            val active = palette == preferences.palette
                            Row(
                                Modifier.fillMaxWidth().selectable(active, enabled, role = Role.RadioButton) {
                                    setPreferences(preferences.copy(palette = palette))
                                }.heightIn(min = 52.dp).padding(horizontal = 3.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PaletteDot(palette, active)
                                EditorialText(palette.title, 17, Modifier.weight(1f), bold = active)
                                RadioButton(selected = active, onClick = null, enabled = enabled)
                            }
                        }
                    }
                }
                SettingsPage.Wetty -> {
                    key(preferences.animateWetty) {
                        TodayWetty(enabled && preferences.animateWetty, viewport,
                            Modifier.align(Alignment.CenterHorizontally).size(145.dp), reaction = R.drawable.wetty_wink)
                    }
                    SettingsCard {
                        SettingsToggle("Движение Ветти", preferences.animateWetty, enabled) {
                            setPreferences(preferences.copy(animateWetty = it))
                        }
                        EditorialText("Ветти дышит, моргает и реагирует на действия. Если системные анимации отключены, картинка остаётся неподвижной.", 15)
                    }
                }
                SettingsPage.Privacy -> {
                    AppLockSettings(enabled)
                    SettingsCard {
                        EditorialText("Данные хранятся на этом телефоне", 18, bold = true)
                        EditorialText("Обычные скриншоты доступны. Скрытие превью отдельно управляет видом Wetty в списке недавних приложений.", 15)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SettingsToggle("Скрывать превью", preferences.hideRecentPreview, enabled) {
                                setPreferences(preferences.copy(hideRecentPreview = it))
                            }
                        } else {
                            EditorialText("Скрытие превью доступно на Android 13 и новее.", 15)
                        }
                    }
                    SettingsCard {
                        EditorialText("Копии, PDF и исходные файлы Flo хранятся отдельно. При необходимости удали их из выбранных папок и облака.", 15)
                        TextButton(onClick = deleteProfile, enabled = enabled) {
                            Label("Удалить профиль", 16, true, Berry)
                        }
                    }
                }
                SettingsPage.Transfer -> {
                    SettingsCard {
                        EditorialText("Зашифрованная копия", 19, bold = true)
                        EditorialText("Создай копию и проверь её паролем до удаления старой версии. На новом телефоне выбери «Восстановить из копии».", 16)
                        TextButton(onClick = transfer, enabled = enabled) {
                            Label("Создать или восстановить копию", 16, true, Berry)
                        }
                    }
                    SettingsCard {
                        EditorialText("История из Flo", 19, bold = true)
                        TextButton(onClick = importFlo, enabled = enabled) {
                            Label("Импортировать даты месячных", 16, true, Berry)
                        }
                    }
                }
                SettingsPage.About -> {
                    val context = LocalContext.current
                    val version = remember(context) {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }
                    SettingsCard {
                        EditorialText("Wetty", 24, bold = true)
                        if (version != null) EditorialText("Версия $version", 16)
                        EditorialText("Дневник цикла и самочувствия.", 16)
                    }
                    UpdateCard(updates, enabled)
                }
            }
        }
    }
}

@Composable
internal fun PaletteDot(palette: WettyPalette, selected: Boolean) {
    Box(
        Modifier.size(22.dp)
            .background(Brush.verticalGradient(listOf(palette.glassTint, palette.swatch)), Capsule)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Berry else Color.White, Capsule)
    )
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().roseFramedGlass().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content
    )
}

@Composable
internal fun SettingsToggle(title: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = change)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EditorialText(title, 17, Modifier.weight(1f), bold = true)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun NameSettings(name: String?, enabled: Boolean, save: (String) -> Unit) {
    var draft by rememberSaveable { mutableStateOf(name.orEmpty()) }
    val focus = LocalFocusManager.current
    fun finish() {
        if (enabled) {
            focus.clearFocus()
            save(draft)
        }
    }
    SettingsCard {
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 48) draft = it },
            label = { Text("Твоё имя", fontFamily = Nunito) },
            shape = Capsule,
            enabled = enabled,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { finish() })
        )
        RoseButton("Сохранить имя", Modifier.fillMaxWidth(), enabled, onClick = ::finish)
    }
}
