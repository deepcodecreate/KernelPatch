package su.kernelpatch.deepcode.ui.log

import android.system.Os
import androidx.lifecycle.viewModelScope
import su.kernelpatch.deepcode.arch.AsyncLoadViewModel
import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.R
import su.kernelpatch.deepcode.core.ktx.timeFormatStandard
import su.kernelpatch.deepcode.core.ktx.toTime
import su.kernelpatch.deepcode.core.model.su.SuLog
import su.kernelpatch.deepcode.core.repository.LogRepository
import su.kernelpatch.deepcode.core.su.SuEvents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream

class LogViewModel(
    private val repo: LogRepository
) : AsyncLoadViewModel() {

    init {
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        viewModelScope.launch {
            SuEvents.logUpdated.debounce(500).collect { reload() }
        }
    }

    data class UiState(
        val loading: Boolean = true,
        val kernelpatchLog: String = "",
        val kernelpatchLogEntries: List<KernelPatchLogEntry> = emptyList(),
        val suLogs: List<SuLog> = emptyList(),
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var kernelpatchLogRaw = ""

    override suspend fun doLoadWork() {
        withContext(Dispatchers.Default) {
            val raw = repo.fetchKernelPatchLogs()
            val suLogs = if (Info.env.isActive) repo.fetchSuLogs() else emptyList()
            val unchanged = !_uiState.value.loading && raw == kernelpatchLogRaw
            val entries = if (unchanged) _uiState.value.kernelpatchLogEntries
            else KernelPatchLogParser.parse(raw)
            kernelpatchLogRaw = raw
            _uiState.update { state ->
                val sameSu = state.suLogs.size == suLogs.size &&
                    state.suLogs.firstOrNull()?.id == suLogs.firstOrNull()?.id
                state.copy(
                    loading = false,
                    kernelpatchLog = if (unchanged) state.kernelpatchLog else raw,
                    kernelpatchLogEntries = entries,
                    suLogs = if (sameSu) state.suLogs else suLogs,
                )
            }
        }
    }

    fun saveKernelPatchLog() {
        val filename = "kernelpatch_log_%s.log".format(
            System.currentTimeMillis().toTime(timeFormatStandard))
        saveLogFile(filename) { file ->
            file.write("---Detected Device Info---\n\n")
            file.write("isAB=${Info.isAB}\n")
            file.write("isSAR=${Info.isSAR}\n")
            file.write("ramdisk=${Info.ramdisk}\n")
            val uname = Os.uname()
            file.write("kernel=${uname.sysname} ${uname.machine} ${uname.release} ${uname.version}\n")

            file.write("\n\n---System Properties---\n\n")
            ProcessBuilder("getprop").start()
                .inputStream.reader().use { it.copyTo(file) }

            file.write("\n\n---Environment Variables---\n\n")
            System.getenv().forEach { (key, value) -> file.write("${key}=${value}\n") }

            file.write("\n\n---System MountInfo---\n\n")
            FileInputStream("/proc/self/mountinfo").reader().use { it.copyTo(file) }

            file.write("\n---Kernel Patch Logs---\n")
            file.write("${Info.env.versionString} (${Info.env.versionCode})\n\n")
            if (Info.env.isActive) file.write(kernelpatchLogRaw)

            file.write("\n---Manager Logs---\n")
            file.write("${BuildConfig.APP_VERSION_NAME} (${BuildConfig.APP_VERSION_CODE})\n\n")
            ProcessBuilder("logcat", "-d").start()
                .inputStream.reader().use { it.copyTo(file) }
        }
    }

    fun clearKernelPatchLog() = repo.clearKernelPatchLogs {
        showToast(R.string.logs_cleared)
        startLoading()
    }

    fun clearLog() = viewModelScope.launch {
        repo.clearLogs()
        showToast(R.string.logs_cleared)
        startLoading()
    }
}
