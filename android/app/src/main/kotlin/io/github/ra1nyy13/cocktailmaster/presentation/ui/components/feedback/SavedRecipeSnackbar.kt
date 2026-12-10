package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import kotlinx.coroutines.delay

private enum class NoticeStage { Ready, Visible, Between }

/** Подтверждает одно сохранение после первого видимого кадра и даёт время прочитать каждое уведомление. */
@Composable
internal fun SavedRecipeSnackbar(
    pending: Boolean,
    canDraw: () -> Boolean,
    onDrawn: () -> Unit,
    modifier: Modifier,
) {
    var stage by remember { mutableStateOf(NoticeStage.Ready) }
    val accessibility = LocalAccessibilityManager.current
    val view = LocalView.current
    LaunchedEffect(stage) {
        when (stage) {
            NoticeStage.Ready -> Unit
            NoticeStage.Visible -> {
                val timeout = accessibility?.calculateRecommendedTimeoutMillis(4_000L, containsIcons = true, containsText = true)
                delay(timeout ?: 4_000L)
                stage = NoticeStage.Between
            }
            NoticeStage.Between -> {
                delay(200L)
                stage = NoticeStage.Ready
            }
        }
    }
    if (stage == NoticeStage.Visible || (pending && stage == NoticeStage.Ready)) {
        CocktailSnackbar(
            stringResource(R.string.recipe_saved_notice),
            isError = false,
            modifier =
                modifier
                    .drawWithContent {
                        if (view.isShown && canDraw()) {
                            drawContent()
                            if (pending && stage == NoticeStage.Ready) {
                                stage = NoticeStage.Visible
                                onDrawn()
                            }
                        }
                    },
        )
    }
}
