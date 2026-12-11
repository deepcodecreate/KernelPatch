package su.kernelpatch.deepcode.ui.deny

import android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.data.kernelpatchdb.PolicyDao
import su.kernelpatch.deepcode.core.model.su.SuPolicy

object DenyListDefaults {

    private val exemptPackages = setOf("io.github.a13e300.ksuwebui")

    fun isExempt(packageName: String): Boolean =
        packageName == AppContext.packageName || packageName in exemptPackages

    suspend fun grantedPackages(): Set<String> = runCatching {
        val pm = AppContext.packageManager
        PolicyDao().fetchAll()
            .filter { it.policy >= SuPolicy.ALLOW }
            .flatMap { policy ->
                pm.getPackagesForUid(PolicyDao.denormalizeUid(policy.uid))?.toList().orEmpty()
            }
            .toSet()
    }.getOrDefault(emptySet())

    suspend fun syncExemptions() {
        if (!Info.isRooted || !Info.env.isActive) return
        withContext(Dispatchers.IO) {
            val protectedPackages = grantedPackages() + exemptPackages
            val listed = Shell.cmd("magisk --denylist ls").exec().out
                .map { CmdlineListItem(it).packageName }
                .toSet()
            val cmds = protectedPackages
                .filter { it in listed }
                .map { "magisk --denylist rm $it" }
            if (cmds.isNotEmpty()) {
                Shell.cmd(*cmds.toTypedArray()).exec()
            }
        }
    }

    suspend fun applyOnce() {
        if (Config.denyListDefaultsApplied) return
        if (!Info.isRooted || !Info.env.isActive) return

        val ok = withContext(Dispatchers.IO) {
            val enable = Shell.cmd("magisk --denylist enable").exec()
            if (!enable.isSuccess) return@withContext false

            val pm = AppContext.packageManager
            val existing = Shell.cmd("magisk --denylist ls").exec().out.map { CmdlineListItem(it) }
            val protectedPackages = grantedPackages()
            val cmds = ArrayList<String>()
            for (info in pm.getInstalledApplications(MATCH_UNINSTALLED_PACKAGES)) {
                if (isExempt(info.packageName) || info.packageName in protectedPackages) continue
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
