package io.github.ra1nyy13.cocktailmaster.presentation.testing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable

/** Непубличный контейнер instrumentation для проверки пересоздания Activity с тестовыми зависимостями. */
internal class ConstructorTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { testContent?.invoke() }
    }

    companion object {
        var testContent: (@Composable () -> Unit)? = null
    }
}
