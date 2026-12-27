package app.wetty

internal enum class DischargeTexture(val id: String, val label: String) {
    Watery("watery", "Водянистые"),
    Creamy("creamy", "Кремообразные"),
    Sticky("sticky", "Липкие"),
    Stretchy("stretchy", "Тягучие"),
    Clumpy("clumpy", "Комковатые")
}

internal enum class DischargeColor(val id: String, val label: String) {
    Clear("clear", "Прозрачные"),
    White("white", "Белые"),
    Yellow("yellow", "Жёлтые"),
    Green("green", "Зеленоватые"),
    Gray("gray", "Сероватые"),
    Pink("pink", "Розовые"),
    Brown("brown", "Коричневые")
}

internal enum class DischargeAmount(val id: String, val label: String) {
    Light("light", "Скудные"),
    Moderate("moderate", "Умеренные"),
    Heavy("heavy", "Обильные")
}

internal data class Discharge(
    val texture: DischargeTexture? = null,
    val color: DischargeColor? = null,
    val amount: DischargeAmount? = null
) {
    val isEmpty: Boolean
        get() = texture == null && color == null && amount == null

    companion object {
        fun fromIds(textureId: String, colorId: String, amountId: String): Discharge? {
            val texture = DischargeTexture.entries.firstOrNull { it.id == textureId }
            val color = DischargeColor.entries.firstOrNull { it.id == colorId }
            val amount = DischargeAmount.entries.firstOrNull { it.id == amountId }
            if (texture == null && textureId.isNotEmpty() ||
                color == null && colorId.isNotEmpty() ||
                amount == null && amountId.isNotEmpty()
            ) return null
            return Discharge(texture, color, amount)
        }
    }
}
