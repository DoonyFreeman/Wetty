package app.wetty

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.SecureRandom
import java.time.DateTimeException
import java.time.LocalDate
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal data class WettyBackup(
    val profile: Profile,
    val diary: Map<LocalDate, DayEntry>,
    val bookmarks: Set<String>
)

internal class BackupFormatException : IOException()
internal class BackupVersionException : IOException()
internal class BackupAuthenticationException : IOException()

internal const val MAX_BACKUP_BYTES = 16 * 1024 * 1024
internal const val MIN_BACKUP_PASSWORD = 12
internal const val MAX_BACKUP_PASSWORD = 128

private val magic = "WETTY".toByteArray(Charsets.US_ASCII)
private const val legacyVersion = 1
private const val intimacyVersion = 2
private const val symptomVersion = 3
private const val dischargeVersion = 4
private const val measurementVersion = 5
private const val reminderVersion = 6
private const val multiTextureVersion = 7
private const val commentVersion = 8
private const val saltLength = 16
private const val nonceLength = 12
private const val tagBits = 128
private val headerLength = magic.size + 1 + saltLength + nonceLength
private const val maxDates = 50_000
private const val maxBookmarks = 1_000

// The version fixes the encoding and KDF cost. The entire header is authenticated.
internal fun WettyBackup.encrypt(password: CharArray): ByteArray {
    val plaintext = encode()
    try {
        val header = ByteArray(headerLength).also(SecureRandom()::nextBytes)
        magic.copyInto(header)
        header[magic.size] = commentVersion.toByte()
        return header + backupCipher(Cipher.ENCRYPT_MODE, header, password).doFinal(plaintext)
    } finally {
        plaintext.fill(0)
    }
}

// Read the actual document and validate it with the same decoder used for restore.
// Fetch the current saved data last, after potentially slow provider and password operations.
internal inline fun verifyWettyBackup(
    input: InputStream,
    password: CharArray,
    today: LocalDate,
    current: () -> WettyBackup
): Boolean = readWettyBackup(input, password, today) == current()

internal fun readWettyBackup(input: InputStream, password: CharArray, today: LocalDate): WettyBackup {
    val file = input.readBounded()
    if (file.size <= magic.size || !file.copyOf(magic.size).contentEquals(magic)) throw BackupFormatException()
    val version = file[magic.size].toInt()
    if (version !in legacyVersion..commentVersion) throw BackupVersionException()
    if (file.size < headerLength + tagBits / Byte.SIZE_BITS) throw BackupFormatException()

    val plaintext = try {
        val cipher = backupCipher(Cipher.DECRYPT_MODE, file.copyOf(headerLength), password)
        cipher.doFinal(file, headerLength, file.size - headerLength)
    } catch (_: BadPaddingException) {
        throw BackupAuthenticationException()
    }
    try {
        return decodeBackup(plaintext, today, version)
    } finally {
        plaintext.fill(0)
    }
}

private fun backupCipher(mode: Int, header: ByteArray, password: CharArray): Cipher {
    if (password.size !in MIN_BACKUP_PASSWORD..MAX_BACKUP_PASSWORD) throw BackupAuthenticationException()
    val saltStart = magic.size + 1
    val nonceStart = saltStart + saltLength
    val spec = PBEKeySpec(password, header.copyOfRange(saltStart, nonceStart), 600_000, 256)
    val key = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
    try {
        val nonce = GCMParameterSpec(tagBits, header, nonceStart, nonceLength)
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), nonce)
            updateAAD(header)
        }
    } finally {
        key.fill(0)
    }
}

private fun InputStream.readBounded(): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, MAX_BACKUP_BYTES - output.size() + 1))
        if (count < 0) return output.toByteArray()
        if (count == 0 || count > MAX_BACKUP_BYTES - output.size()) throw BackupFormatException()
        output.write(buffer, 0, count)
    }
}

