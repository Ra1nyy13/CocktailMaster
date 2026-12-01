package io.github.ra1nyy13.cocktailmaster.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme

/** Точка входа в интерфейс CocktailMaster. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Размещает стартовую поверхность с учётом системных панелей. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Start() }
    }
}

@Composable
private fun Start(dark: Boolean = true) {
    CocktailMasterTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) { Text(stringResource(R.string.app_name)) }
        }
    }
}

@Preview
@Composable
private fun DarkPreview() = Start()

@Preview
@Composable
private fun LightPreview() = Start(false)
