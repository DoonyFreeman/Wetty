package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NameStep(
    name: String,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    editing: Boolean,
    saving: Boolean,
    error: Boolean
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    fun finish() {
        focus.clearFocus()
        keyboard?.hide()
        onContinue()
    }

    BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
        val artworkHeight = minOf(maxWidth * .72f, maxHeight * .42f)
        val buttonHeight = maxOf(60.dp, maxWidth * .151f)
        val buttonTop = maxHeight * .745f - buttonHeight / 2
        val formHeight = maxOf(0.dp, buttonTop - artworkHeight - 52.dp)

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = {
                        focus.clearFocus()
                        keyboard?.hide()
                        onBack()
                    },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 11.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_welcome_arrow), "Назад",
                        Modifier.size(23.dp).graphicsLayer { scaleX = -1f }, tint = Plum
                    )
                }
                Box(Modifier.padding(horizontal = 64.dp)) { Label("Wetty", 37) }
            }
            SunriseArtwork(Modifier.fillMaxWidth().height(artworkHeight))
            Column(
                Modifier.fillMaxWidth().heightIn(min = formHeight),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.padding(horizontal = 18.dp).semantics { heading() }) {
                    Label("Как тебя называть?", 34)
                }
                Box(Modifier.padding(start = 26.dp, top = 7.dp, end = 26.dp)) {
                    Label("Подойдёт имя или прозвище", 19)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(.86f).padding(top = 20.dp, bottom = 22.dp),
                    enabled = !saving,
                    singleLine = true,
                    shape = Capsule,
                    textStyle = TextStyle(fontFamily = Nunito, fontSize = 20.sp),
                    label = { Text("Твоё имя", fontFamily = Nunito) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { finish() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFFFF2F6),
                        unfocusedContainerColor = Color(0xFFFDF1F5),
                        focusedBorderColor = Berry,
                        unfocusedBorderColor = Color(0xFFB36C8C),
                        focusedLabelColor = Plum,
                        unfocusedLabelColor = Plum
                    )
                )
            }
            if (error) {
                Box(Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Label("Не удалось сохранить имя. Попробуй ещё раз.", 16, true)
                }
            }
            RoseButton(
                when {
                    editing -> "Сохранить имя"
                    name.isBlank() -> "Продолжить без имени"
                    else -> "Дальше"
                },
                Modifier.fillMaxWidth(.86f).heightIn(min = buttonHeight),
                enabled = !saving,
                trailingIcon = {
                    Icon(painterResource(R.drawable.ic_welcome_arrow), null, Modifier.size(24.dp), tint = Color.White)
                },
                onClick = { finish() }
            )
        }
    }
}
