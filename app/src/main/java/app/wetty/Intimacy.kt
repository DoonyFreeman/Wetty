package app.wetty

internal const val MAX_INTIMACY_EVENTS_PER_DAY = 24

internal const val MAX_INTIMACY_COMMENT = 500

internal enum class CondomUse(val id: String, val label: String) {
    Unknown("unknown", "Не указано"),
    Used("used", "С презервативом"),
    NotUsed("not_used", "Без презерватива"),
    Failed("failed", "Порвался или соскользнул")
}

internal enum class Contraception(val id: String, val label: String) {
    Pill("pill", "Таблетки"),
    Iud("iud", "ВМС"),
    Implant("implant", "Имплант"),
    Patch("patch", "Пластырь"),
    Ring("ring", "Кольцо"),
    Injection("injection", "Инъекция"),
    Withdrawal("withdrawal", "Прерванный половой акт"),
    Emergency("emergency", "Экстренная контрацепция"),
    Other("other", "Другой метод"),
    None("none", "Других методов не было")
}

internal enum class Libido(val id: String, val label: String) {
    None("none", "Отсутствовало"),
    Low("low", "Низкое"),
    Medium("medium", "Среднее"),
    High("high", "Высокое")
}

internal data class IntimacyEvent(
    val condom: CondomUse = CondomUse.Unknown,
    val contraception: Set<Contraception> = emptySet(),
    val comment: String = ""
) {
    fun toggle(method: Contraception): IntimacyEvent = copy(contraception = when {
        method in contraception -> contraception - method
        method == Contraception.None -> setOf(method)
        else -> contraception - Contraception.None + method
    })

    companion object {
        fun fromIds(condomId: String, methodIds: List<String>, comment: String = ""): IntimacyEvent? {
            val condom = CondomUse.entries.firstOrNull { it.id == condomId } ?: return null
            val methods = methodIds.map { id ->
                Contraception.entries.firstOrNull { it.id == id } ?: return null
            }.toSet()
            if (methods.size != methodIds.size || Contraception.None in methods && methods.size > 1) return null
            if (comment.length > MAX_INTIMACY_COMMENT) return null
            return IntimacyEvent(condom, methods, comment)
        }
    }
}
