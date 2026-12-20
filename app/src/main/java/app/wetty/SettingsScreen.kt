package app.wetty

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class SettingsPage(val title: String, val icon: Int? = null) {
    Groups("Настройки"),
    Name("Имя или прозвище"),
    Cycle("Мой цикл", R.drawable.settings_cycle),
    Notifications("Уведомления", R.drawable.settings_bell),
    Appearance("Оформление", R.drawable.settings_palette),
    Wetty("Ветти", R.drawable.wetty_today),
    Privacy("Приватность", R.drawable.settings_privacy),
    Transfer("Перенос данных", R.drawable.settings_transfer),
    About("О приложении", R.drawable.settings_about)
}

@Composable
internal fun SettingsScreen(
    page: SettingsPage,
    profile: Profile,
    enabled: Boolean,
    back: () -> Unit,
    open: (SettingsPage) -> Unit,
    saveName: (String) -> Unit,
    setPreferences: (WettyPreferences) -> Unit,
    editPeriod: () -> Unit,
    openHistory: () -> Unit,
    deleteProfile: () -> Unit
) {
    val preferences = profile.preferences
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
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                SettingsPage.Groups -> SettingsGroups(profile, enabled, open)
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
                }
                SettingsPage.Notifications -> SettingsCard {
                    EditorialText("Напоминания выключены", 19, bold = true)
                    EditorialText("Расписание и текст напоминаний появятся в отдельном обновлении.", 16)
                }
                SettingsPage.Appearance -> SettingsCard {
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
                    WettyPortrait(preferences.animateWetty, Modifier.align(Alignment.CenterHorizontally).size(145.dp))
                    SettingsCard {
                        SettingsToggle("Движение Ветти", preferences.animateWetty, enabled) {
                            setPreferences(preferences.copy(animateWetty = it))
                        }
                        EditorialText("Ветти слегка покачивается при появлении на экране. Учитывается системный масштаб анимаций.", 15)
                    }
                }
                SettingsPage.Privacy -> {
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
                        TextButton(onClick = deleteProfile, enabled = enabled) {
                            Label("Удалить профиль", 16, true, Berry)
                        }
                    }
                }
                SettingsPage.Transfer -> SettingsCard {
                    EditorialText("Данные пока остаются на этом телефоне", 19, bold = true)
                    EditorialText(
                        "Перенос на новый телефон через зашифрованную копию появится в отдельном обновлении.",
                        16
                    )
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
                }
            }
        }
    }
}

@Composable
private fun SettingsGroups(profile: Profile, enabled: Boolean, open: (SettingsPage) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WettyPortrait(profile.preferences.animateWetty, Modifier.size(84.dp))
        Row(
            Modifier.widthIn(max = 275.dp).clip(Capsule).background(Color(0xFFF9CFE2))
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Изменить имя") { open(SettingsPage.Name) }
                .heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                profile.name ?: "Добавить имя", Modifier.weight(1f, fill = false),
                fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 23.sp,
                color = Plum, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Icon(painterResource(R.drawable.ic_settings_edit), null, Modifier.size(21.dp), tint = Plum)
        }
    }
    SettingsGroup("Цикл и напоминания") {
        SettingsRow(SettingsPage.Cycle, enabled, open)
        SettingsDivider()
        SettingsRow(SettingsPage.Notifications, enabled, open) { EditorialText("Выкл.", 14) }
    }
    SettingsGroup("Внешний вид") {
        SettingsRow(SettingsPage.Appearance, enabled, open) {
            Row(
                Modifier.semantics { contentDescription = profile.preferences.palette.title },
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WettyPalette.entries.forEach { PaletteDot(it, it == profile.preferences.palette) }
            }
        }
        SettingsDivider()
        SettingsRow(SettingsPage.Wetty, enabled, open) {
            EditorialText(if (profile.preferences.animateWetty) "Анимация вкл." else "Анимация выкл.", 14)
        }
    }
    SettingsGroup("Данные и приложение") {
        SettingsRow(SettingsPage.Privacy, enabled, open)
        SettingsDivider()
        SettingsRow(SettingsPage.Transfer, enabled, open)
        SettingsDivider()
        SettingsRow(SettingsPage.About, enabled, open)
    }
}

@Composable
private fun SettingsGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EditorialText(title, 20, Modifier.padding(start = 7.dp).semantics { heading() }, bold = true)
        Column(Modifier.fillMaxWidth().roseFramedGlass().padding(horizontal = 6.dp, vertical = 4.dp), content = rows)
    }
}

@Composable
private fun SettingsRow(
    page: SettingsPage,
    enabled: Boolean,
    open: (SettingsPage) -> Unit,
    detail: (@Composable () -> Unit)? = null
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth / LocalDensity.current.fontScale < 302.dp
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button) { open(page) }
                .heightIn(min = 54.dp).padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(checkNotNull(page.icon)), null, Modifier.size(if (compact) 32.dp else 38.dp))
            Column(Modifier.weight(1f)) {
                EditorialText(page.title, 19, bold = true)
                if (compact) detail?.invoke()
            }
            if (!compact) detail?.invoke()
            Icon(
                painterResource(R.drawable.ic_settings_chevron), null,
                Modifier.size(if (compact) 15.dp else 17.dp), tint = Plum
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = Color.White.copy(alpha = .8f))
}

@Composable
private fun PaletteDot(palette: WettyPalette, selected: Boolean) {
    Box(
        Modifier.size(22.dp)
            .background(Brush.verticalGradient(listOf(palette.glassTint, palette.swatch)), Capsule)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Berry else Color.White, Capsule)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().roseFramedGlass().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content
    )
}

@Composable
private fun SettingsToggle(title: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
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
