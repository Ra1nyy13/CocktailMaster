package io.github.ra1nyy13.cocktailmaster.presentation

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppearanceActions
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RecipeEditorNotices
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import javax.inject.Inject

/** Точка входа в интерфейс CocktailMaster и основной граф приложения. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel by viewModels<SettingsViewModel>()

    @Inject
    internal lateinit var sessions: RecipeSessionStore

    @Inject
    internal lateinit var editorNotices: RecipeEditorNotices

    /** Применяет сохранённое оформление и размещает навигацию с учётом системных панелей. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val settings = state.settings ?: AppSettings()
            SideEffect {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { settings.darkTheme }
                enableEdgeToEdge(style, style)
            }
            CocktailMasterTheme(settings.darkTheme, settings.dynamicColors) {
                AppNavigation(
                    sessions,
                    state,
                    AppearanceActions(settingsViewModel::toggleTheme, settingsViewModel::toggleDynamicColors, settingsViewModel::retryRead),
                    editorNotices,
                )
            }
        }
    }
}
