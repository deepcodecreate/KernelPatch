package su.kernelpatch.deepcode.arch

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.R
import su.kernelpatch.deepcode.core.ktx.toast
import su.kernelpatch.deepcode.core.utils.MediaStoreUtils
import su.kernelpatch.deepcode.core.utils.MediaStoreUtils.outputStream
import su.kernelpatch.deepcode.ui.navigation.Route
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.Writer

abstract class BaseViewModel : ViewModel() {

    private val _navEvents = Channel<Route>(Channel.BUFFERED)
    val navEvents: Flow<Route> = _navEvents.receiveAsFlow()

    fun showToast(@StringRes resId: Int) {
        AppContext.toast(resId, Toast.LENGTH_SHORT)
    }

    fun showToast(msg: String) {
        AppContext.toast(msg, Toast.LENGTH_SHORT)
    }

    fun navigateTo(route: Route) {
        _navEvents.trySend(route)
    }

    protected fun saveLogFile(name: String, write: (Writer) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = MediaStoreUtils.getFile(name.replace('/', '_'))
                file.uri.outputStream().bufferedWriter().use(write)
                showToast(file.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e)
                showToast(R.string.log_save_failed)
            }
        }
    }
}
