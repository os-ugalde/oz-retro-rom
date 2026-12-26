package cl.gakuto.kizuna.ui.compose

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageResult

/**
 * Installs a deterministic, offline-only Coil 3 [ImageLoader] for Roborazzi capture tests.
 * Remote HTTP/HTTPS requests fail immediately without touching the network so screenshots
 * never depend on live CDN latency or race conditions.
 */
object DeterministicCoilImageLoader {
    fun install(context: Context) {
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .networkCachePolicy(CachePolicy.DISABLED)
                .components {
                    add(
                        Interceptor { chain ->
                            val data = chain.request.data?.toString().orEmpty()
                            if (data.startsWith("http://", ignoreCase = true) ||
                                data.startsWith("https://", ignoreCase = true)
                            ) {
                                ErrorResult(
                                    image = null,
                                    request = chain.request,
                                    throwable = IllegalStateException("Offline Roborazzi test image loader"),
                                )
                            } else {
                                chain.proceed()
                            }
                        },
                    )
                }
                .build(),
        )
    }
}
