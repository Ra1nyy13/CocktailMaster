package io.github.ra1nyy13.cocktailmaster.presentation

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import io.github.ra1nyy13.cocktailmaster.BuildConfig
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId

// Содержит UUID и название варианта выбора в редакторе.
internal data class IngredientChoice(
    val id: String,
    val name: String,
)

// Ограничивает каталог и состав только в презентационной сборке.
internal class PresentationPolicy(
    val enabled: Boolean,
) {
    val alcoholFilter = if (enabled) AlcoholFilter.NON_ALCOHOLIC else AlcoholFilter.ALL
    val offlineIngredients: List<IngredientChoice>? = allowedIngredients.takeIf { enabled }

    // Проверяет UUID независимо от регистра и отображаемого названия.
    fun allowsIngredient(id: String): Boolean = !enabled || InternalId.canonical(id) in namesById

    // Выбирает только разрешенные записи сетевого справочника.
    fun filterIngredients(items: List<CatalogIngredient>): List<CatalogIngredient> = items.filter { allowsIngredient(it.id) }

    // Возвращает утвержденное название для записи из локального списка.
    fun ingredientName(id: String?): String? = namesById[id?.let(InternalId::canonical)]

    private companion object {
        val allowedIngredients =
            listOf(
                IngredientChoice("06dfb410-3bd3-4c57-bac1-992a934dda68", "Вода"),
                IngredientChoice("15bcf1de-0093-503f-80be-8a1652131fae", "Тоник"),
                IngredientChoice("9c89409f-c6e5-40b6-a926-d057bef67178", "Кола"),
                IngredientChoice("5a650ae8-b302-41d9-a1f4-f299e6f8abc8", "Sprite"),
                IngredientChoice("c456647a-1398-4236-97a8-57729a3ea065", "Лайм"),
                IngredientChoice("b16408e9-58db-47a7-bf0a-23aea7a95144", "Мята"),
                IngredientChoice("1d8ecdab-e9a9-5d01-90f4-ef0a0ed0aab2", "Сахар"),
                IngredientChoice("3bcdc89b-ac82-4cf4-9ca0-9be86031b91e", "Лёд"),
            )
        val namesById = allowedIngredients.associate { it.id to it.name }
    }
}

@Module
@InstallIn(ViewModelComponent::class)
internal object PresentationPolicyModule {
    @Provides
    fun policy(): PresentationPolicy = PresentationPolicy(BuildConfig.PRESENTATION_MODE)
}
