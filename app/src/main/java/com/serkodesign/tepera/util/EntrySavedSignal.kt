package com.serkodesign.tepera.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Категорія щойно збереженого запису — рядок цієї категорії на Home один раз м'яко підсвічується. */
object EntrySavedSignal {
    private val _categoryId = MutableStateFlow<String?>(null)
    val categoryId: StateFlow<String?> = _categoryId.asStateFlow()

    /**
     * Чи зберігався запис (форма або зупинка таймера) у цьому процесі — "позитивний момент" для запиту оцінки
     * ([ReviewPolicy]). Не скидається пульсом, лише перезапуском процесу.
     */
    @Volatile
    var savedThisSession: Boolean = false
        private set

    fun markSaved() { savedThisSession = true }

    fun notify(categoryId: String) {
        savedThisSession = true
        _categoryId.value = categoryId
    }
    fun consume(categoryId: String) { if (_categoryId.value == categoryId) _categoryId.value = null }
}
