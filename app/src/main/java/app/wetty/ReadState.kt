package app.wetty

import androidx.compose.runtime.*
import kotlinx.coroutines.flow.*
import java.io.IOException

internal sealed interface ReadState<out T> {
    data object Loading : ReadState<Nothing>
    data object Failed : ReadState<Nothing>
    data class Ready<T>(val data: T) : ReadState<T>
}

internal fun <T> Flow<T>.readStates(): Flow<ReadState<T>> =
    map<T, ReadState<T>> { ReadState.Ready(it) }
        .onStart { emit(ReadState.Loading) }
        .catch {
            if (it !is IOException) throw it
            emit(ReadState.Failed)
        }

internal class ScreenRead<T : Any>(private val source: Flow<T>) {
    private var state by mutableStateOf<ReadState<T>>(ReadState.Loading)
    var attempt by mutableIntStateOf(0)
        private set

    val data get() = (state as? ReadState.Ready)?.data
    val failed get() = state == ReadState.Failed
    val loading get() = state == ReadState.Loading

    fun retry() {
        state = ReadState.Loading
        attempt++
    }

    suspend fun collect() = source.readStates().collect { state = it }
}

// A different date or filter must start with a fresh result, even before the effect runs.
@Composable
internal fun <T : Any> rememberRead(vararg keys: Any?, source: () -> Flow<T>): ScreenRead<T> {
    val read = remember(*keys) { ScreenRead(source()) }
    LaunchedEffect(read, read.attempt) { read.collect() }
    return read
}
