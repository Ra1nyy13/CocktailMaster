package io.github.ra1nyy13.cocktailmaster.domain.repository

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import kotlinx.coroutines.flow.Flow

/**
 * Локальная коллекция рецептов. Идентичность внутреннего UUID не зависит от регистра.
 * Адаптер переводит ожидаемые ошибки хранения в типизированный результат и распространяет отмену корутины.
 */
interface SavedRecipeRepository {
    /**
     * Наблюдает снимки от новых к старым по времени первого сохранения.
     * Пустая коллекция приходит как успех, ожидаемый сбой приходит как Failure.
     * Поток может продолжить эмиссии после восстановления хранилища.
     */
    fun observeAll(): Flow<DomainResult<List<CocktailRecipe>>>

    /** Читает локальную запись по UUID. Успех с null означает отсутствие записи. */
    suspend fun getById(id: String): DomainResult<CocktailRecipe?>

    /** Ищет запись по источнику и точному внешнему ID. Успех с null означает отсутствие записи. */
    suspend fun findBySourceId(
        source: RecipeSource,
        sourceRecipeId: String,
    ): DomainResult<CocktailRecipe?>

    /**
     * Атомарно проверяет уникальность и создаёт рецепт, состав и шаги.
     * Для TheCocktailDB уникальна пара источник и внешний ID, для остальных — внутренний UUID.
     * Внутренний UUID также уникален для всех записей. При совпадении внешнего ID возвращает фактическую копию.
     * Конфликт внутреннего UUID с другим внешним рецептом возвращается как WriteConflict.
     * Повторное сохранение сохраняет существующие поля и дату первой записи.
     */
    suspend fun createIfAbsent(recipe: CocktailRecipe): DomainResult<CreateRecipeResult>

    /**
     * Атомарно меняет рецепт, состав и шаги только при совпадении текущей записи с [expected].
     * ID, источник, внешний ID и дата первого сохранения сохраняются.
     * Возвращает MISSING для удалённой записи и CONFLICT при изменении исходного снимка.
     */
    suspend fun update(
        recipe: CocktailRecipe,
        expected: CocktailRecipe,
    ): DomainResult<RecipeWriteStatus>

    /** Атомарно удаляет рецепт и его состав и шаги. false означает отсутствие записи. */
    suspend fun deleteById(id: String): DomainResult<Boolean>
}
