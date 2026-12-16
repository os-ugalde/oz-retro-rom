package cl.gakuto.kizuna.launch

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLaunchValidatorPrivateAccessTest {
    private val roots = listOf(
        File("/data/user/0/cl.gakuto.kizuna"),
        File("/data/user/0/cl.gakuto.kizuna/files"),
    )

    @Test
    fun rejectsFilesInsideThePrivateDataDirectory() {
        assertTrue(SessionLaunchValidator.isInsideAnyRoot(File("/data/user/0/cl.gakuto.kizuna/files/oz.json"), roots))
        assertTrue(SessionLaunchValidator.isInsideAnyRoot(File("/data/user/0/cl.gakuto.kizuna/databases/x.zip"), roots))
        assertTrue(SessionLaunchValidator.isInsideAnyRoot(File("/data/user/0/cl.gakuto.kizuna"), roots))
    }

    @Test
    fun allowsSharedStorageAndSiblingPackagesWithSimilarNames() {
        assertFalse(SessionLaunchValidator.isInsideAnyRoot(File("/storage/emulated/0/ROMs/game.sfc"), roots))
        assertFalse(SessionLaunchValidator.isInsideAnyRoot(File("/data/user/0/cl.gakuto.kizuna.other/files/a.zip"), roots))
    }

    @Test
    fun rejectsOwnProviderAuthorities() {
        assertTrue(SessionLaunchValidator.isOwnProviderAuthority("cl.gakuto.kizuna.files", "cl.gakuto.kizuna"))
        assertTrue(SessionLaunchValidator.isOwnProviderAuthority("CL.GAKUTO.KIZUNA.files", "cl.gakuto.kizuna"))
        assertTrue(SessionLaunchValidator.isOwnProviderAuthority("cl.gakuto.kizuna", "cl.gakuto.kizuna"))
    }

    @Test
    fun allowsForeignProviderAuthorities() {
        assertFalse(SessionLaunchValidator.isOwnProviderAuthority("com.android.externalstorage.documents", "cl.gakuto.kizuna"))
        assertFalse(SessionLaunchValidator.isOwnProviderAuthority("cl.gakuto.kizunaevil.files", "cl.gakuto.kizuna"))
        assertFalse(SessionLaunchValidator.isOwnProviderAuthority(null, "cl.gakuto.kizuna"))
    }
}
