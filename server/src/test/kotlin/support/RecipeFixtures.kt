package support

import domain.model.CatalogIngredient
import domain.model.DraftIngredient
import domain.model.DraftStep
import domain.model.RecipeDraft
import kotlin.uuid.Uuid

/** Создаёт каталог с известными действиями для тестов генерации. */
fun catalog(size: Int = 3) = List(size) { index ->
    CatalogIngredient(Uuid.random(), "Ингредиент ${index + 1}", "FRUIT", "Фрукты", null, setOf("ADD", "SLICE"))
}

/** Формирует корректный черновик с одним ADD для каждого ингредиента. */
fun recipeDraft(items: List<CatalogIngredient>, method: String = "BUILD") = RecipeDraft(
    name = "Коктейль",
    instructions = "Смешайте ингредиенты",
    method = method,
    ingredients = items.map { DraftIngredient(it.id.toString(), 10.0, "ML") },
    steps = items.map { DraftStep("INGREDIENT", it.id.toString(), "ADD") } +
        if (method == "BUILD") emptyList() else listOf(DraftStep("MIXING", method = method))
)
