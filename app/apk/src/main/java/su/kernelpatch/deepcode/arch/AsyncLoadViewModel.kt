package su.kernelpatch.deepcode.arch

import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

abstract class AsyncLoadViewModel : BaseViewModel() {

    private var loadingJob: Job? = null
    private var lastLoadedAt = 0L

    @MainThread
    fun startLoading() {
        if (loadingJob?.isActive == true) {
            return
        }
        loadingJob = viewModelScope.launch { runLoad() }
    }

    @MainThread
    fun startLoadingIfStale(maxAgeMs: Long) {
        val fresh = lastLoadedAt != 0L && SystemClock.elapsedRealtime() - lastLoadedAt < maxAgeMs
        if (!fresh) startLoading()
    }

    @MainThread
    fun reload() {
        loadingJob?.cancel()
        loadingJob = viewModelScope.launch { runLoad() }
    }

    private suspend fun runLoad() {
        doLoadWork()
        lastLoadedAt = SystemClock.elapsedRealtime()
    }

    protected abstract suspend fun doLoadWork()
}
