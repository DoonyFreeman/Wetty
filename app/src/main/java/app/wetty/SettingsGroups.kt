package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsGroups(
    profile: Profile,
    enabled: Boolean,
    notificationsAllowed: Boolean,
    open: (SettingsPage) -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(R.drawable.wetty_blink_static), null,
            Modifier.size(80.dp).graphicsLayer {
                scaleX = 1.24f
                scaleY = 1.24f
            }, colorFilter = wettyStillLight)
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
        SettingsRow(SettingsPage.Notifications, enabled, open) {
            val label = when {
                !profile.preferences.hasReminders -> "Выкл."
                !notificationsAllowed -> "Пауза"
                else -> "Вкл."
            }
            EditorialText(label, 14)
        }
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
            Image(painterResource(checkNotNull(page.icon)), null,
                Modifier.size(if (compact) 32.dp else 38.dp).graphicsLayer {
                    val scale = if (page == SettingsPage.Wetty) 1.32f else 1f
                    scaleX = scale
                    scaleY = scale
                }, colorFilter = if (page == SettingsPage.Wetty) wettyStillLight else null)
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
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = if (LocalWettyPalette.current == WettyPalette.LightRose) Plum.copy(.12f) else Color.White.copy(.8f))
}
