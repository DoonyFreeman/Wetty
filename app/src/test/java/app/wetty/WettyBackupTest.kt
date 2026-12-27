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
    fun restoresSeveralIndependentEventsAndLibidoWithoutInventingLegacyDetails() {
        val legacyDate = today.minusDays(1)
        val modern = backup.copy(diary = backup.diary + mapOf(
            legacyDate to DayEntry(mapOf(DiaryCategory.Intimacy to listOf("Близость"))),
            today to DayEntry(
                intimacyEvents = listOf(
                    IntimacyEvent(CondomUse.Used, setOf(Contraception.Pill, Contraception.Iud)),
                    IntimacyEvent(CondomUse.NotUsed),
                    IntimacyEvent(CondomUse.Failed, setOf(Contraception.None))
                ),
                libido = Libido.Low
            )
        ))
        val file = modern.encrypt(password)
        assertEquals(2, file["WETTY".length].toInt())
        assertEquals(file["WETTY".length], backup.encrypt(password)["WETTY".length])
        assertEquals(file["WETTY".length], backup.copy(diary = emptyMap()).encrypt(password)["WETTY".length])
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(modern, restored)
        assertEquals(listOf(IntimacyEvent()), restored.diary.getValue(legacyDate).recordedIntimacy)
        assertEquals(listOf("Близость"), restored.diary.getValue(today).summaryBadges)
    }

    @Test
    fun restoresOriginalFormatAndPreservesLegacyWhenChangingAnotherCategory() {
        val legacy = DayEntry(mapOf(DiaryCategory.Intimacy to listOf("Близость")))
        // A frozen synthetic file in the v1 layout, encrypted by the v1 writer.
        val file = java.util.Base64.getDecoder().decode(
            "V0VUVFkBfImjNPeD3OQzR29/pxnuGx/4cAc1F3yWnbXyZWl6mNrxXT2kr9nk1gzIMKSzllkkk7tR37QZYBAAeFn6" +
            "etcksxBhfKTikcWHepDVvy5SvjVyL3Q3MJ02Z0zzpQuUGEHAlsmcKqGJfmSJEsIhE04c55qW6fZ9dTwp55vi/po7" +
            "GpA6FJ2XTXRVkcqE0OjuxL6lC5YVwniI6+n8o5gTVFnZ11VgSA2rjhUDkZWByvi9jKYxV1ajzn10QLaP14Q="
        )

        val restored = readWettyBackup(ByteArrayInputStream(file), password, today).diary.getValue(today)
        assertEquals(legacy, restored)
        val withMood = restored.toggle(DiaryCategory.Mood, "Радость")
        assertEquals(listOf(IntimacyEvent()), withMood.recordedIntimacy)
        val removed = withMood.editIntimacyEvent(0, null)
        assertFalse(removed.hasIntimacy)
        assertEquals(listOf("Радость"), removed.summaryBadges)
    }

    @Test
    fun editingANewerEventKeepsTheLegacyDayMarkAndOtherEvents() {
        val existing = IntimacyEvent(CondomUse.Used)
        val day = DayEntry(mapOf(DiaryCategory.Intimacy to listOf("Близость")), listOf(IntimacyEvent(), existing))
        val changed = IntimacyEvent(CondomUse.NotUsed, setOf(Contraception.Pill))
        val edited = day.editIntimacyEvent(1, changed)
        assertTrue(edited.hasLegacyIntimacy)
        assertEquals(listOf(changed, existing), edited.intimacyEvents)
        assertEquals(edited, edited.editIntimacyEvent(0, IntimacyEvent()))
        assertEquals(listOf(changed, existing), edited.editIntimacyEvent(0, null).intimacyEvents)
        assertEquals(listOf(existing), edited.editIntimacyEvent(1, null).intimacyEvents)
    }

    @Test
    fun libidoWithoutIntimacySurvivesTransferWithoutACalendarMark() {
        val libidoOnly = DayEntry(libido = Libido.High)
        val copy = backup.copy(diary = mapOf(today to libidoOnly))
        val restored = readWettyBackup(ByteArrayInputStream(copy.encrypt(password)), password, today)
        assertEquals(libidoOnly, restored.diary.getValue(today))
        assertFalse(libidoOnly.hasIntimacy)
        assertFalse(libidoOnly.isEmpty)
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
