package com.serkodesign.tepera.domain.risk

/**
 * Чому лист поверх стрічки зараз не з'явиться. Ті самі умови й у тому ж порядку, що в `GateAccessibilityService`
 * (`showPlanIfInsideWindow`), лише зібрані для екрана тестувальника. Міняєш умову там — онови тут.
 * Триваючу сесію «5 хв» і режим заземлення тут не враховано.
 */
enum class SheetBlocker { NO_CONSENT, NOT_CONNECTED, SHEET_OFF, NO_FEEDS, NO_HOUR_NOW, HOUR_OBSERVING }

data class SheetConditions(
    val consent: Boolean,
    val connected: Boolean,
    val sheetEnabled: Boolean,
    val feeds: Int,
    /** Чи триває зараз година, яку Tepera вже показує. */
    val activeHour: Boolean,
    /** Година триває, але знайдена Tepera й мовчить до кінця спостереження. */
    val observedHour: Boolean
)

fun sheetBlockers(c: SheetConditions): List<SheetBlocker> = buildList {
    if (!c.consent) add(SheetBlocker.NO_CONSENT)
    if (!c.connected) add(SheetBlocker.NOT_CONNECTED)
    if (!c.sheetEnabled) add(SheetBlocker.SHEET_OFF)
    if (c.feeds == 0) add(SheetBlocker.NO_FEEDS)
    if (!c.activeHour) add(if (c.observedHour) SheetBlocker.HOUR_OBSERVING else SheetBlocker.NO_HOUR_NOW)
}
