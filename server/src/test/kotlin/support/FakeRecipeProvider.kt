package support

import domain.model.CatalogIngredient
import domain.model.RecipeDraft
import service.RecipeProvider

/** Фиксирует вход провайдера и возвращает результат переданного сценария. */
class FakeRecipeProvider(private val answer: suspend (List<CatalogIngredient>) -> RecipeDraft = { recipeDraft(it) }) : RecipeProvider {
    val requests = mutableListOf<List<CatalogIngredient>>()

    /** Эмулирует ожидаемый результат, ошибку либо приостанавливаемый вызов. */
    override suspend fun generate(selected: List<CatalogIngredient>): RecipeDraft {
        requests.add(selected)
        return answer(selected)
    }
}
