package app.wetty

internal enum class DiarySymptom(val id: String, val title: String, val inSentence: String) {
    Sleepiness("sleepiness", "Сонливость", "сонливость"),
    Fatigue("fatigue", "Усталость", "усталость"),
    Pain("pain", "Боль", "боль"),
    Bloating("bloating", "Вздутие", "вздутие"),
    Headache("headache", "Головная боль", "головную боль"),
    Nausea("nausea", "Тошнота", "тошноту"),
    LowerAbdominalPain("lower_abdominal_pain", "Боль внизу живота", "боль внизу живота"),
    BackPain("back_pain", "Боль в спине", "боль в спине"),
    Itching("itching", "Зуд", "зуд"),
    Burning("burning", "Жжение", "жжение"),
    Dryness("dryness", "Сухость", "сухость"),
    Cramps("cramps", "Спазмы", "спазмы"),
    BreastTenderness("breast_tenderness", "Чувствительность груди", "чувствительность груди"),
    Dizziness("dizziness", "Головокружение", "головокружение"),
    Swelling("swelling", "Отёки", "отёки"),
    Acne("acne", "Высыпания", "высыпания"),
    Insomnia("insomnia", "Бессонница", "бессонницу"),
    Constipation("constipation", "Запор", "запор"),
    Diarrhea("diarrhea", "Диарея", "диарею"),
    AppetiteChange("appetite_change", "Изменение аппетита", "изменение аппетита")
}

internal enum class SymptomMark(val id: String, val label: String) {
    Present("present", "Был, без оценки"),
    Mild("mild", "Слабый"),
    Moderate("moderate", "Умеренный"),
    Strong("strong", "Сильный"),
    Absent("absent", "Не было");

    val isPresent: Boolean get() = this != Absent
}
