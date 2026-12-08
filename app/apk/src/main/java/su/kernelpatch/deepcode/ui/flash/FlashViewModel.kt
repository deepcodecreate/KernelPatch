package su.kernelpatch.deepcode.ui.flash

import android.net.Uri
import androidx.core.net.toFile
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import su.kernelpatch.deepcode.arch.BaseViewModel
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.ktx.reboot
import su.kernelpatch.deepcode.core.ktx.synchronized
import su.kernelpatch.deepcode.core.ktx.timeFormatStandard
import su.kernelpatch.deepcode.core.ktx.toTime
import su.kernelpatch.deepcode.core.ktx.writeTo
import su.kernelpatch.deepcode.core.tasks.KernelPatchInstaller
import su.kernelpatch.deepcode.core.utils.MediaStoreUtils.displayName
import su.kernelpatch.deepcode.core.utils.MediaStoreUtils.inputStream
import su.kernelpatch.deepcode.terminal.TerminalEmulator
import su.kernelpatch.deepcode.terminal.appendLineOnMain
import su.kernelpatch.deepcode.terminal.runSuCommand
import su.kernelpatch.deepcode.terminal.shellQuoted
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

class FlashViewModel(private val savedState: SavedStateHandle) : BaseViewModel() {

    enum class State {
        FLASHING, SUCCESS, FAILED
    }

    val isInterrupted = savedState.get<Boolean>(KEY_STARTED) == true

    private val _flashState = MutableStateFlow(State.FLASHING)
    val flashState: StateFlow<State> = _flashState.asStateFlow()

    private val _showReboot = MutableStateFlow(Info.isRooted)
    val showReboot: StateFlow<Boolean> = _showReboot.asStateFlow()

    var flashAction: String = ""
    var flashUri: Uri? = null
    var usbDevice: String? = null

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

    private val logItems = mutableListOf<String>().synchronized()
    private val outItems = object : CallbackList<String>() {
        override fun onAddElement(e: String?) {
            e ?: return
            emulator.appendLineOnMain(e)
            if (!e.startsWith('\r')) {
                logItems.add(e)
            }
        }
    }

    fun startFlashing() {
        savedState[KEY_STARTED] = true
        val action = flashAction
        val uri = flashUri
        val usb = usbDevice

        viewModelScope.launch {
            when (action) {
                Const.Value.FLASH_ZIP -> {
                    uri ?: return@launch
                    flashZip(emulator, uri)
                }
                Const.Value.UNINSTALL -> {
                    _showReboot.value = false
                    onResult(withContext(Dispatchers.IO) {
                        KernelPatchInstaller.Uninstall(outItems, logItems).exec()
                    })
                }
                Const.Value.FLASH_KERNELPATCH -> {
                    onResult(withContext(Dispatchers.IO) {
                        if (Info.isEmulator)
                            KernelPatchInstaller.Emulator(outItems, logItems).exec()
                        else
                            KernelPatchInstaller.Direct(outItems, logItems).exec()
                    })
                }
                Const.Value.FLASH_INACTIVE_SLOT -> {
                    _showReboot.value = false
                    onResult(withContext(Dispatchers.IO) {
                        KernelPatchInstaller.SecondSlot(outItems, logItems).exec()
                    })
                }
                Const.Value.PATCH_FILE -> {
                    uri ?: return@launch
                    _showReboot.value = false
                    onResult(withContext(Dispatchers.IO) {
                        KernelPatchInstaller.Patch(uri, usb, outItems, logItems).exec()
                    })
                }
            }
        }
    }

    private fun onResult(success: Boolean) {
        _flashState.value = if (success) State.SUCCESS else State.FAILED
    }

    private suspend fun flashZip(emu: TerminalEmulator, uri: Uri) {
        val installDir = File(AppContext.cacheDir, "flash")
        val result = withContext(Dispatchers.IO) {
            try {
                installDir.deleteRecursively()
                installDir.mkdirs()

                val zipFile = if (uri.scheme == "file") {
                    uri.toFile()
                } else {
                    File(installDir, "install.zip").also {
                        try {
                            uri.inputStream().writeTo(it)
                        } catch (e: IOException) {
                            val msg = if (e is FileNotFoundException) "Invalid Uri" else "Cannot copy to cache"
                            return@withContext msg to null
                        }
                    }
                }

                val binary = File(installDir, "update-binary")
                AppContext.assets.open("module_installer.sh").use { it.writeTo(binary) }

                val name = uri.displayName
                null to Triple(installDir, zipFile, name)
            } catch (e: IOException) {
                Timber.e(e)
                "Unable to extract files" to null
            }
        }

        val (error, prepResult) = result
        if (prepResult == null) {
            emu.appendLineOnMain("! ${error ?: "Installation failed"}")
            _flashState.value = State.FAILED
            return
        }

        val (dir, zipFile, displayName) = prepResult

        terminalReady.await()
        val columns = emu.mColumns
        val rows = emu.mRows
        emu.appendLineOnMain("- Installing ${displayName.filterNot { it.isISOControl() }}")
        val success = withContext(Dispatchers.IO) {
            runSuCommand(
                emu, columns, rows,
                "sh ${File(dir, "update-binary").path.shellQuoted()} dummy 1 " +
                "${zipFile.absolutePath.shellQuoted()}; " +
                "EXIT=\$?; " +
                "if [ \$EXIT -ne 0 ]; then echo '! Installation failed'; fi; " +
                "exit \$EXIT"
            )
        }

        Shell.cmd("cd /", "rm -rf $dir ${Const.TMPDIR}").submit()
        _flashState.value = if (success) State.SUCCESS else State.FAILED
    }

    fun saveLog() {
        val name = "kernelpatch_install_log_%s.log".format(
            System.currentTimeMillis().toTime(timeFormatStandard)
        )
        saveLogFile(name) { writer ->
            if (flashAction == Const.Value.FLASH_ZIP) {
                writer.write(emulator.screen.transcriptText)
            } else {
                synchronized(logItems) {
                    logItems.forEach {
                        writer.write(it)
                        writer.write("\n")
                    }
                }
            }
        }
    }

    fun restartPressed() = reboot()

    companion object {
        private const val KEY_STARTED = "started"
    }
}
