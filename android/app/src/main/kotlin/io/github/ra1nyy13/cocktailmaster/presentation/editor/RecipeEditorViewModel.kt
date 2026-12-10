package io.github.ra1nyy13.cocktailmaster.presentation.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.UpdateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Определяет, создаёт ли форма рецепт или записывает правки по локальному UUID. */
internal sealed interface RecipeEditorMode {
    data object Create : RecipeEditorMode

    data class EditSaved(
        val recipeId: String,
    ) : RecipeEditorMode
}

/** Состояние формы, записи, необязательного справочника и очереди подтверждений. */
internal data class RecipeEditorUiState(
    val mode: RecipeEditorMode,
    val form: RecipeEditorForm? = null,
    val readError: DomainError? = null,
    val catalog: LoadState<List<CatalogIngredient>> = LoadState.Loading,
    val errors: RecipeEditorErrors = RecipeEditorErrors(),
    val writeError: DomainError? = null,
    val dirty: Boolean = false,
    val writing: Boolean = false,
    val saved: Boolean = false,
    val reviewInstructions: Boolean = false,
    val pendingNotices: Int = 0,
)

/** Ведёт форму одного маршрута и сохраняет её через доменные операции с проверкой исходного снимка. */
@HiltViewModel
internal class RecipeEditorViewModel
    @Inject
    constructor(
        private val create: CreateRecipeUseCase,
        private val update: UpdateRecipeUseCase,
        private val getSaved: GetSavedRecipeUseCase,
        private val getIngredients: GetIngredientsUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow(RecipeEditorUiState(RecipeEditorMode.Create))
        val uiState = state.asStateFlow()
        private var opened = false
        private var draftId: String? = null
        private var original: CocktailRecipe? = null
        private var baseline = RecipeEditorForm()
        private var readJob: Job? = null
        private var catalogJob: Job? = null

        /** Загружает исходный снимок один раз за время жизни редактора. */
        fun open(mode: RecipeEditorMode) {
            if (opened) return
            opened = true
            state.update { it.copy(mode = mode) }
            when (mode) {
                RecipeEditorMode.Create -> {
                    draftId = create.newDraftId()
                    state.update { it.copy(form = baseline) }
                }
                is RecipeEditorMode.EditSaved -> retryRead()
            }
        }

        /** Повторяет начальное чтение, пока форма не открыта. */
        fun retryRead() {
            val mode = state.value.mode as? RecipeEditorMode.EditSaved ?: return
            if (state.value.form != null || readJob?.isActive == true) return
            state.update { it.copy(readError = null) }
            readJob =
                viewModelScope.launch {
                    when (val result = getSaved(mode.recipeId)) {
                        is DomainResult.Success -> {
                            original = result.data
                            baseline = RecipeEditorForm.from(result.data)
                            state.update { it.copy(form = baseline) }
                        }
                        is DomainResult.Failure -> state.update { it.copy(readError = result.error) }
                    }
                }
        }

        /** Запрашивает справочник по выбору пользователя, сохраняя ручной ввод доступным. */
        fun loadCatalog() {
            if (state.value.catalog is LoadState.Content || state.value.catalog == LoadState.Empty || catalogJob?.isActive == true) return
            state.update { it.copy(catalog = LoadState.Loading) }
            catalogJob =
                viewModelScope.launch {
                    val catalog =
                        when (val result = getIngredients()) {
                            is DomainResult.Success -> if (result.data.isEmpty()) LoadState.Empty else LoadState.Content(result.data)
                            is DomainResult.Failure -> LoadState.Error(result.error)
                        }
                    state.update { it.copy(catalog = catalog) }
                }
        }

        /** Меняет сырой текст названия. */
        fun editName(value: String) = edit { it.copy(name = value) }

        /** Меняет исходный текст инструкции. */
        fun editInstructions(value: String) = edit { it.copy(instructions = value) }

        /** Меняет метод приготовления. */
        fun selectMethod(value: PreparationMethod?) = edit { it.copy(method = value) }

        /** Добавляет продукт либо заменяет исходный продукт новой строкой на том же месте. */
        fun chooseIngredient(
            replaceId: String?,
            name: String,
            catalogId: String?,
        ) = edit { form ->
            val rows = form.ingredients.toMutableList()
            val index = rows.indexOfFirst { it.id == replaceId }
            val previous = rows.getOrNull(index)
            when {
                replaceId != null && previous == null -> form
                previous != null && previous.name == name && previous.catalogId == catalogId -> form
                else -> {
                    val row = IngredientInput(create.newDraftId(), catalogId, name)
                    if (index >= 0) rows[index] = row else rows.add(row)
                    form.copy(ingredients = rows)
                }
            }
        }

        /** Меняет текст количества и сохраняет UUID строки. */
        fun editAmount(
            id: String,
            amount: String,
        ) = editIngredient(id) { it.copy(amount = amount) }

        /** Меняет единицу измерения и сохраняет UUID строки. */
        fun selectUnit(
            id: String,
            unit: MeasurementUnit,
        ) = editIngredient(id) { it.copy(unit = unit) }

        /** Открывает ввод точной меры вместо исходной импортированной меры. */
        fun useMeasuredQuantity(id: String) = editIngredient(id) { it.copy(preservedMeasure = null) }

        /** Убирает строку состава по UUID. */
        fun removeIngredient(id: String) = edit { form -> form.copy(ingredients = form.ingredients.filterNot { it.id == id }) }

        /** Меняет позицию строки на одну вверх или вниз. */
        fun moveIngredient(
            id: String,
            offset: Int,
        ) = edit { form ->
            val index = form.ingredients.indexOfFirst { it.id == id }
            val target = index + offset
            if (index !in form.ingredients.indices || target !in form.ingredients.indices) {
                form
            } else {
                val rows = form.ingredients.toMutableList()
                rows.add(target, rows.removeAt(index))
                form.copy(ingredients = rows)
            }
        }

        /** Проверяет и записывает текущий снимок, блокируя повторный запуск и изменения во время операции. */
        fun save() {
            val current = state.value
            val form = current.form ?: return
            if (current.writing) return
            state.update { it.copy(writing = true, errors = RecipeEditorErrors(), writeError = null) }
            val before = original
            val edits = form.toEdits(before?.imageUrl)
            viewModelScope.launch {
                if (before == null) {
                    when (val result = create(checkNotNull(draftId), edits)) {
                        is DomainResult.Success ->
                            when (val created = result.data) {
                                is CreateRecipeResult.Created -> saved(created.recipe, form, notify = true)
                                is CreateRecipeResult.AlreadyExists -> failed(DomainError.WriteConflict, form)
                            }
                        is DomainResult.Failure -> failed(result.error, form)
                    }
                } else {
                    when (val result = update(before, edits)) {
                        is DomainResult.Success ->
                            when (val updated = result.data) {
                                is UpdateRecipeResult.Updated -> {
                                    val edit = updated.edit
                                    val review =
                                        before.source == RecipeSource.GEMINI && (edit.planInvalidated || edit.shouldReviewInstructions)
                                    saved(edit.recipe, form, notify = true, review = review)
                                }
                                is UpdateRecipeResult.Unchanged -> saved(updated.recipe, form, notify = false)
                            }
                        is DomainResult.Failure -> failed(result.error, form)
                    }
                }
            }
        }

        /** Удаляет одно уведомление из очереди после его первой отрисовки. */
        fun acknowledgeSavedNotice() {
            state.update { it.copy(pendingNotices = (it.pendingNotices - 1).coerceAtLeast(0)) }
        }

        private fun editIngredient(
            id: String,
            change: (IngredientInput) -> IngredientInput,
        ) = edit { form -> form.copy(ingredients = form.ingredients.map { if (it.id == id) change(it) else it }) }

        private fun edit(change: (RecipeEditorForm) -> RecipeEditorForm) {
            val current = state.value
            val form = current.form ?: return
            if (current.writing) return
            val changed = change(form)
            if (changed != form) {
                state.update {
                    it.copy(
                        form = changed,
                        dirty = changed != baseline,
                        saved = false,
                        errors = it.errors.afterEdit(form, changed),
                    )
                }
            }
        }

        private fun saved(
            recipe: CocktailRecipe,
            form: RecipeEditorForm,
            notify: Boolean,
            review: Boolean = false,
        ) {
            original = recipe
            baseline = form
            state.update {
                it.copy(
                    mode = RecipeEditorMode.EditSaved(recipe.id),
                    dirty = false,
                    writing = false,
                    saved = true,
                    reviewInstructions = it.reviewInstructions || review,
                    pendingNotices = it.pendingNotices + if (notify) 1 else 0,
                )
            }
        }

        private fun failed(
            error: DomainError,
            form: RecipeEditorForm,
        ) {
            val errors =
                if (error is DomainError.Validation) {
                    RecipeEditorErrors.from(
                        error.issues,
                        form.ingredients,
                    )
                } else {
                    RecipeEditorErrors()
                }
            state.update { it.copy(writing = false, saved = false, errors = errors, writeError = error) }
        }
    }
