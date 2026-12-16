package cl.gakuto.kizuna

import android.view.InputDevice
import androidx.paging.LoadState
import cl.gakuto.kizuna.ui.compose.components.BackNavigationAction
import cl.gakuto.kizuna.ui.compose.components.SearchInputBackPolicy
import cl.gakuto.kizuna.ui.compose.screens.LibraryContentState
import cl.gakuto.kizuna.ui.compose.screens.isGamepadOrJoystickSource
import cl.gakuto.kizuna.ui.compose.screens.resolveLibraryContentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Sprint8UxMandoUnslopTest {

    @Test
    fun `first B dismisses IME or search focus and second B navigates back`() {
        assertEquals(
            BackNavigationAction.DISMISS_IME_AND_CLEAR_FOCUS,
            SearchInputBackPolicy.decide(isFieldFocused = true, isImeVisible = false),
        )
        assertEquals(
            BackNavigationAction.DISMISS_IME_AND_CLEAR_FOCUS,
            SearchInputBackPolicy.decide(isFieldFocused = false, isImeVisible = true),
        )
        assertEquals(
            BackNavigationAction.DISMISS_IME_AND_CLEAR_FOCUS,
            SearchInputBackPolicy.decide(isFieldFocused = true, isImeVisible = true),
        )
        assertEquals(
            BackNavigationAction.NAVIGATE_BACK,
            SearchInputBackPolicy.decide(isFieldFocused = false, isImeVisible = false),
        )
    }

    @Test
    fun `resolveLibraryContentState distinguishes Loading and Error from Empty`() {
        assertEquals(
            LibraryContentState.LOADING,
            resolveLibraryContentState(LoadState.Loading, itemCount = 0),
        )
        assertEquals(
            LibraryContentState.ERROR,
            resolveLibraryContentState(LoadState.Error(IllegalStateException("DB error")), itemCount = 0),
        )
        assertEquals(
            LibraryContentState.EMPTY,
            resolveLibraryContentState(LoadState.NotLoading(endOfPaginationReached = true), itemCount = 0),
        )
        assertEquals(
            LibraryContentState.CONTENT,
            resolveLibraryContentState(LoadState.Loading, itemCount = 5),
        )
    }

    @Test
    fun `isGamepadOrJoystickSource detects physical controllers and ignores virtual or keyboard devices`() {
        assertTrue(isGamepadOrJoystickSource(InputDevice.SOURCE_GAMEPAD, isVirtual = false))
        assertTrue(isGamepadOrJoystickSource(InputDevice.SOURCE_JOYSTICK, isVirtual = false))
        assertTrue(isGamepadOrJoystickSource(InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_DPAD, isVirtual = false))

        assertFalse(isGamepadOrJoystickSource(InputDevice.SOURCE_GAMEPAD, isVirtual = true))
        assertFalse(isGamepadOrJoystickSource(InputDevice.SOURCE_KEYBOARD, isVirtual = false))
        assertFalse(isGamepadOrJoystickSource(InputDevice.SOURCE_TOUCHSCREEN, isVirtual = false))
    }

    @Test
    fun `GameDetailScreen gates ROM deletion behind AlertDialog and OzSortIconButton exposes semantics`() {
        val detailSrc = File("src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt")
            .takeIf { it.exists() }
            ?: File("android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt")
        val detailText = detailSrc.readText()
        assertTrue("Expected AlertDialog confirmation for ROM deletion", detailText.contains("showDeleteConfirmDialog"))
        assertTrue("Expected AlertDialog title", detailText.contains("¿Borrar ROM local?"))
        assertFalse(
            "Direct unconfirmed onDeleteLocal must not call deleteDownloadedRom directly",
            detailText.contains("onDeleteLocal = { viewModel.deleteDownloadedRom(currentGame.id) }"),
        )

        val libSrc = File("src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzLibraryScreen.kt")
            .takeIf { it.exists() }
            ?: File("android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzLibraryScreen.kt")
        val libText = libSrc.readText()
        assertTrue("OzSortIconButton must have contentDescription", libText.contains("Ordenar biblioteca"))
        assertTrue("OzSortIconButton must track focus state", libText.contains("onFocusChanged { focused = it.isFocused }"))
    }
}
