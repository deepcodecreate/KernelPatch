package su.kernelpatch.deepcode.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.utils.RequestAuthentication

class BiometricAuth internal constructor(
    private val launch: (force: Boolean, action: () -> Unit) -> Unit
) : ((() -> Unit) -> Unit) {
    override fun invoke(action: () -> Unit) {
        launch(false, action)
    }

    operator fun invoke(force: Boolean, action: () -> Unit) {
        launch(force, action)
    }
}

@Composable
fun rememberBiometricAuth(): BiometricAuth {
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(RequestAuthentication()) { success ->
        if (success) {
            pendingAction?.invoke()
        }
        pendingAction = null
    }
    return remember(launcher) {
        BiometricAuth { force, action ->
            if ((force || Config.suAuth) && Info.isDeviceSecure) {
                pendingAction = action
                launcher.launch(Unit)
            } else {
                action()
            }
        }
    }
}
