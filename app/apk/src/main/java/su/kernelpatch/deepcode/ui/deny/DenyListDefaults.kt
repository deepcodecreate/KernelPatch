package su.kernelpatch.deepcode.ui.deny

import android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info

object DenyListDefaults {

    suspend fun applyOnce() {
        if (Config.denyListDefaultsApplied) return
        if (!Info.isRooted || !Info.env.isActive) return

        val ok = withContext(Dispatchers.IO) {
            val enable = Shell.cmd("magisk --denylist enable").exec()
            if (!enable.isSuccess) return@withContext false

            val pm = AppContext.packageManager
            val existing = Shell.cmd("magisk --denylist ls").exec().out.map { CmdlineListItem(it) }
            val cmds = ArrayList<String>()
            for (info in pm.getInstalledApplications(MATCH_UNINSTALLED_PACKAGES)) {
                if (info.packageName == AppContext.packageName) continue
                val app = AppProcessInfo(info, pm, existing)
                if (app.isSystemApp || !app.isApp) continue
                for (proc in app.processes) {
                    if (!proc.isEnabled) {
                        cmds += "magisk --denylist add ${proc.packageName} '${proc.name}'"
                    }
                }
            }
            cmds.chunked(200).forEach { Shell.cmd(*it.toTypedArray()).exec() }
            true
        }

        if (ok) {
            Config.denyList = true
            Config.denyListDefaultsApplied = true
        }
    }
}