private fun WettyBackup.encode(): ByteArray {
    val limit = MAX_BACKUP_BYTES - headerLength - tagBits / Byte.SIZE_BITS
    val buffer = object : ByteArrayOutputStream() {
        fun wipe() = buf.fill(0)

        override fun write(value: Int) {
            if (size() >= limit) throw BackupFormatException()
            super.write(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            if (length > limit - size()) throw BackupFormatException()
            super.write(bytes, offset, length)
        }
    }
    try {
        DataOutputStream(buffer).use { output ->
            with(output) {
                val settings = profile.preferences
                writeUTF(profile.name.orEmpty())
                writeUTF(settings.palette.name)
                writeBoolean(settings.animateWetty)
                writeBoolean(settings.hideRecentPreview)
                writeBoolean(settings.diaryReminder)
                writeInt(settings.reminderMinute)
                writeBoolean(settings.calendarForecast)
                writeCount(settings.cycleReminders.size, CycleReminder.entries.size)
                settings.cycleReminders.forEach { writeUTF(it.id) }
                writeBoolean(settings.endCheckStart != null)
                settings.endCheckStart?.let { writeLong(it.toEpochDay()) }
                writeBoolean(settings.endCheckAfter != null)
                settings.endCheckAfter?.let { writeLong(it.toEpochDay()) }
                writeCount(profile.periods.size, maxDates)
                for (period in profile.periods) {
                    writeLong(period.start.toEpochDay())
                    writeBoolean(period.end != null)
                    period.end?.let { writeLong(it.toEpochDay()) }
                }
                writeCount(diary.size, maxDates)
                for ((date, entry) in diary) {
                    writeLong(date.toEpochDay())
                    writeCount(entry.entries.size, DiaryCategory.entries.size)
                    for ((category, marks) in entry.entries) {
                        writeUTF(category.name)
                        writeCount(marks.size, maxDates)
                        marks.forEach(::writeUTF)
                    }
                    writeCount(entry.intimacyEvents.size, MAX_INTIMACY_EVENTS_PER_DAY)
                    for (event in entry.intimacyEvents) {
                        writeUTF(event.condom.id)
                        writeCount(event.contraception.size, Contraception.entries.size)
                        event.contraception.forEach { writeUTF(it.id) }
                        writeUTF(event.comment)
                    }
                    writeUTF(entry.libido?.id.orEmpty())
                    writeCount(entry.symptomMarks.size, DiarySymptom.entries.size)
                    for ((symptom, mark) in entry.symptomMarks) {
                        writeUTF(symptom.id)
                        writeUTF(mark.id)
                    }
                    writeCount(entry.discharge.textures.size, DischargeTexture.entries.size)
                    for (texture in entry.discharge.textures) writeUTF(texture.id)
                    writeUTF(entry.discharge.color?.id.orEmpty())
                    writeUTF(entry.discharge.amount?.id.orEmpty())
                    writeCount(entry.measurements.size, MeasurementKind.entries.size)
                    for ((kind, value) in entry.measurements) {
                        writeUTF(kind.id)
                        writeUTF(value.decimal)
                    }
                }
                writeCount(bookmarks.size, maxBookmarks)
                bookmarks.forEach(::writeUTF)
            }
        }
        return buffer.toByteArray()
    } finally {
        buffer.wipe()
    }
}

private fun DataOutputStream.writeCount(count: Int, maximum: Int) {
    if (count > maximum) throw BackupFormatException()
    writeInt(count)
}

private fun decodeBackup(bytes: ByteArray, today: LocalDate, version: Int): WettyBackup =
    try {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            with(input) {
                val name = readText(48).ifEmpty { null }
                val paletteName = readText(32)
                val preferences = WettyPreferences(
                    palette = WettyPalette.entries.firstOrNull { it.name == paletteName } ?: throw BackupFormatException(),
                    animateWetty = readFlag(),
                    hideRecentPreview = readFlag(),
                    diaryReminder = readFlag(),
                    reminderMinute = readInt().also { if (it !in 0 until 24 * 60) throw BackupFormatException() },
                    calendarForecast = readFlag(),
                    cycleReminders = if (version >= reminderVersion) buildSet {
                        repeat(readCount(CycleReminder.entries.size)) {
                            val id = readText(32)
                            val reminder = CycleReminder.entries.firstOrNull { it.id == id } ?: throw BackupFormatException()
                            if (!add(reminder)) throw BackupFormatException()
                        }
                    } else emptySet(),
                    endCheckStart = if (version >= reminderVersion && readFlag()) readDate(today) else null,
                    endCheckAfter = if (version >= reminderVersion && readFlag()) readDate(today.plusYears(1)) else null
                )
                if ((preferences.endCheckStart == null) != (preferences.endCheckAfter == null) ||
                    preferences.endCheckStart != null && preferences.endCheckAfter!! < preferences.endCheckStart
                ) throw BackupFormatException()
                val periods = List(readCount(maxDates)) {
                    val start = readDate(today)
                    val end = if (readFlag()) readDate(today) else null
                    if (end != null && end < start) throw BackupFormatException()
                    Period(start, end)
                }.sortedBy { it.start }
                if (periods.zipWithNext().any { (first, second) -> (first.end ?: first.start) >= second.start }) {
                    throw BackupFormatException()
                }
                val diary = buildMap {
                    repeat(readCount(maxDates)) {
                        val date = readDate(today)
                        val categories = buildMap {
                            repeat(readCount(DiaryCategory.entries.size)) {
                                val key = readText(32)
                                val category = DiaryCategory.entries.firstOrNull { it.name == key } ?: throw BackupFormatException()
                                val marks = List(readCount(maxDates)) { readText(1000) }
                                if (category == DiaryCategory.Discharge || marks.isEmpty() || containsKey(category)) {
                                    throw BackupFormatException()
                                }
                                put(category, marks)
                            }
                        }
                        val events = if (version >= intimacyVersion) {
                            val maxEvents = MAX_INTIMACY_EVENTS_PER_DAY -
                                if (DiaryCategory.Intimacy in categories) 1 else 0
                            List(readCount(maxEvents)) {
                                val condom = readText(32)
                                val methods = List(readCount(Contraception.entries.size)) { readText(32) }
                                val comment = if (version >= commentVersion) readText(MAX_INTIMACY_COMMENT) else ""
                                IntimacyEvent.fromIds(condom, methods, comment) ?: throw BackupFormatException()
                            }
                        } else emptyList()
                        val libido = if (version >= intimacyVersion) readText(32).takeIf { it.isNotEmpty() }?.let { id ->
                            Libido.entries.firstOrNull { it.id == id } ?: throw BackupFormatException()
                        } else null
                        val symptoms = if (version >= symptomVersion) buildMap {
                            repeat(readCount(DiarySymptom.entries.size)) {
                                val symptomId = readText(32)
                                val markId = readText(32)
                                val symptom = DiarySymptom.entries.firstOrNull { it.id == symptomId } ?: throw BackupFormatException()
                                val mark = SymptomMark.entries.firstOrNull { it.id == markId } ?: throw BackupFormatException()
                                if (put(symptom, mark) != null) throw BackupFormatException()
                            }
                        } else emptyMap()
                        val discharge = if (version >= dischargeVersion) {
                            val textures = if (version >= multiTextureVersion) {
                                List(readCount(DischargeTexture.entries.size)) { readText(32) }
                            } else listOfNotNull(readText(32).takeIf { it.isNotEmpty() })
                            Discharge.fromIds(textures, readText(32), readText(32)) ?: throw BackupFormatException()
                        } else Discharge()
                        val measurements = if (version >= measurementVersion) buildMap {
                            repeat(readCount(MeasurementKind.entries.size)) {
                                val id = readText(32)
                                val kind = MeasurementKind.entries.firstOrNull { it.id == id } ?: throw BackupFormatException()
                                val value = Measurement.parse(readText(Measurement.MAX_INPUT_LENGTH)) ?: throw BackupFormatException()
                                if (put(kind, value) != null) throw BackupFormatException()
                            }
                        } else emptyMap()
                        val entry = DayEntry(categories, events, libido, symptoms, discharge, measurements)
                        if (entry.isEmpty || containsKey(date)) throw BackupFormatException()
                        put(date, entry)
                    }
                }
                val bookmarks = buildSet {
                    repeat(readCount(maxBookmarks)) {
                        val id = readText(128)
                        if (id.isEmpty() || !add(id)) throw BackupFormatException()
                    }
                }
                if (read() != -1) throw BackupFormatException()
                WettyBackup(Profile(name, periods, preferences), diary, bookmarks)
            }
        }
    } catch (_: IOException) {
        throw BackupFormatException()
    } catch (_: DateTimeException) {
        throw BackupFormatException()
    }

private fun DataInputStream.readCount(maximum: Int): Int =
    readInt().also { if (it !in 0..maximum || it > available()) throw BackupFormatException() }

private fun DataInputStream.readFlag(): Boolean = when (readUnsignedByte()) {
    0 -> false
    1 -> true
    else -> throw BackupFormatException()
}

private fun DataInputStream.readText(maximum: Int): String =
    readUTF().also { if (it.length > maximum) throw BackupFormatException() }

private fun DataInputStream.readDate(today: LocalDate): LocalDate =
    LocalDate.ofEpochDay(readLong()).also { if (it > today) throw BackupFormatException() }
