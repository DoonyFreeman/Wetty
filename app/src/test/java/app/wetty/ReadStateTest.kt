package app.wetty

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class ReadStateTest {
    @Test fun failedReadDropsPreviousValueAndRetryCanReturnAnEmptyDay() = runBlocking {
        var fail = true
        val source = flow {
            if (fail) {
                emit(DayEntry().withMood("Радость"))
                throw IOException()
            }
            emit(DayEntry())
        }.readStates()
        val first = source.toList()
        assertEquals(ReadState.Loading, first.first())
        assertEquals(ReadState.Ready(DayEntry().withMood("Радость")), first[1])
        assertEquals(ReadState.Failed, first.last())
        fail = false
        assertEquals(listOf(ReadState.Loading, ReadState.Ready(DayEntry())), source.toList())
    }

    @Test fun cancellationAndProgrammingErrorsAreNotReadFailures() {
        for (error in listOf(CancellationException(), IllegalArgumentException())) {
            val result = runCatching { runBlocking { flow<Int> { throw error }.readStates().toList() } }
            assertSame(error, result.exceptionOrNull())
        }
    }
}
