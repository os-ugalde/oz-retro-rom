package cl.gakuto.kizuna.ftp

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Optional check against a real console. Skipped unless OZ_FTP_HOST is set (the IP is never
 * stored in the repo). OZ_FTP_PORT defaults to 2121 (GoldHEN) and OZ_FTP_DIR to "/data".
 * Uploads a 1 KB oz-prueba.txt, confirms it and deletes it.
 */
class FtpRealConsoleTest {
    @Test fun uploadConfirmAndDeleteATinyFileOnTheRealConsole() {
        val host = System.getenv("OZ_FTP_HOST").orEmpty()
        assumeTrue("OZ_FTP_HOST not set", host.isNotBlank())
        val port = System.getenv("OZ_FTP_PORT")?.toIntOrNull() ?: 2121
        val dir = System.getenv("OZ_FTP_DIR").orEmpty().ifBlank { "/data" }
        val payload = ByteArray(1_024) { (it % 26 + 'a'.code).toByte() }

        FtpBackgroundManager.FtpClientSession(host, port).use { ftp ->
            ftp.connectAndLogin("anonymous", "")
            println("PWD: ${ftp.pwd()}")
            println("Folders in /: ${runCatching { ftp.listDirs("/") }.getOrElse { "error: ${it.message}" }}")
            System.getenv("OZ_FTP_LIST").orEmpty().split(',').map(String::trim).filter(String::isNotBlank).forEach { path ->
                println("Folders in $path: ${runCatching { ftp.listDirs(path) }.getOrElse { "error: ${it.message}" }}")
            }
            System.getenv("OZ_FTP_FILES").orEmpty().split(',').map(String::trim).filter(String::isNotBlank).forEach { path ->
                val names = runCatching { ftp.ensureRemoteDir(path); ftp.listNames() }.getOrElse { listOf("error: ${it.message}") }
                println("Files in $path (${names.size}): ${names.take(40)}")
            }
            val resolved = ftp.ensureRemoteDir(dir)
            println("Folder ready: $resolved")
            println("Folders in $resolved: ${runCatching { ftp.listDirs(resolved) }.getOrElse { "error: ${it.message}" }}")
            ftp.ensureRemoteDir(resolved)
            ftp.stor("$resolved/oz-prueba.txt", payload.inputStream()) {}
            println("SIZE: ${ftp.remoteSize("oz-prueba.txt")}")
            println("NLST has it: ${ftp.listNames().any { it.substringAfterLast('/') == "oz-prueba.txt" }}")
            val confirmed = ftp.confirmUpload("oz-prueba.txt", payload.size.toLong())
            println("Deleted: ${ftp.delete("oz-prueba.txt")}")
            assertTrue("The console did not confirm oz-prueba.txt in $resolved", confirmed)
        }
    }
}
