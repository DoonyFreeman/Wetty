package app.wetty

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

internal object DiaryCodec {
    fun measurements(raw: String): Map<MeasurementKind, Measurement> = try {
        JSONObject(raw).readMeasurements()
    } catch (_: JSONException) {
        throw IOException("Could not read the diary measurements")
    }

    fun hasIntimacy(raw: String): Boolean = try {
        val json = JSONObject(raw)
        json.readMarks(DiaryCategory.Intimacy).isNotEmpty() ||
            (json.optJSONArray("intimacy_events")?.length() ?: 0) > 0
    } catch (_: JSONException) {
        throw IOException("Could not read the calendar marks")
    }

    fun decode(raw: String, categories: Iterable<DiaryCategory> = DiaryCategory.entries): DayEntry =
        try {
            val json = JSONObject(raw)
            val marks = buildMap {
                for (category in categories) {
                    if (category == DiaryCategory.Discharge || !json.has(category.name)) continue
                    put(category, json.readMarks(category))
                }
            }
            val includeIntimacy = DiaryCategory.Intimacy in categories
            val events = if (includeIntimacy) json.readIntimacyEvents() else emptyList()
            if (events.size == MAX_INTIMACY_EVENTS_PER_DAY && DiaryCategory.Intimacy in marks) {
                throw JSONException("Too many intimacy events")
            }
            val libido = if (includeIntimacy && json.has("libido")) {
                val id = json.getString("libido")
                Libido.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown libido")
            } else null
            val symptoms = if (DiaryCategory.Symptoms in categories) json.readSymptomMarks() else emptyMap()
            val discharge = if (DiaryCategory.Discharge in categories && json.has("discharge")) {
                val record = json.getJSONObject("discharge")
                val textures = if (record.has("textures")) {
                    if (record.has("texture")) throw JSONException("Conflicting discharge formats")
                    val values = record.getJSONArray("textures")
                    if (values.length() > DischargeTexture.entries.size) throw JSONException("Too many textures")
                    List(values.length()) { values.getString(it) }
                } else listOfNotNull(record.optString("texture").takeIf { it.isNotEmpty() })
                Discharge.fromIds(textures, record.optString("color"), record.optString("amount")) ?: throw JSONException("Unknown discharge mark")
            } else Discharge()
            val measurements = if (DiaryCategory.Metrics in categories) json.readMeasurements() else emptyMap()
            DayEntry(marks, events, libido, symptoms, discharge, measurements)
        } catch (_: JSONException) {
            throw IOException("Could not read the diary entry")
        }

    fun encode(entry: DayEntry): String {
        val json = JSONObject()
        entry.entries.forEach { (category, values) -> json.put(category.name, JSONArray(values)) }
        if (entry.intimacyEvents.isNotEmpty()) {
            json.put("intimacy_events", JSONArray().apply {
                entry.intimacyEvents.forEach { event ->
                    put(JSONObject().put("condom", event.condom.id)
                        .put("methods", JSONArray(event.contraception.map { it.id }))
                        .apply { if (event.comment.isNotEmpty()) put("comment", event.comment) })
                }
            })
        }
        entry.libido?.let { json.put("libido", it.id) }
        if (entry.symptomMarks.isNotEmpty()) {
            json.put("symptom_marks", JSONObject().apply {
                entry.symptomMarks.forEach { (symptom, mark) -> put(symptom.id, mark.id) }
            })
        }
        if (!entry.discharge.isEmpty) {
            json.put("discharge", JSONObject().apply {
                val textures = entry.discharge.textures
                if (textures.size == 1) put("texture", textures.single().id)
                else if (textures.isNotEmpty()) put("textures", JSONArray(textures.map { it.id }))
                entry.discharge.color?.let { put("color", it.id) }
                entry.discharge.amount?.let { put("amount", it.id) }
            })
        }
        if (entry.measurements.isNotEmpty()) {
            json.put("measurements", JSONObject().apply {
                entry.measurements.forEach { (kind, value) -> put(kind.id, value.decimal) }
            })
        }
        return json.toString()
    }

    private fun JSONObject.readMeasurements(): Map<MeasurementKind, Measurement> {
        if (!has("measurements")) return emptyMap()
        val values = getJSONObject("measurements")
        return buildMap {
            for (id in values.keys()) {
                val kind = MeasurementKind.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown measurement")
                val value = (values.get(id) as? String)?.let(Measurement::parse)
                    ?: throw JSONException("Invalid measurement value")
                put(kind, value)
            }
        }
    }

    private fun JSONObject.readSymptomMarks(): Map<DiarySymptom, SymptomMark> {
        if (!has("symptom_marks")) return emptyMap()
        val marks = getJSONObject("symptom_marks")
        return buildMap {
            for (id in marks.keys()) {
                val symptom = DiarySymptom.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown symptom")
                val status = marks.getString(id)
                val mark = SymptomMark.entries.firstOrNull { it.id == status } ?: throw JSONException("Unknown symptom mark")
                put(symptom, mark)
            }
        }
    }

    private fun JSONObject.readIntimacyEvents(): List<IntimacyEvent> {
        if (!has("intimacy_events")) return emptyList()
        val events = getJSONArray("intimacy_events")
        if (events.length() > MAX_INTIMACY_EVENTS_PER_DAY) throw JSONException("Too many intimacy events")
        return List(events.length()) { index ->
            val event = events.getJSONObject(index)
            val methods = event.getJSONArray("methods")
            if (methods.length() > Contraception.entries.size) throw JSONException("Too many methods")
            val comment = if (!event.has("comment")) "" else event.get("comment") as? String
                ?: throw JSONException("Invalid comment")
            IntimacyEvent.fromIds(event.getString("condom"), List(methods.length()) { methods.getString(it) }, comment)
                ?: throw JSONException("Invalid intimacy event")
        }
    }

    private fun JSONObject.readMarks(category: DiaryCategory): List<String> {
        if (!has(category.name)) return emptyList()
        val values = getJSONArray(category.name)
        return List(values.length()) { values.getString(it) }
    }
}
