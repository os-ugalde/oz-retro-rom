package cl.gakuto.kizuna.util

import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class LibretroSymlinkTest {
    private val folder = "https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation/master/Named_Boxarts"
    private val link = "$folder/Game%20(Europe).png"
    private val target = "$folder/Juego%20(USA).png"

    @Test
    fun linkPointsToAnotherImageOfTheSameFolder() {
        assertEquals(target, LibretroSymlink.targetUrl(link, "text/plain; charset=utf-8", "Juego (USA).png"))
        // Characters with a meaning inside a URL stay part of the file name.
        assertEquals("$folder/A%3Fb%23c%25.png", LibretroSymlink.targetUrl(link, "text/plain", "A?b#c%.png"))
    }

    @Test
    fun anythingElseIsIgnored() {
        fun rejected(url: String = link, type: String? = "text/plain", body: String = "Juego (USA).png") =
            assertNull("$url $type $body", LibretroSymlink.targetUrl(url, type, body))

        rejected(url = link.replace("raw.githubusercontent.com", "example.com"))
        rejected(url = link.replace("raw.githubusercontent.com", "raw.githubusercontent.com.example.com"))
        rejected(url = link.replace("https://", "http://"))
        rejected(url = link.replace("/libretro-thumbnails/", "/someone/"))
        rejected(url = link.replace("/libretro-thumbnails/", "/libretro-thumbnails/../someone/"))
        listOf(null, "image/png", "text/html", "application/octet-stream").forEach { rejected(type = it) }
        listOf(
            "", ".png", "Juego.jpg", "../Juego.png", "a/Juego.png", "a\\Juego.png", "Juego..png",
            "Juego.png\n", "a\nJuego.png", "a\u0000Juego.png", "x".repeat(300) + ".png",
        ).forEach { rejected(body = it) }
    }

    @Test
    fun interceptorFollowsOneLinkAndOnlyOne() {
        val chain = FakeChain(link, mapOf(link to text("Juego (USA).png"), target to text("Otro.png")))
        val response = LibretroSymlink.interceptor.intercept(chain)

        assertEquals(listOf(link, target), chain.asked)
        assertEquals("Otro.png", response.body!!.string())
    }

    @Test
    fun interceptorLeavesOtherAnswersUntouched() {
        listOf(text("../Juego.png"), text("x".repeat(400) + ".png"), "PNG" to "image/png").forEach { answer ->
            val chain = FakeChain(link, mapOf(link to answer))
            val response = LibretroSymlink.interceptor.intercept(chain)

            assertEquals(listOf(link), chain.asked)
            assertEquals(answer.first, response.body!!.string())
        }
    }

    private fun text(body: String) = body to "text/plain; charset=utf-8"

    private class FakeChain(url: String, private val answers: Map<String, Pair<String, String>>) : Interceptor.Chain {
        private val first = Request.Builder().url(url).build()
        val asked = mutableListOf<String>()

        override fun request(): Request = first

        override fun proceed(request: Request): Response {
            val url = request.url.toString()
            asked += url
            val (body, type) = answers.getValue(url)
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", type)
                .body(body.toResponseBody(type.toMediaType()))
                .build()
        }

        override fun call(): Call = throw UnsupportedOperationException()
        override fun connection(): Connection? = null
        override fun connectTimeoutMillis() = 0
        override fun readTimeoutMillis() = 0
        override fun writeTimeoutMillis() = 0
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit) = this
        override fun withReadTimeout(timeout: Int, unit: TimeUnit) = this
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit) = this
    }
}
