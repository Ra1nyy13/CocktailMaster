package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import javax.inject.Inject

/** Хранит исходный результат генерации до закрытия его просмотра в текущей сессии. */
@ActivityRetainedScoped
internal class RecipeSessionStore
    @Inject
    constructor() {
        private var current: ImportedRecipe? = null

        /** Сохраняет неизменённый экземпляр Domain и возвращает идентификатор для маршрута. */
        fun save(recipe: ImportedRecipe): String {
            current = recipe
            return recipe.recipe.id
        }

        /** Возвращает исходный рецепт для указанного UUID. */
        fun find(id: String): ImportedRecipe? {
            val key = InternalId.canonical(id) ?: return null
            return current?.takeIf { InternalId.canonical(it.recipe.id) == key }
        }

        /** Завершает просмотр указанного рецепта, освобождая его из памяти. */
        fun finish(id: String) {
            if (find(id) != null) current = null
        }
    }
