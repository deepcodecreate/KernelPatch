package su.kernelpatch.deepcode.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import su.kernelpatch.deepcode.arch.AsyncLoadViewModel
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.ui.navigation.Route
import su.kernelpatch.deepcode.core.ktx.await
import su.kernelpatch.deepcode.ui.deny.DenyListDefaults
import su.kernelpatch.deepcode.core.ktx.reboot
import su.kernelpatch.deepcode.core.ktx.toast
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.model.module.LocalModule
import su.kernelpatch.deepcode.core.repository.NetworkService
import su.kernelpatch.deepcode.core.tasks.KernelPatchInstaller
import su.kernelpatch.deepcode.utils.asFlow
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import su.kernelpatch.deepcode.core.R as CoreR

class HomeViewModel(
    private val svc: NetworkService
) : AsyncLoadViewModel() {

    enum class State {
        LOADING, INVALID, OUTDATED, UP_TO_DATE
    }

    data class UiState(
        val isNoticeVisible: Boolean = Config.safetyNotice,
        val showUninstall: Boolean = false,
        val superuserCount: Int = 0,
        val moduleCount: Int = 0,
        val isExternalMagisk: Boolean = Info.isExternalMagisk,
        val infoSections: List<InfoSection> = emptyList(),
        val live: LiveStats = LiveStats(),
        val envFixCode: Int = 0,
        val showLoading: Boolean = false,
        val kernelpatchState: State = computeKernelPatchState(),
        val kernelpatchInstalledVersion: String = computeKernelPatchInstalledVersion(),
        val managerInstalledVersion: String = computeManagerInstalledVersion(),
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val kernelpatchState get() = _uiState.value.kernelpatchState
    val kernelpatchInstalledVersion get() = _uiState.value.kernelpatchInstalledVersion
    val managerInstalledVersion get() = _uiState.value.managerInstalledVersion

    companion object {
        private var checkedEnv = false

        fun computeKernelPatchState() = when {
            Info.isRooted && Info.env.isUnsupported -> State.OUTDATED
            !Info.env.isActive -> State.INVALID
            Info.isExternalMagisk -> State.UP_TO_DATE
            Info.env.versionCode < BuildConfig.APP_VERSION_CODE -> State.OUTDATED
            else -> State.UP_TO_DATE
        }

        fun computeKernelPatchInstalledVersion() = Info.env.run {
            if (isActive)
                "${Info.prettyVersion(versionString)} ($versionCode)" + if (isDebug) " (D)" else ""
            else
                ""
        }

        fun computeManagerInstalledVersion() =
            "${BuildConfig.APP_DISPLAY_VERSION} (${BuildConfig.APP_VERSION_CODE})" +
                if (BuildConfig.DEBUG) " (D)" else ""
    }

    init {
        viewModelScope.launch {
            Info.isConnected.asFlow().collect {
                startLoading()
            }
        }
    }

    override suspend fun doLoadWork() {
        _uiState.update {
            it.copy(
                kernelpatchState = computeKernelPatchState(),
                kernelpatchInstalledVersion = computeKernelPatchInstalledVersion(),
                managerInstalledVersion = computeManagerInstalledVersion(),
                isExternalMagisk = Info.isExternalMagisk,
            )
        }
        loadCounts()
        val (sections, live) = withContext(Dispatchers.Default) {
            HomeInfoCollector.collect(computeManagerInstalledVersion()) to HomeInfoCollector.live()
        }
        _uiState.update { it.copy(infoSections = sections, live = live) }
        ensureEnv()
        DenyListDefaults.applyOnce()
        DenyListDefaults.syncExemptions()
    }

    fun refreshLive() {
        viewModelScope.launch {
            val live = withContext(Dispatchers.Default) { HomeInfoCollector.live() }
            _uiState.update { it.copy(live = live) }
        }
    }

    private suspend fun loadCounts() {
        if (!Info.env.isActive) return
        val su = runCatching {
            if (Info.showSuperUser) ServiceLocator.policyDB.fetchAll().size else 0
        }.getOrDefault(0)
        val modules = runCatching {
            if (LocalModule.loaded()) LocalModule.installed().size else 0
        }.getOrDefault(0)
        _uiState.update { it.copy(superuserCount = su, moduleCount = modules) }
    }

    fun onLinkPressed(link: String) {
        val intent = Intent(Intent.ACTION_VIEW, link.toUri())
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            AppContext.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            AppContext.toast(CoreR.string.open_link_failed_toast, Toast.LENGTH_SHORT)
        }
    }

    fun navigateToLogs() {
        navigateTo(Route.Log)
    }

    fun onDeletePressed() {
        _uiState.update { it.copy(showUninstall = true) }
    }

    fun onUninstallConsumed() {
        _uiState.update { it.copy(showUninstall = false) }
    }

    fun onEnvFixConsumed() {
        _uiState.update { it.copy(envFixCode = 0) }
    }

    fun restoreImages() {
        viewModelScope.launch {
            val success = withLoading { KernelPatchInstaller.Restore().exec() }
            showToast(if (success) CoreR.string.restore_done else CoreR.string.restore_fail)
        }
    }

    fun fixEnv() {
        viewModelScope.launch {
            val success = withLoading { KernelPatchInstaller.FixEnv().exec() }
            AppContext.toast(
                if (success) CoreR.string.reboot_delay_toast else CoreR.string.setup_fail,
                Toast.LENGTH_LONG
            )
            if (success) {
                withContext(NonCancellable) {
                    delay(5000)
                    reboot()
                }
            }
        }
    }

    private suspend fun <R> withLoading(block: suspend () -> R): R {
        _uiState.update { it.copy(showLoading = true) }
        try {
            return block()
        } finally {
            _uiState.update { it.copy(showLoading = false) }
        }
    }

    fun hideNotice() {
        Config.safetyNotice = false
        _uiState.update { it.copy(isNoticeVisible = false) }
    }

    private suspend fun ensureEnv() {
        if (kernelpatchState == State.INVALID || checkedEnv || Info.isExternalMagisk) return
        val cmd = "env_check ${Info.env.versionString} ${Info.env.versionCode}"
        val code = Shell.cmd(cmd).await().code
        if (code != 0) {
            _uiState.update { it.copy(envFixCode = code) }
        }
        checkedEnv = true
    }
}
