package cl.gakuto.kizuna.util

import java.io.IOException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * libretro-thumbnails keeps many images as git symlinks: raw.githubusercontent then answers with
 * a short text naming the real file of the same folder instead of with a picture.
 */
object LibretroSymlink {
    const val MAX_BODY_BYTES = 300
    private const val HOST = "raw.githubusercontent.com"
    private const val PATH_PREFIX = "/libretro-thumbnails/"

    /** URL of the image that [body] points at, or null when the answer is not a trustworthy link. */
    fun targetUrl(url: String, contentType: String?, body: String): String? {
        if (!mayBeLink(url, contentType)) return null
        if (body.toByteArray(Charsets.UTF_8).size > MAX_BODY_BYTES) return null
        if (!body.endsWith(".png", ignoreCase = true) || body.length == ".png".length) return null
        if (".." in body || body.any { it == '/' || it == '\\' || it.isISOControl() }) return null
        val source = url.toHttpUrlOrNull() ?: return null
        return source.newBuilder()
            .setPathSegment(source.pathSize - 1, body)
            .query(null)
            .build()
            .toString()
    }

    fun mayBeLink(url: String, contentType: String?): Boolean {
        val source = url.toHttpUrlOrNull() ?: return false
        return source.isHttps && source.host == HOST && source.encodedPath.startsWith(PATH_PREFIX) &&
            contentType?.substringBefore(';')?.trim().equals("text/plain", ignoreCase = true)
    }

    /** Follows one link, never two. */
    val interceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        val target = linkTarget(response) ?: return@Interceptor response
        response.close()
        chain.proceed(request.newBuilder().url(target).build())
    }

    private fun linkTarget(response: Response): String? {
        val url = response.request.url.toString()
        val type = response.header("Content-Type")
        if (response.code != 200 || !mayBeLink(url, type)) return null
        return try {
            targetUrl(url, type, response.peekBody(MAX_BODY_BYTES + 1L).string())
        } catch (error: IOException) {
            response.close()
            throw error
        }
    }
}
