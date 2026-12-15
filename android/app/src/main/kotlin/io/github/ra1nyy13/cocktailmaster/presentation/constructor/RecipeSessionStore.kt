package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import javax.inject.Inject

/** Хранит оригинал и используемый снимок до окончательного выхода из сценария. */
@ActivityRetainedScoped
internal class RecipeSessionStore
    @Inject
    constructor() {
        private data class Session(
            val original: ImportedRecipe?,
            val current: CocktailRecipe,
            val catalogKeys: Map<String, String> = emptyMap(),
        )

        private val sessions = mutableMapOf<String, Session>()
        private val owners = mutableMapOf<String, Any>()

        /** Начинает сессию с неизменённого результата генерации или импорта. */
        fun save(
            recipe: ImportedRecipe,
            catalogKeys: Map<String, String> = emptyMap(),
        ): String {
            val id = recipe.recipe.id
            val key = checkNotNull(InternalId.canonical(id))
            owners.remove(key)
            sessions[key] = Session(recipe, recipe.recipe, catalogKeys.toMap())
            return id
        }

        /** Возвращает исходный рецепт для указанного UUID. */
        fun find(id: String): ImportedRecipe? = InternalId.canonical(id)?.let(sessions::get)?.original

        /** Возвращает снимок, используемый при показе и повторе. */
        fun current(id: String): CocktailRecipe? = InternalId.canonical(id)?.let(sessions::get)?.current

        /** Возвращает исходный снимок ключей графики без чтения справочника. */
        fun visualKeys(id: String): Map<String, String> =
            InternalId
                .canonical(id)
                ?.let(sessions::get)
                ?.catalogKeys
                .orEmpty()

        /** Обновляет снимок из локальной записи, сохраняя исходный ImportedRecipe. */
        fun useSaved(recipe: CocktailRecipe) {
            val id = checkNotNull(InternalId.canonical(recipe.id))
            sessions[id] = sessions[id]?.copy(current = recipe) ?: Session(null, recipe)
        }

        /** Закрепляет за графом право на освобождение текущей сессии. */
        fun acquire(id: String): Any = Any().also { owner -> InternalId.canonical(id)?.let { owners[it] = owner } }

        /** Освобождает данные, если граф по-прежнему владеет этой сессией. */
        fun release(
            id: String,
            owner: Any,
        ) {
            val key = InternalId.canonical(id) ?: return
            if (owners[key] === owner) finish(key)
        }

        /** Освобождает данные отменённой или завершённой сессии. */
        fun finish(id: String) {
            val key = InternalId.canonical(id) ?: return
            owners.remove(key)
            sessions.remove(key)
        }
    }
