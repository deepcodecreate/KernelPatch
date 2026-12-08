package su.kernelpatch.deepcode.ui.module

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import su.kernelpatch.deepcode.arch.BaseViewModel
import su.kernelpatch.deepcode.core.ktx.timeFormatStandard
import su.kernelpatch.deepcode.core.ktx.toTime
import su.kernelpatch.deepcode.terminal.TerminalEmulator
import su.kernelpatch.deepcode.terminal.runSuCommand
import su.kernelpatch.deepcode.terminal.shellQuoted
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ActionViewModel(private val savedState: SavedStateHandle) : BaseViewModel() {

    enum class State {
        RUNNING, SUCCESS, FAILED
    }

    val isInterrupted = savedState.get<Boolean>(KEY_STARTED) == true

    private val _actionState = MutableStateFlow(State.RUNNING)
    val actionState: StateFlow<State> = _actionState.asStateFlow()

    var actionDir: String = ""
    var actionName: String = ""

    val emulator = TerminalEmulator(
        columns = 256,
        rows = 40,
        cellWidthPixels = 0,
        cellHeightPixels = 0,
        transcriptRows = null,
    )

    private val terminalReady = CompletableDeferred<Unit>()

    fun onTerminalResized() {
        terminalReady.complete(Unit)
    }

    fun startRunAction() {
        savedState[KEY_STARTED] = true
        viewModelScope.launch {
            terminalReady.await()
            val columns = emulator.mColumns
            val rows = emulator.mRows
            val success = withContext(Dispatchers.IO) {
                runSuCommand(
                    emulator, columns, rows,
                    "cd ${"/data/adb/modules/$actionDir".shellQuoted()} && sh ./action.sh"
                )
            }

            _actionState.value = if (success) State.SUCCESS else State.FAILED
        }
    }

    fun saveLog() {
        val name = "%s_action_log_%s.log".format(
            actionName,
            System.currentTimeMillis().toTime(timeFormatStandard)
        )
        saveLogFile(name) { it.write(emulator.screen.transcriptText) }
    }

    companion object {
        private const val KEY_STARTED = "started"
    }
}
