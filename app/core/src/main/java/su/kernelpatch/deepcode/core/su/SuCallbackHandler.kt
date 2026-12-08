package su.kernelpatch.deepcode.core.su

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.R
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.ktx.getLabel
import su.kernelpatch.deepcode.core.ktx.getPackageInfo
import su.kernelpatch.deepcode.core.ktx.toast
import su.kernelpatch.deepcode.core.model.su.SuPolicy
import su.kernelpatch.deepcode.core.model.su.createSuLog
import su.kernelpatch.deepcode.view.Notifications
import kotlinx.coroutines.runBlocking
import timber.log.Timber

object SuCallbackHandler {

    const val LOG = "log"
    const val NOTIFY = "notify"

    fun run(context: Context, action: String?, data: Bundle?) {
        data ?: return

        if (BuildConfig.DEBUG) {
            Timber.d(action)
            data.let { bundle ->
                bundle.keySet().forEach {
                    Timber.d("[%s]=[%s]", it, bundle[it])
                }
            }
        }

        when (action) {
            LOG -> handleLogging(context, data)
            NOTIFY -> {
                if (data.getBoolean("log", false)) {
                    handleLogging(context, data)
                } else if (data.getBoolean("notify", true)) {
                    handleNotify(context, data)
                }
            }
        }
    }

    private fun Bundle.getIntComp(key: String, defaultValue: Int): Int {
        val value = get(key) ?: return defaultValue
        return when (value) {
            is Int -> value
            is Long -> value.toInt()
            else -> defaultValue
        }
    }

    private fun handleLogging(context: Context, data: Bundle) {
        val fromUid = data.getIntComp("from.uid", -1)
        val notify = data.getBoolean("notify", true)
        val policy = data.getIntComp("policy", SuPolicy.ALLOW)
        val toUid = data.getIntComp("to.uid", -1)
        val pid = data.getIntComp("pid", -1)
        val command = data.getString("command", "")
        val legacyCmd = data.getBoolean("legacy_cmd", false)
        val target = data.getIntComp("target", -1)
        val seContext = data.getString("context", "")
        val gids = data.getString("gids", "")

        val pm = context.packageManager

        val log = runCatching {
            pm.getPackageInfo(fromUid, pid)?.applicationInfo?.let {
                pm.createSuLog(it, toUid, pid, command, policy, target, seContext, gids)
            }
        }.getOrNull() ?: createSuLog(fromUid, toUid, pid, command, policy, target, seContext, gids)

        if (notify)
            notify(context, log.action >= SuPolicy.ALLOW, log.appName, legacyCmd)

        runBlocking { ServiceLocator.logRepo.insert(log) }
        SuEvents.notifyLogUpdated()
    }

    private fun handleNotify(context: Context, data: Bundle) {
        val uid = data.getIntComp("from.uid", -1)
        val pid = data.getIntComp("pid", -1)
        val policy = data.getIntComp("policy", SuPolicy.ALLOW)

        val pm = context.packageManager

        val appName = runCatching {
            pm.getPackageInfo(uid, pid)?.applicationInfo?.getLabel(pm)
        }.getOrNull() ?: "[UID] $uid"

        notify(context, policy >= SuPolicy.ALLOW, appName, false)
    }

    private fun notify(
        context: Context, granted: Boolean,
        appName: String, legacyCmd: Boolean
    ) {
        val resId = if (granted) R.string.su_allow_toast else R.string.su_deny_toast
        var str = context.getString(resId, appName)
        if (legacyCmd) {
            str += "\n${context.getString(R.string.su_legacy_cmd)}"
        }
        when (Config.suNotification) {
            Config.Value.NOTIFICATION_TOAST -> {
                context.toast(str, Toast.LENGTH_SHORT)
            }
            Config.Value.NOTIFICATION_STATUS_BAR -> {
                Notifications.suNotification(granted, str)
            }
        }
    }
}
