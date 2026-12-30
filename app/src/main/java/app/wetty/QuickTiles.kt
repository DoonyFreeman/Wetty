package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun QuickTiles(
    items: List<QuickItem>,
    entry: DayEntry,
    periodRecorded: Boolean,
    enabled: Boolean,
    onOpen: (QuickItem) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 244.dp) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item ->
                        val marked = item.hasRecord(entry, periodRecorded)
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(shape)
                                .background(if (marked) Color(0xFFFFF1F6) else Color.White)
                                .border(1.dp, if (marked) Berry else Plum.copy(.12f), shape)
                                .clickable(enabled, role = Role.Button) { onOpen(item) }
                                .semantics { if (marked) stateDescription = "Есть запись" },
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = item.category?.icon ?: R.drawable.ic_tab_calendar
                            if (columns == 1) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(icon), null, Modifier.size(36.dp))
                                    EditorialText(item.title, 16, Modifier.weight(1f).padding(start = 10.dp, end = 22.dp), true)
                                }
                            } else {
                                Column(Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painterResource(icon), null, Modifier.size(48.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Label(item.title, 16, true)
                                }
                            }
                            if (marked) {
                                Box(Modifier.align(Alignment.TopEnd).padding(8.dp).clearAndSetSemantics {}) {
                                    Label("✓", 15, true, Berry)
                                }
                            }
                        }
                    }
                    if (row.size < columns && items.size > 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
