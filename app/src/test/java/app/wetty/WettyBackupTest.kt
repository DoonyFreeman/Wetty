package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.LocalDate

class WettyBackupTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val password = "Синтетическая фраза 2026".toCharArray()
    private val backup = WettyBackup(
        Profile("Тестовый профиль", listOf(Period(today.minusYears(5), today.minusYears(5).plusDays(4)),
            Period(today.minusDays(8))), WettyPreferences(
            palette = WettyPalette.Lilac, animateWetty = false, hideRecentPreview = true,
            diaryReminder = true, reminderMinute = 487, calendarForecast = true
        )),
        mapOf(today.minusYears(5) to DayEntry(mapOf(DiaryCategory.Note to listOf("Запись\nв две строки"),
            DiaryCategory.Medication to listOf("Первое", "Второе")))),
        setOf("sleep", "diary")
    )

    @Test
    fun roundTripIncludesEveryPortableField() {
        val file = backup.encrypt(password)
        assertFalse(file.toString(Charsets.UTF_8).contains("Тестовый профиль"))
        assertEquals(backup, readWettyBackup(ByteArrayInputStream(file), password, today))
        assertFalse(file.contentEquals(backup.encrypt(password)))
    }

    @Test
    fun rejectsWrongPasswordAndTampering() {
        val file = backup.encrypt(password)
        assertThrows(BackupAuthenticationException::class.java) {
            readWettyBackup(ByteArrayInputStream(file), "Другой пароль".toCharArray(), today)
        }
        file[file.lastIndex] = (file.last().toInt() xor 1).toByte()
        assertThrows(BackupAuthenticationException::class.java) {
            readWettyBackup(ByteArrayInputStream(file), password, today)
        }
    }

    @Test
    fun rejectsUnsupportedVersionAndOversizedFile() {
        val file = backup.encrypt(password)
        file["WETTY".length] = 99
        assertThrows(BackupVersionException::class.java) {
            readWettyBackup(ByteArrayInputStream(file), password, today)
        }
        assertThrows(BackupFormatException::class.java) {
            readWettyBackup(ByteArrayInputStream(ByteArray(MAX_BACKUP_BYTES + 1)), password, today)
        }
    }

    @Test
    fun rejectsOverlappingHistoryEvenWhenAuthenticated() {
        val conflicting = backup.copy(profile = backup.profile.copy(periods = listOf(
            Period(today.minusDays(8), today.minusDays(4)), Period(today.minusDays(5))
        )))
        assertThrows(BackupFormatException::class.java) {
            readWettyBackup(ByteArrayInputStream(conflicting.encrypt(password)), password, today)
        }
    }
}
