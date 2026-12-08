package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.RecipePlaceholder

/** Показывает фото поверх локальной заглушки. Локальным экранам доступен только кеш Coil. */
@Composable
internal fun RecipeImage(
    url: String?,
    cacheOnly: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val request =
        remember(context, url, cacheOnly) {
            recipeImageRequest(context, url, cacheOnly)
        }
    Box(modifier.clip(MaterialTheme.shapes.medium)) {
        RecipePlaceholder(Modifier.matchParentSize())
        if (request != null) {
            AsyncImage(request, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Формирует запрос с общим ключом кеша для онлайн- и офлайн-просмотра. */
internal fun recipeImageRequest(
    context: Context,
    url: String?,
    cacheOnly: Boolean,
): ImageRequest? =
    url
        ?.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
        ?.let {
            ImageRequest
                .Builder(context)
                .data(it)
                .networkCachePolicy(if (cacheOnly) CachePolicy.DISABLED else CachePolicy.ENABLED)
                .build()
        }
