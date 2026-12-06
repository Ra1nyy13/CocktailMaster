package io.github.ra1nyy13.cocktailmaster.presentation

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Точка входа в интерфейс CocktailMaster. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel by viewModels<SettingsViewModel>()

    /** Размещает стартовую поверхность с учётом системных панелей. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val settings = state.settings ?: AppSettings()
            SideEffect {
                val style =
                    SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { settings.darkTheme }
                enableEdgeToEdge(style, style)
            }
            Start(
                dark = settings.darkTheme,
                dynamic = settings.dynamicColors,
                toggleTheme = settingsViewModel::toggleTheme,
                toggleDynamic = settingsViewModel::toggleDynamicColors,
                settingsAvailable = state.canChange,
                settingsError =
                    when {
                        state.readError != null -> R.string.settings_read_error
                        state.writeError != null -> R.string.settings_write_error
                        else -> null
                    },
                retryRead = if (state.readError != null) settingsViewModel::retryRead else null,
            )
        }
    }
}

@Composable
private fun Start(
    dark: Boolean = true,
    dynamic: Boolean = false,
    toggleTheme: () -> Unit = {},
    toggleDynamic: () -> Unit = {},
    settingsAvailable: Boolean = true,
    @StringRes settingsError: Int? = null,
    retryRead: (() -> Unit)? = null,
) {
    CocktailMasterTheme(dark, dynamic) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = Layout.space16)) {
                Text(stringResource(R.string.app_name))
                TextButton(onClick = toggleTheme, enabled = settingsAvailable) {
                    Text(stringResource(if (dark) R.string.use_light else R.string.use_dark))
                }
                if (Build.VERSION.SDK_INT >=
                    31
                ) {
                    TextButton(
                        onClick = toggleDynamic,
                        enabled = settingsAvailable,
                    ) { Text(stringResource(if (dynamic) R.string.dynamic_off else R.string.dynamic_on)) }
                }
                if (settingsError != null) {
                    Text(stringResource(settingsError), color = MaterialTheme.colorScheme.error)
                }
                if (retryRead != null) {
                    TextButton(onClick = retryRead) { Text(stringResource(R.string.retry)) }
                }
            }
        }
    }
}

@Preview
@Composable
private fun DarkPreview() = Start()

@Preview
@Composable
private fun LightPreview() = Start(false)
