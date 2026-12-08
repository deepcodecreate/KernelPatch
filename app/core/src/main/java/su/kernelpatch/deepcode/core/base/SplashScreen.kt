package su.kernelpatch.deepcode.core.base

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.JobService
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.utils.RootUtils
import su.kernelpatch.deepcode.view.Notifications
import su.kernelpatch.deepcode.view.Shortcuts
import com.topjohnwu.superuser.Shell

interface SplashScreenHost : IActivityExtension {
    val splashController: SplashController<*>

    fun onCreateUi(savedInstanceState: Bundle?)
}

class SplashController<T>(private val activity: T)
    where T: ComponentActivity, T: SplashScreenHost {

    companion object {
        private var splashShown = false
    }

    private var shouldCreateUiOnResume = false

    fun preOnCreate() {}

    fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = activity.installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !splashShown }

        if (splashShown) {
            doCreateUi(savedInstanceState)
        } else {
            Shell.getShell(Shell.EXECUTOR) {
                activity.initializeApp()
                activity.runOnUiThread {
                    splashShown = true
                    if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        doCreateUi(savedInstanceState)
                    } else {
                        shouldCreateUiOnResume = true
                    }
                }
            }
        }
    }

    fun onResume() {
        if (shouldCreateUiOnResume) {
            doCreateUi(null)
        }
    }

    private fun doCreateUi(savedInstanceState: Bundle?) {
        shouldCreateUiOnResume = false
        activity.onCreateUi(savedInstanceState)
    }

    private fun T.initializeApp() {
        Config.init()

        Notifications.setup()
        JobService.schedule(this)
        Shortcuts.setupDynamic(this)

        ServiceLocator.networkService

        RootUtils.Connection.await()
    }
}
