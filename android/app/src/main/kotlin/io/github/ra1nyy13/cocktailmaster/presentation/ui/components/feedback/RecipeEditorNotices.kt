package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Хранит подтверждения записи редактора до первого видимого кадра и переживает смену маршрута и поворот. */
@ActivityRetainedScoped
internal class RecipeEditorNotices
    @Inject
    constructor() {
        private val count = MutableStateFlow(0)
        val pending = count.asStateFlow()

        /** Добавляет одно подтверждение выполненной записи. */
        fun enqueue() {
            count.update { it + 1 }
        }

        /** Убирает из очереди уведомление после его первого видимого кадра. */
        fun acknowledgeDrawn() {
            count.update { (it - 1).coerceAtLeast(0) }
        }
    }
