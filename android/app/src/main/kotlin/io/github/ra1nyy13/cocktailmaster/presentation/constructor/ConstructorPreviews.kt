package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import android.content.res.Configuration
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme

@Preview(name = "Пустая стойка", widthDp = 412, heightDp = 850)
@Composable
private fun EmptyConstructorPreview() = CocktailMasterTheme { Surface { ConstructorScreen(ConstructorUiState(), ConstructorCallbacks()) } }

@Preview(name = "Один ингредиент", widthDp = 412, heightDp = 850)
@Composable
private fun SingleIngredientPreview() =
    CocktailMasterTheme {
        Surface { ConstructorScreen(ConstructorUiState(selected = previewIngredients().take(1)), ConstructorCallbacks()) }
    }

@Preview(name = "Светлая стойка", widthDp = 412, heightDp = 850, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun SelectedConstructorPreview() =
    CocktailMasterTheme(darkTheme = false) {
        Surface { ConstructorScreen(ConstructorUiState(selected = previewIngredients()), ConstructorCallbacks()) }
    }

@Preview(name = "Выполняется генерация", widthDp = 850, heightDp = 412)
@Composable
private fun GeneratingPreview() =
    CocktailMasterTheme {
        Surface {
            ConstructorScreen(
                ConstructorUiState(selected = previewIngredients(), generation = GenerationState.Running),
                ConstructorCallbacks(),
            )
        }
    }

@Preview(name = "Ошибка генерации", widthDp = 412, heightDp = 850)
@Composable
private fun GenerationErrorPreview() =
    CocktailMasterTheme {
        Surface {
            val error = GenerationState.Failed(DomainError.ServiceUnavailableWithRetry(5), 5)
            ConstructorScreen(ConstructorUiState(selected = previewIngredients(), generation = error), ConstructorCallbacks())
        }
    }

@Preview(name = "Выбор ингредиентов", widthDp = 412, heightDp = 850)
@Composable
private fun PickerPreview() =
    CocktailMasterTheme {
        val items = previewIngredients()
        IngredientPickerScreen(ConstructorUiState(items.take(2), IngredientCatalogState.Content(items)), PickerCallbacks())
    }

@Preview(name = "Загрузка справочника", widthDp = 850, heightDp = 412)
@Composable
private fun PickerLoadingPreview() =
    CocktailMasterTheme {
        IngredientPickerScreen(ConstructorUiState(catalog = IngredientCatalogState.Loading), PickerCallbacks())
    }

@Composable
private fun previewIngredients(): List<CatalogIngredient> =
    listOf(
        Triple(R.string.preview_gin, R.string.preview_base, "gin"),
        Triple(R.string.preview_lime, R.string.preview_fruit, "lime"),
        Triple(R.string.preview_mint, R.string.preview_herb, "mint"),
    ).mapIndexed { index, (name, category, key) ->
        CatalogIngredient(
            "abcdef00-1234-4321-8765-00000000000${index + 1}",
            stringResource(name),
            IngredientCategory(key, stringResource(category)),
            setOf(IngredientAction.ADD),
            key,
        )
    }
