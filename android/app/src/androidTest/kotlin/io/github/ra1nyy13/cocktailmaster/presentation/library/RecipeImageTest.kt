package io.github.ra1nyy13.cocktailmaster.presentation.library

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.recipeImageRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory

@RunWith(AndroidJUnit4::class)
internal class RecipeImageTest {
    @Test
    fun cacheOnlyReadsSharedDiskEntryAndCacheMissNeverReachesDns() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val folder = createTempDirectory(context.cacheDir.toPath(), "recipe-image").toFile()
            val cache = DiskCache.Builder().directory(folder.toOkioPath()).build()
            val dnsCalls = AtomicInteger()
            val client =
                OkHttpClient
                    .Builder()
                    .dns(
                        object : Dns {
                            override fun lookup(hostname: String): List<InetAddress> {
                                dnsCalls.incrementAndGet()
                                throw UnknownHostException(hostname)
                            }
                        },
                    ).build()
            val loader =
                ImageLoader
                    .Builder(context)
                    .diskCache(cache)
                    .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
                    .build()
            try {
                assertNull(recipeImageRequest(context, "file:///etc/hosts", cacheOnly = true))
                val url = "https://image.test.invalid/cocktail.png"
                val request = checkNotNull(recipeImageRequest(context, url, cacheOnly = true))
                assertTrue(loader.execute(request) is ErrorResult)
                assertEquals(0, dnsCalls.get())

                val editor = checkNotNull(cache.openEditor(url))
                val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                try {
                    editor.data
                        .toFile()
                        .outputStream()
                        .use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    editor.commit()
                } finally {
                    bitmap.recycle()
                }
                val result = loader.execute(request) as SuccessResult
                assertEquals(DataSource.DISK, result.dataSource)
                assertEquals(0, dnsCalls.get())
            } finally {
                loader.shutdown()
                cache.shutdown()
                folder.deleteRecursively()
            }
            Unit
        }
}
