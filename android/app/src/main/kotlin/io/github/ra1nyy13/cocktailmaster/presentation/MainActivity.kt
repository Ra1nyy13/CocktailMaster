package io.github.ra1nyy13.cocktailmaster.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.res.stringResource
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.R

/** Точка входа в интерфейс CocktailMaster. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Открывает стартовый экран при создании Activity. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BasicText(stringResource(R.string.app_name)) }
    }
}
