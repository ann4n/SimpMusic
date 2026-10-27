// Fork only: Remove vocals. NowPlayingBottomSheet (ModalBottomSheet.kt) calls this with one line.
package com.maxrave.simpmusic.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.maxrave.domain.data.player.InstrumentalRegistry
import com.maxrave.domain.data.player.InstrumentalState
import com.maxrave.domain.data.player.InstrumentalStep
import com.maxrave.domain.repository.InstrumentalRepository
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.seed
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.instrumental_downloading
import simpmusic.composeapp.generated.resources.instrumental_failed
import simpmusic.composeapp.generated.resources.instrumental_queued
import simpmusic.composeapp.generated.resources.instrumental_saving
import simpmusic.composeapp.generated.resources.instrumental_separating
import simpmusic.composeapp.generated.resources.instrumental_uploading
import simpmusic.composeapp.generated.resources.play_with_vocals
import simpmusic.composeapp.generated.resources.remove_vocals

/**
 * Remove vocals / play with vocals for [videoId], showing the vocal remover's progress while it
 * works. Only in the sheet for the song playing now ([isNowPlaying]): the instrumental replaces that
 * song's source in the player.
 */
@Composable
fun InstrumentalActionButton(
    videoId: String,
    isNowPlaying: Boolean,
    instrumentalRepository: InstrumentalRepository = koinInject(),
) {
    if (!isNowPlaying || videoId.isEmpty()) return
    val states by InstrumentalRegistry.states.collectAsState()
    val state = states[videoId]
    val label =
        when (state) {
            null -> stringResource(Res.string.remove_vocals)
            is InstrumentalState.On -> stringResource(Res.string.play_with_vocals)
            is InstrumentalState.Failed -> stringResource(Res.string.instrumental_failed, state.message)
            is InstrumentalState.Working ->
                stringResource(
                    when (state.step) {
                        InstrumentalStep.DOWNLOADING -> Res.string.instrumental_downloading
                        InstrumentalStep.UPLOADING -> Res.string.instrumental_uploading
                        InstrumentalStep.QUEUED -> Res.string.instrumental_queued
                        InstrumentalStep.SEPARATING -> Res.string.instrumental_separating
                        InstrumentalStep.SAVING -> Res.string.instrumental_saving
                    },
                )
        }
    val highlight = if (state is InstrumentalState.On || state is InstrumentalState.Working) seed else null
    ActionButton(
        icon = SimpIcons.GraphicEq,
        text = null,
        textString = label,
        textColor = highlight,
        iconColor = highlight ?: Color.Unspecified,
    ) {
        instrumentalRepository.toggle(videoId)
    }
}
