package cl.gakuto.kizuna.catalog

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import cl.gakuto.kizuna.data.GameDescriptor
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 7z is accepted for whole editions, only as a last resort. Local SQL and .invalid URLs only. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [26])
class RomgiSevenZEditionTest {
    private lateinit var context: Application
    private lateinit var dbFile: File
    private val descriptor = GameDescriptor("gc-fixture", "Orbit Fixture", "gc", "GameCube", "gc", "", region = "USA")

    @Before fun seed() {
        context = RuntimeEnvironment.getApplication()
        dbFile = File(context.filesDir, "romgi-catalog/romdb.db")
        dbFile.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            db.execSQL("CREATE TABLE entries(slug TEXT, rom_id TEXT, title TEXT, platform TEXT, boxart_url TEXT)")
            db.execSQL("CREATE TABLE links(entry TEXT, name TEXT, type TEXT, format TEXT, url TEXT, filename TEXT, host TEXT, size INTEGER)")
            db.execSQL("CREATE TABLE entry_groups(id TEXT, title TEXT, kind TEXT, member_count INTEGER)")
            db.execSQL("CREATE TABLE entry_group_members(entry TEXT, group_id TEXT, member_index INTEGER, member_label TEXT)")
            // Exercise the production catalog validity gate rather than bypassing it for tests.
            repeat(101) { n ->
                db.execSQL("INSERT INTO entries VALUES (?, NULL, ?, 'nes', NULL)", arrayOf("padding$n", "Padding $n"))
                db.execSQL("INSERT INTO links VALUES (?, 'padding', 'Game', 'nes', 'https://example.invalid/padding.nes', 'padding.nes', 'fixture', 8192)", arrayOf("padding$n"))
            }
            db.execSQL("CREATE TABLE padding(data BLOB)")
            db.execSQL("INSERT INTO padding VALUES(zeroblob(1000000))")
        }
    }

    @Test fun aGameCubeGameThatOnlyExistsAs7zIsNowOffered() = runBlocking {
        entry("one", "Orbit Fixture (USA)")
        link("one", "game.7z", "RVZ")
        val plan = RomgiCatalog(context, allowTorrents = false).resolveEditions(descriptor).recommended
        assertEquals("game.7z", plan.discs.single().source.fileName)
    }

    @Test fun zipStillWinsOver7zInTheSameEdition() = runBlocking {
        entry("one", "Orbit Fixture (USA)")
        link("one", "game.7z", "RVZ")
        link("one", "game.zip", "ISO")
        val resolution = RomgiCatalog(context, allowTorrents = false).resolveEditions(descriptor)
        assertEquals("game.zip", resolution.recommended.discs.single().source.fileName)
    }

    @Test fun singleSourceResolutionStillLeavesDiscConsole7zOut() = runBlocking {
        entry("one", "Orbit Fixture (USA)")
        link("one", "game.7z", "RVZ")
        link("one", "game.rvz", "RVZ")
        assertEquals("game.rvz", RomgiCatalog(context, allowTorrents = false).resolve(descriptor).fileName)
    }

    private fun entry(slug: String, title: String) = write { db ->
        db.execSQL("INSERT INTO entries VALUES (?, NULL, ?, 'gc', NULL)", arrayOf(slug, title))
    }

    private fun link(slug: String, file: String, format: String) = write { db ->
        db.execSQL("INSERT INTO links VALUES (?, 'USA', 'Game', ?, ?, ?, 'fixture', 8192)",
            arrayOf(slug, format, "https://example.invalid/$file", file))
    }

    private fun write(block: (SQLiteDatabase) -> Unit) {
        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use(block)
    }
}
