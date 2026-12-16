package cl.gakuto.kizuna.ui.compose

import android.content.Context
import android.content.Intent
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.SessionActivity

/**
 * One way to press "Jugar" from anywhere in OZ.
 *
 * A game already in the vault opens straight away. A game that still has to be downloaded does not
 * open the session screen: it downloads in OZ's activity bar (the same path the game page uses) and
 * opens by itself when the download finishes. Only when no ROM folder is chosen yet does the session
 * screen open, because that step needs the folder picker.
 */
fun startPlay(context: Context, viewModel: OzViewModel, game: GameEntity) {
    val open: () -> Unit = {
        context.startActivity(
            Intent(context, SessionActivity::class.java).putExtra(SessionActivity.EXTRA_GAME_ID, game.id),
        )
    }
    if (!game.contentUri.isNullOrBlank()) {
        open()
        return
    }
    viewModel.startInlineDownload(
        game = game,
        autoLaunchWhenReady = true,
        onNeedsFolderFallback = open,
        onAutoLaunch = open,
    )
}
