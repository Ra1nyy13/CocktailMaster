package io.github.ra1nyy13.cocktailmaster.presentation.lab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme

/** Отдельная точка входа для лаборатории в debug APK. */
@AndroidEntryPoint
internal class PreparationLabActivity : ComponentActivity() {
    /** Открывает лабораторию с локальным сценарием из разрешённых параметров запуска. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initial =
            LabOptions(
                preset = option("preset", LabPreset.SEQUENTIAL),
                action = option("action", LabAction.ADD),
                ingredient = option("ingredient", LabIngredient.GIN),
                measure = option("measure", LabMeasure.ML),
            )
        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by rememberSaveable { mutableStateOf(intent.getBooleanExtra("dark", systemDark)) }
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            CocktailMasterTheme(dark, dynamicColor = false) {
                PreparationLab(
                    model = hiltViewModel(),
                    initial = initial,
                    step = intent.getIntExtra("step", -1),
                    frame = intent.getIntExtra("frame", -1),
                    dark = dark,
                    initialGeometry = intent.getBooleanExtra("geometry", false),
                    changeTheme = { dark = !dark },
                )
            }
        }
    }

    private inline fun <reified T : Enum<T>> option(
        key: String,
        fallback: T,
    ): T = enumValues<T>().firstOrNull { it.name == intent.getStringExtra(key) } ?: fallback
}
