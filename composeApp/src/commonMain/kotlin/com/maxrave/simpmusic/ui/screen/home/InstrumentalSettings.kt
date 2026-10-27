// Fork only: Remove vocals. SettingScreen calls this with one line, in the AI group.
package com.maxrave.simpmusic.ui.screen.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.maxrave.domain.repository.InstrumentalRepository
import com.maxrave.simpmusic.extension.bytesToMB
import com.maxrave.simpmusic.ui.component.SettingItem
import com.maxrave.simpmusic.viewModel.SettingAlertState
import com.maxrave.simpmusic.viewModel.SettingBasicAlertState
import com.maxrave.simpmusic.viewModel.SettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.cancel
import simpmusic.composeapp.generated.resources.clear
import simpmusic.composeapp.generated.resources.clear_instrumental_cache
import simpmusic.composeapp.generated.resources.configured
import simpmusic.composeapp.generated.resources.instrumental_cache
import simpmusic.composeapp.generated.resources.mvsep_api_token
import simpmusic.composeapp.generated.resources.mvsep_api_token_description
import simpmusic.composeapp.generated.resources.not_set
import simpmusic.composeapp.generated.resources.set

/**
 * The MVSEP API token and the instrumental cache. Vocal removal has its own key: it runs on MVSEP,
 * not on the AI provider above it. The dialogs go through [SettingsViewModel]'s alert state, like
 * every other setting.
 */
@Composable
fun InstrumentalSettingItems(
    viewModel: SettingsViewModel,
    instrumentalRepository: InstrumentalRepository = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val token by instrumentalRepository.token.collectAsState("")
    var cacheVersion by remember { mutableIntStateOf(0) }
    val cacheSize by produceState<Long?>(null, cacheVersion) { value = instrumentalRepository.getCacheSize() }

    fun saveToken(value: String) {
        scope.launch { instrumentalRepository.setToken(value) }
    }

    fun clearCache() {
        scope.launch {
            instrumentalRepository.clearCache()
            viewModel.makeToast(getString(Res.string.clear_instrumental_cache))
            cacheVersion++
        }
    }

    SettingItem(
        title = stringResource(Res.string.mvsep_api_token),
        subtitle = if (token.isNotEmpty()) stringResource(Res.string.configured) else stringResource(Res.string.not_set),
        onClick = {
            viewModel.setAlertData(
                SettingAlertState(
                    title = runBlocking { getString(Res.string.mvsep_api_token) },
                    textField =
                        SettingAlertState.TextFieldData(
                            label = runBlocking { getString(Res.string.mvsep_api_token) },
                            value = token,
                        ),
                    message = runBlocking { getString(Res.string.mvsep_api_token_description) },
                    confirm =
                        runBlocking { getString(Res.string.set) } to { state ->
                            saveToken(state.textField?.value ?: "")
                        },
                    dismiss = runBlocking { getString(Res.string.cancel) },
                ),
            )
        },
    )
    SettingItem(
        title = stringResource(Res.string.instrumental_cache),
        subtitle = "${cacheSize.bytesToMB()} MB",
        onClick = {
            viewModel.setBasicAlertData(
                SettingBasicAlertState(
                    title = runBlocking { getString(Res.string.clear_instrumental_cache) },
                    message = null,
                    confirm =
                        runBlocking { getString(Res.string.clear) } to {
                            clearCache()
                        },
                    dismiss = runBlocking { getString(Res.string.cancel) },
                ),
            )
        },
    )
}
