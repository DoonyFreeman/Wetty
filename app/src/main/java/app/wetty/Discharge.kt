package app.wetty

internal enum class DischargeTexture(val id: String, val label: String) {
    Watery("watery", "Водянистые"),
    Creamy("creamy", "Кремообразные"),
    Sticky("sticky", "Липкие"),
    Stretchy("stretchy", "Тягучие"),
    Clumpy("clumpy", "Комковатые"),
    Thick("thick", "Густые"),
    Foamy("foamy", "Пенистые"),
    Mucous("mucous", "Слизистые")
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
    val textures: Set<DischargeTexture> = emptySet(),
    val color: DischargeColor? = null,
    val amount: DischargeAmount? = null
) {
    val isEmpty: Boolean
        get() = textures.isEmpty() && color == null && amount == null

    fun toggle(texture: DischargeTexture): Discharge =
        copy(textures = if (texture in textures) textures - texture else textures + texture)

    companion object {
        fun fromIds(textureIds: List<String>, colorId: String, amountId: String): Discharge? {
            val textures = DischargeTexture.entries.filterTo(mutableSetOf()) { it.id in textureIds }
            if (textures.size != textureIds.size) return null
            val color = DischargeColor.entries.firstOrNull { it.id == colorId }
            val amount = DischargeAmount.entries.firstOrNull { it.id == amountId }
            if (color == null && colorId.isNotEmpty() ||
                amount == null && amountId.isNotEmpty()
            ) return null
            return Discharge(textures, color, amount)
        }
    }
}
