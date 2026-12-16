package cl.gakuto.kizuna.auth

import cl.gakuto.kizuna.auth.InternetArchivePasswordLogin.FailureKind
import cl.gakuto.kizuna.auth.InternetArchivePasswordLogin.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric because org.json is an Android stub on the plain JVM.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InternetArchivePasswordLoginTest {

    @Test
    fun `success returns keys, both login cookies and the screen name`() {
        val body = """
            {"success": true, "values": {
              "s3": {"access": "AAAAAAAAAAAAAAAA", "secret": "BBBBBBBBBBBBBBBB"},
              "cookies": {"logged-in-user": "player%40example.org", "logged-in-sig": "sig123"},
              "screenname": "Player One"}}
        """.trimIndent()
        val outcome = InternetArchivePasswordLogin.parse(200, body)
        assertEquals(
            Outcome.Success(
                accessKey = "AAAAAAAAAAAAAAAA",
                secretKey = "BBBBBBBBBBBBBBBB",
                cookies = "logged-in-user=player%40example.org; logged-in-sig=sig123",
                screenName = "Player One",
            ),
            outcome,
        )
    }

    @Test
    fun `known reasons map to clear failures`() {
        assertEquals(
            Outcome.Failure(FailureKind.NO_ACCOUNT),
            InternetArchivePasswordLogin.parse(200, """{"success": false, "values": {"reason": "account_not_found"}}"""),
        )
        assertEquals(
            Outcome.Failure(FailureKind.WRONG_PASSWORD),
            InternetArchivePasswordLogin.parse(200, """{"success": false, "values": {"reason": "account_bad_password"}}"""),
        )
        assertEquals(
            Outcome.Failure(FailureKind.REJECTED, "account_locked"),
            InternetArchivePasswordLogin.parse(401, """{"success": false, "error": "account_locked"}"""),
        )
    }

    @Test
    fun `broken or keyless responses are server failures, never a fake success`() {
        assertEquals(FailureKind.SERVER, (InternetArchivePasswordLogin.parse(502, "<html>Bad gateway</html>") as Outcome.Failure).kind)
        assertEquals(FailureKind.SERVER, (InternetArchivePasswordLogin.parse(200, null) as Outcome.Failure).kind)
        assertEquals(
            FailureKind.SERVER,
            (InternetArchivePasswordLogin.parse(200, """{"success": true, "values": {"s3": {}}}""") as Outcome.Failure).kind,
        )
    }

    @Test
    fun `missing cookie half drops cookies but keeps the keys`() {
        val outcome = InternetArchivePasswordLogin.parse(
            200,
            """{"success": true, "values": {"s3": {"access": "A1", "secret": "S1"}, "cookies": {"logged-in-user": "x"}}}""",
        ) as Outcome.Success
        assertEquals("", outcome.cookies)
        assertEquals(null, outcome.screenName)
    }

    @Test
    fun `form body url-encodes email and password`() {
        val body = InternetArchivePasswordLogin.formBody(" me+oz@example.org ", "p&ss=word ñ")
        assertEquals("email=me%2Boz%40example.org&password=p%26ss%3Dword+%C3%B1", body)
    }

    @Test
    fun `messages are plain Spanish and mention the fix`() {
        val wrong = InternetArchivePasswordLogin.userMessage(Outcome.Failure(FailureKind.WRONG_PASSWORD))
        assertTrue(wrong.contains("Olvidé mi contraseña"))
        val none = InternetArchivePasswordLogin.userMessage(Outcome.Failure(FailureKind.NO_ACCOUNT))
        assertTrue(none.contains("correo"))
        assertFalse(InternetArchivePasswordLogin.userMessage(Outcome.Failure(FailureKind.SERVER)).contains("null"))
    }
}
