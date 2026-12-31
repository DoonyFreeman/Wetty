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
            diaryReminder = true, reminderMinute = 487, calendarForecast = true,
            cycleReminders = CycleReminder.entries.toSet(),
            endCheckStart = today.minusDays(8), endCheckAfter = today.plusDays(1)
        )),
        mapOf(today.minusYears(5) to DayEntry(mapOf(DiaryCategory.Note to listOf("Запись\nв две строки"),
            DiaryCategory.Medication to listOf("Первое", "Второе")))),
        setOf("sleep", "diary")
    )

    @Test
    fun lightRoseSurvivesEncryptedTransferWithoutChangingOtherPreferences() {
        val profile = backup.profile
        val expected = backup.copy(profile = profile.copy(
            preferences = profile.preferences.copy(palette = WettyPalette.LightRose)
        ))
        assertEquals(expected, readWettyBackup(ByteArrayInputStream(expected.encrypt(password)), password, today))
    }

    @Test
    fun opensSingleTextureVersionSixAndTransfersAllFieldsAgain() {
        val file = java.util.Base64.getDecoder().decode(
            "V0VUVFkGd5gcOl40wtrHxetCV6BX9xuqMff42prmnHFyzw4eUk7kO79ulAM9Ct3Y9c2xLApi5nuK+K6nRM3/WJ3OyyoseFNQFHkm" +
            "xK5kDSVB9bHlNTwZ2gTwrUQhs1bR4F0Lj6/rLkQCgBOzc6Tm95ytF/gNLpo+25PDmp+f4lx7T4KGl0knyj+WLidUxFHzKV9hUeeB" +
            "bCLmH4QAj5G+WRyPa+wFOOcY3xIcDk1DiGcYqApsVmKn4AN+Tihsk91rhkUrDURvOi+yuwt9JsBemn1Vc4A2tYRHaOQe6a4F2rfr" +
            "qDJNwFFX+Us+aS/WCJ4DpMqCX4ebUOji3d5AaRP1NFalCBrhVPJm1/FQ9WVkk7rC+dA9CfFqTBvJmcvA4FHx/SdIEvEEqS5HPsX+" +
            "96jt3AFwzKDZw/XVbkbQWobK0sOcIs9/yE/wMo5dVY50n0gX9y5vC5fibo4xCFcsfsOtrPqs1cdXNKEgBMd9OrhpVa7H3fJIagAm" +
            "Ybz5NfNdFQZSTKzOINFl1hEEDsLs0LAFfO/OLwx4R6j1SC4veWLMGrdTMHGEYQV38xQJ/mBnmX9QJOXKRoFIy8ye1XVEs58nXrU4" +
            "K+b5IS9aOcl2U8mCLBjhcPAHg1H4d/JYt6anAEbndDwZubuodra5KqL5Qk4h6NKOlT8="
        )
        val expected = backup.copy(diary = backup.diary + mapOf(
            today.minusDays(1) to DayEntry(discharge = Discharge(amount = DischargeAmount.Light)),
            today to DayEntry(discharge = Discharge(
                setOf(DischargeTexture.Creamy), DischargeColor.White, DischargeAmount.Moderate
            ))
        ))
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(expected, restored)
        assertEquals(expected, readWettyBackup(ByteArrayInputStream(restored.encrypt(password)), password, today))
    }

    @Test
    fun restoresVersionFourDischargeAndLegacyMetricsWithoutInferringMeasurements() {
        val file = java.util.Base64.getDecoder().decode(
            "V0VUVFkE8l4z1jRb6QdAoW0dpP/OUxXEiWPNvopoB0BbIZZ0y26AK8jF+1e37xenq4LtLd85TGO6Y96QTasP3Xz7v6MpEh4CHfuB" +
            "G9yL4IIajUJ3y5un2t4MfkIF7j8DLSzVOaVcTJ2yI76KptW1h0sRSd+LqtsrXBXwj+5e6gis7iM3X9cx21USNdBwBT+EE8uw17cK" +
            "Ja3anP8At53ROAvbcjHuBfl7lHTzsR3qg5aZrZJMaNjdZwSOrFxLAKCqdJ6Fq1GaVhRu2w2yk7XLWmorQwlZNw=="
        )
        val entry = readWettyBackup(ByteArrayInputStream(file), password, today).diary.getValue(today)
        assertEquals(DischargeAmount.Light, entry.discharge.amount)
        assertEquals(listOf("Вес 64,5 кг"), entry[DiaryCategory.Metrics])
        assertTrue(entry.measurements.isEmpty())
    }

    @Test
    fun transfersIndependentMeasurementsAndPreservesLegacyMetrics() {
        val modern = backup.copy(diary = backup.diary + mapOf(
            today.minusDays(1) to DayEntry(measurements = mapOf(MeasurementKind.Weight to Measurement.parse("64,5")!!)),
            today to DayEntry(
                entries = mapOf(DiaryCategory.Metrics to listOf("Своя отметка")),
                measurements = mapOf(
                    MeasurementKind.BodyTemperature to Measurement.parse("36.7")!!,
                    MeasurementKind.BasalTemperature to Measurement.parse("36,42")!!
                )
            )
        ))
        val file = modern.encrypt(password)
        assertEquals(8, file["WETTY".length].toInt())
        assertEquals(modern, readWettyBackup(ByteArrayInputStream(file), password, today))
        assertEquals(listOf("Показатели"), modern.diary.getValue(today).summaryBadges)
        assertFalse(modern.diary.getValue(today.minusDays(1)).isEmpty)
    }

    @Test
    fun verificationComparesValuesEvenWhenCountsMatch() {
        val file = backup.encrypt(password)
        fun matches(current: WettyBackup) =
            verifyWettyBackup(ByteArrayInputStream(file), password, today) { current }
        assertTrue(matches(backup))
        assertFalse(matches(backup.copy(bookmarks = setOf("sleep", "other"))))
        assertFalse(matches(backup.copy(profile = backup.profile.copy(name = "Другое имя"))))
        assertFalse(matches(backup.copy(diary = backup.diary.mapValues { DayEntry() })))
        assertFalse(matches(backup.copy(profile = backup.profile.copy(
            preferences = backup.profile.preferences.copy(calendarForecast = false)
        ))))
        assertFalse(matches(backup.copy(profile = backup.profile.copy(
            periods = backup.profile.periods.dropLast(1) + Period(today.minusDays(9))
        ))))
        file[file.lastIndex] = (file.last().toInt() xor 1).toByte()
        assertThrows(BackupAuthenticationException::class.java) { matches(backup) }
    }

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
        val previous = java.util.Base64.getDecoder().decode(
            "V0VUVFkHd2pChx6V8uCgqXsUvwPcJ6K6HNF/8BGqvxtnVLg6l+ukp9mWRTVWjND4KS2ThFabZ9l4l4SaM5OkLTf2nPeyRsu1u86P" +
            "qL8tO5rvyzlqR2rcE8Q4/tf5r17OIuxYHnW0PTEoGknxcZ4qdSa+nyD3WcJbOobi4es+PIimnrzHEfjbYJCHStxjvGHJf1mUP1QW" +
            "r1xM+q92lhjyUD/vU4d3dZVLGl4pPyD4nWly39eS799ADyod6R8463HcMSlCux6tBqeLg9W5rTOy9QuyXLQb7rJqkNOwQOW1yo/0" +
            "6dkqH207OqcE76zhSPeGpOklbkitwC9Sx9GGkVlT3bGzFBTAmP88QfY+/yOGHSiBHKOc7AEdRnogLBuuqEhtdl3HkuDtFfG6vztG" +
            "6T4dgZ3rVQCBWGfymAiL5yovvJ9bkKgVZUZa4D68tByvF+UpHW96Z3Mh+2vBwkW6Hy3UpXfinhg9IHtUXkQfCHm0fLildTCxjOI8" +
            "+f/9OrsoraKmW/spqLn7ZwtIpIsYlCvlPil5OjShkY4cTDO/KXOCzvKicGzQH2SKY245l9gpOhcf3y1k9u/tE10w1oiEOsFd3l61" +
            "tYyyQ5P+vWYzmz4mNJlSYPcOfmR95AF6GC5oIxM3cOqp/juTOcTO+LtR5qmNW8T7LC+9DXOizuXoMqNa2EiZmo0mDAptsHkAZ2Dr" +
            "VsIP8603R7kO5T9AGkMfldcns1u2DAzZergLRQZsGxvFWS+qht/dqMZufASk"
        )
        assertEquals(modern, readWettyBackup(ByteArrayInputStream(previous), password, today))
        val annotated = modern.copy(diary = modern.diary + (today to modern.diary.getValue(today)
            .editIntimacyEvent(1, IntimacyEvent(CondomUse.NotUsed, comment = "Тест 🌷\nСтрока"))))
        val file = annotated.encrypt(password)
        assertEquals(8, file["WETTY".length].toInt())
        assertEquals(file["WETTY".length], backup.encrypt(password)["WETTY".length])
        assertEquals(file["WETTY".length], backup.copy(diary = emptyMap()).encrypt(password)["WETTY".length])
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(annotated, restored)
        assertEquals(listOf(IntimacyEvent()), restored.diary.getValue(legacyDate).recordedIntimacy)
        assertEquals(listOf("Близость"), restored.diary.getValue(today).summaryBadges)
    }

    @Test
    fun restoresVersionTwoIntimacyAndIndependentLibido() {
        val file = java.util.Base64.getDecoder().decode(
            "V0VUVFkCyUqsBgwE9MDHMEsstvg2EiplVHgMgmtMKS3Unx7+VahB1+1WnjI1v1QXGwEmzyCV3dh4L2G0wZaW3yQ0" +
            "LKtVCK/mOwQe1rgOg7MzMOAq8vLgOUB4guZeKTmUleLRMQm3UuNvOdgbLDbHPED8QGQg0kDMbz94wvTwrN4tjjcX" +
            "6+Z+zVTS3HZyfYx4cq0hxt61sdCfSk9hqL/umksKAHLB8rtQK4k5U9GdAL2Yq6qhy1dLXv/Xo8+EaDUCHxQ47eQ6" +
            "FdI+5JX+vNF0YLqqnv2oCwxmVDaL8N0zMgcF8yK1xYIfnz0c/Q472K+bTg9wb5G/pBVJQKSoxN2WdSAvayxz2scE" +
            "Zjh+ha4x/H+ScPdLrLvUuYRVljLOP+IQc4V7CKYldZXeLP27qWP8gNCPEQl4Fry9IV1rWxUe7trMopX7xJZ828YZ" +
            "UNS/X7vtrZjf6x0ziv+BSb4xnsyAc33kMST7QNhxSMJL0H7VttHWWAUOEFysC3EkfBPek4s="
        )
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(3, restored.diary.getValue(today).intimacyEvents.size)
        assertEquals(Libido.Low, restored.diary.getValue(today).libido)
        assertTrue(restored.diary.getValue(today.minusDays(1)).hasLegacyIntimacy)
        assertTrue(restored.diary.getValue(today).recordedSymptoms.isEmpty())
    }

    @Test
    fun retainsSymptomSeverityAndDistinguishesAbsenceFromAnEmptyDayAfterTransfer() {
        val marks = mapOf(DiarySymptom.Fatigue to SymptomMark.Absent, DiarySymptom.Headache to SymptomMark.Strong)
        val modern = backup.copy(diary = backup.diary + (today to DayEntry(symptomMarks = marks)))
        val file = modern.encrypt(password)
        assertEquals(8, file["WETTY".length].toInt())
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(modern, restored)
        assertEquals(SymptomMark.Absent, restored.diary.getValue(today).recordedSymptoms[DiarySymptom.Fatigue])
        assertNull(restored.diary.getValue(today).recordedSymptoms[DiarySymptom.Pain])
    }

    @Test
    fun restoresVersionThreeWithoutInventingDischarge() {
        val file = java.util.Base64.getDecoder().decode(
            "V0VUVFkD41LeLm25hTiv+opU36+JcxUIc2taTOwvkR3vu6hrAl+ep9LMKOEhL8nFN8nvl0uE5slc6RQ9Z8/BAAkswWpKwJp49EGY" +
            "Y72/Whc+mrhjwda5stxwUc+CcIE3PqO5RWe3lq4soIIq30nWYRlCjZBYn6Xu7jLSTQgb89AiMmJywK+xXSzUnEd22YtfH2raxiaG" +
            "U/go/X+KjuG5eQZPC8R3LIVvoZizj90Y8huQO2aGvcDZ9W2mq3VPGPB8OPQp8qB6zjd4GXHMnewbpyO+yWQLd4WmhsEY8tZCk6uq" +
            "7DB7+46R2KbUr1Wjq2gcyMSgcqn3bwOEW6bH09MoKWbzV+xAt+c4KNJY8IxhQ5IhSZrX7e6ynnEaanRDX0NPU3lj/WqMRaQZdZES" +
            "obRY/9mbwrouR80COWyNU1i/Gfw="
        )
        val entry = readWettyBackup(ByteArrayInputStream(file), password, today).diary.getValue(today)
        assertEquals(SymptomMark.Strong, entry.recordedSymptoms[DiarySymptom.Headache])
        assertEquals(SymptomMark.Absent, entry.recordedSymptoms[DiarySymptom.Fatigue])
        assertTrue(entry.discharge.isEmpty)
    }

    @Test
    fun roundTripsPartialAndCompleteDischargeWithoutAddingMarksToOtherDates() {
        val partial = today.minusDays(1)
        val modern = backup.copy(diary = backup.diary + mapOf(
            partial to DayEntry(discharge = Discharge(amount = DischargeAmount.Light)),
            today to DayEntry(discharge = Discharge(setOf(DischargeTexture.Creamy, DischargeTexture.Thick), DischargeColor.White, DischargeAmount.Moderate))
        ))
        val file = modern.encrypt(password)
        assertEquals(8, file["WETTY".length].toInt())
        val restored = readWettyBackup(ByteArrayInputStream(file), password, today)
        assertEquals(modern, restored)
        assertEquals(listOf("Выделения"), restored.diary.getValue(today).summaryBadges)
        assertNull(restored.diary.getValue(partial).discharge.color)
        assertTrue(restored.diary.getValue(today.minusYears(5)).discharge.isEmpty)
        assertTrue(restored.diary.getValue(today).copy(discharge = Discharge()).isEmpty)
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
        val withMood = restored.withMood("Радость")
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

    @Test fun customSymptomAndNewBookmarkSurviveEncryptedTransfer() {
        val day = requireNotNull(DayEntry().withCustomSymptom("Свой симптом"))
        val expected = backup.copy(diary = backup.diary + (today to day),
            bookmarks = backup.bookmarks + Article.Dryness.id)
        assertEquals(expected, readWettyBackup(ByteArrayInputStream(expected.encrypt(password)), password, today))
    }
}
