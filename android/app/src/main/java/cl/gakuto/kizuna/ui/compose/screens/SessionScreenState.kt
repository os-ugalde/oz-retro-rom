package cl.gakuto.kizuna.ui.compose.screens

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Everything the launch screen shows, as Compose state.
 *
 * SessionActivity used to write to XML views (`binding.statusText.text = …`). Each holder keeps the
 * same property names (`text`, `visibility`, `isEnabled`, `progress`, `isIndeterminate`) so the
 * download, preparation and launch logic did not have to change; only the drawing moved to
 * [OzSessionScreen]. `visibility` keeps the [View] constants for the same reason.
 */
class SessionText(text: String = "", visibility: Int = View.VISIBLE) {
    var text: CharSequence by mutableStateOf(text)
    var visibility: Int by mutableIntStateOf(visibility)
    val isShown: Boolean get() = visibility == View.VISIBLE && text.isNotBlank()
}

class SessionButton(text: String, visibility: Int = View.GONE) {
    var text: CharSequence by mutableStateOf(text)
    var visibility: Int by mutableIntStateOf(visibility)
    var isEnabled: Boolean by mutableStateOf(true)
    val isShown: Boolean get() = visibility == View.VISIBLE
}

class SessionProgress {
    var progress: Int by mutableIntStateOf(0)
    var isIndeterminate: Boolean by mutableStateOf(false)
}

class SessionBlock(visibility: Int = View.VISIBLE) {
    var visibility: Int by mutableIntStateOf(visibility)
    val isShown: Boolean get() = visibility == View.VISIBLE
}

/** One dialog action; [onClick] runs after the dialog closes. */
data class SessionDialogAction(val label: String, val onClick: (() -> Unit)?)

data class SessionDialogSpec(
    val title: String,
    val message: String,
    val items: List<SessionDialogAction> = emptyList(),
    val positive: SessionDialogAction? = null,
    val negative: SessionDialogAction? = null,
    val neutral: SessionDialogAction? = null,
)

class SessionScreenState {
    val sessionTitle = SessionText()
    val platformBadge = SessionText()
    val sourceText = SessionText()
    val statusText = SessionText()
    val helperText = SessionText()
    val fileInfoText = SessionText()
    val progressPercentText = SessionText("0%")
    val elapsedText = SessionText()
    val downloadedText = SessionText()
    val speedText = SessionText()
    val etaText = SessionText()
    val peersText = SessionText()
    val stallWarningText = SessionText(visibility = View.GONE)
    val progressBar = SessionProgress()

    val retryButton = SessionButton("Reintentar")
    val pickRomButton = SessionButton("Elegir ROM")
    val deletePartialButton = SessionButton("Borrar parcial")
    val pauseDownloadButton = SessionButton("Pausar descarga", View.VISIBLE)
    val cancelButton = SessionButton("Cancelar", View.VISIBLE)

    val sessionIdentityColumn = SessionBlock()
    val downloadProgressContainer = SessionBlock()
    val preparationCompose = SessionBlock(View.GONE)

    /** Cover candidates in priority order (custom art first), as ArtworkResolver returns them. */
    var artworkCandidates: List<String> by mutableStateOf(emptyList())
    var systemId: String by mutableStateOf("")

    var dialog: SessionDialogSpec? by mutableStateOf(null)
}

/**
 * Drop-in for the `AlertDialog.Builder` calls SessionActivity used, drawn by [OzSessionScreen]
 * instead of the grey Android box. Same titles, texts, buttons and callbacks.
 */
class SessionDialogBuilder(private val state: SessionScreenState) {
    private var title = ""
    private var message = ""
    private var items: List<SessionDialogAction> = emptyList()
    private var positive: SessionDialogAction? = null
    private var negative: SessionDialogAction? = null
    private var neutral: SessionDialogAction? = null

    fun setTitle(value: String) = apply { title = value }
    fun setMessage(value: String) = apply { message = value }

    fun setItems(labels: Array<String>, onPick: (Any?, Int) -> Unit) = apply {
        items = labels.mapIndexed { index, label -> SessionDialogAction(label) { onPick(null, index) } }
    }

    fun setPositiveButton(label: String, onClick: ((Any?, Int) -> Unit)?) = apply { positive = action(label, onClick) }
    fun setNegativeButton(label: String, onClick: ((Any?, Int) -> Unit)?) = apply { negative = action(label, onClick) }
    fun setNeutralButton(label: String, onClick: ((Any?, Int) -> Unit)?) = apply { neutral = action(label, onClick) }

    fun show() {
        state.dialog = SessionDialogSpec(title, message, items, positive, negative, neutral)
    }

    private fun action(label: String, onClick: ((Any?, Int) -> Unit)?) =
        SessionDialogAction(label, onClick?.let { { it(null, 0) } })
}
