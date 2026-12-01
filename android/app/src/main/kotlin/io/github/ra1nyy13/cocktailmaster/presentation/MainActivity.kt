package io.github.ra1nyy13.cocktailmaster.presentation

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Точка входа в интерфейс CocktailMaster. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Размещает стартовую поверхность с учётом системных панелей. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = rememberSaveable { mutableStateOf(true) }
            val dynamic = rememberSaveable { mutableStateOf(false) }
            SideEffect {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark.value }
                enableEdgeToEdge(style, style)
            }
            Start(dark.value, dynamic.value, { dark.value = !dark.value }, { dynamic.value = !dynamic.value })
        }
    }
}

@Composable
private fun Start(
    dark: Boolean = true,
    dynamic: Boolean = false,
    toggleTheme: () -> Unit = {},
    toggleDynamic: () -> Unit = {},
) {
    CocktailMasterTheme(dark, dynamic) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = Layout.space16)) {
                Text(stringResource(R.string.app_name))
                TextButton(onClick = toggleTheme) { Text(stringResource(if (dark) R.string.use_light else R.string.use_dark)) }
                if (Build.VERSION.SDK_INT >=
                    31
                ) {
                    TextButton(
                        onClick = toggleDynamic,
                    ) { Text(stringResource(if (dynamic) R.string.dynamic_off else R.string.dynamic_on)) }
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
