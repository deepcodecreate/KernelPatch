package su.kernelpatch.deepcode.ui.home

import android.app.ActivityManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.system.Os
import android.system.OsConstants
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.topjohnwu.superuser.Shell
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.ktx.getProperty
import java.io.File
import java.util.Date
import java.util.Locale
import su.kernelpatch.deepcode.core.R as CoreR

@Immutable
class InfoRow(@StringRes val label: Int, val value: String)

@Immutable
class InfoSection(@StringRes val title: Int, val rows: List<InfoRow>)

@Immutable
class Meter(
    @StringRes val label: Int,
    val fraction: Float,
    val primary: String,
    val secondary: String,
)

@Immutable
class LiveStats(
    val meters: List<Meter> = emptyList(),
    val uptime: String = "",
    val selinux: String = "",
    val kernel: String = "",
)

object HomeInfoCollector {

    private fun str(id: Int) = AppContext.getString(id)
    private fun yesNo(v: Boolean) = str(if (v) CoreR.string.yes else CoreR.string.no)
    private fun onOff(v: Boolean) = str(if (v) CoreR.string.enabled else CoreR.string.disabled)
    private fun String?.orUnknown() = if (isNullOrBlank()) str(CoreR.string.home_selinux_unknown) else this
    private fun prop(key: String) = runCatching { getProperty(key, "") }.getOrDefault("")
    private fun readFile(path: String) = runCatching { File(path).readText().trim() }.getOrNull()

    fun collect(managerVersion: String): List<InfoSection> = buildList {
        add(rootSection())
        add(kernelSection())
        add(securitySection())
        add(androidSection())
        add(deviceSection())
        batterySection()?.let { add(it) }
        add(managerSection(managerVersion))
    }

    fun live(): LiveStats {
        val ctx = AppContext
        val meters = ArrayList<Meter>()

        runCatching {
            val mi = ActivityManager.MemoryInfo()
            ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
            val used = mi.totalMem - mi.availMem
            meters += Meter(
                CoreR.string.meter_ram,
                (used.toFloat() / mi.totalMem).coerceIn(0f, 1f),
                "${Formatter.formatFileSize(ctx, used)} / ${Formatter.formatFileSize(ctx, mi.totalMem)}",
                "${(used * 100 / mi.totalMem)}%",
            )
        }

        runCatching {
            val swap = readMeminfo()
            val total = swap["SwapTotal"] ?: 0L
            if (total > 0) {
                val used = total - (swap["SwapFree"] ?: 0L)
                meters += Meter(
                    CoreR.string.meter_swap,
                    (used.toFloat() / total).coerceIn(0f, 1f),
                    "${Formatter.formatFileSize(ctx, used)} / ${Formatter.formatFileSize(ctx, total)}",
                    "${(used * 100 / total)}%",
                )
            }
        }

        runCatching {
            val st = StatFs(Environment.getDataDirectory().path)
            val total = st.blockCountLong * st.blockSizeLong
            val free = st.availableBlocksLong * st.blockSizeLong
            val used = total - free
            meters += Meter(
                CoreR.string.meter_storage,
                (used.toFloat() / total).coerceIn(0f, 1f),
                "${Formatter.formatFileSize(ctx, used)} / ${Formatter.formatFileSize(ctx, total)}",
                str(CoreR.string.meter_free_fmt).format(Formatter.formatFileSize(ctx, free)),
            )
        }

        battery()?.let { b ->
            meters += Meter(
                CoreR.string.meter_battery,
                (b.level / 100f).coerceIn(0f, 1f),
                "${b.level}%",
                "${batteryStatusText(b.status)} · ${"%.1f".format(Locale.US, b.tempC)}°C",
            )
        }

        return LiveStats(
            meters = meters,
            uptime = uptime(),
            selinux = selinux(),
            kernel = runCatching { Os.uname().release }.getOrDefault(""),
        )
    }

    private fun rootSection(): InfoSection {
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.info_root_access, yesNo(Info.isRooted))
        if (Info.env.isActive) {
            rows += InfoRow(
                CoreR.string.info_provider,
                if (Info.isExternalMagisk) "Magisk (external)" else "KernelPatch"
            )
            rows += InfoRow(
                CoreR.string.info_daemon,
                "${Info.prettyVersion(Info.env.versionString)} (${Info.env.versionCode})" + if (Info.env.isDebug) " (D)" else ""
            )
        }
        rows += InfoRow(CoreR.string.zygisk, onOff(Info.isZygiskEnabled))
        rows += InfoRow(CoreR.string.denylist, onOff(Config.denyList))
        rows += InfoRow(CoreR.string.ramdisk, yesNo(Info.ramdisk))
        rows += InfoRow(CoreR.string.info_sar, yesNo(Info.isSAR))
        rows += InfoRow(CoreR.string.info_ab, yesNo(Info.isAB))
        if (Info.isAB && Info.slot.isNotBlank()) rows += InfoRow(CoreR.string.info_slot, Info.slot)
        rows += InfoRow(CoreR.string.info_vendor_boot, yesNo(Info.isVendorBoot))
        rows += InfoRow(
            CoreR.string.info_encryption,
            if (Info.isFDE) "Block (FDE)" else "File-based / none"
        )
        rows += InfoRow(CoreR.string.info_vbmeta, yesNo(Info.patchBootVbmeta))
        rows += InfoRow(CoreR.string.info_keep_verity, yesNo(Config.keepVerity))
        rows += InfoRow(CoreR.string.info_keep_enc, yesNo(Config.keepEnc))
        return InfoSection(CoreR.string.home_sec_root, rows)
    }

    private fun kernelSection(): InfoSection {
        val uname = runCatching { Os.uname() }.getOrNull()
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.info_kernel_name, uname?.sysname.orUnknown())
        rows += InfoRow(CoreR.string.info_kernel_release, uname?.release.orUnknown())
        rows += InfoRow(CoreR.string.info_kernel_version, uname?.version.orUnknown())

        val release = uname?.release.orEmpty()
        rows += InfoRow(CoreR.string.info_kernel_gki, gkiLabel(release) ?: str(CoreR.string.no))

        procVersionCompiler()?.let { rows += InfoRow(CoreR.string.info_kernel_compiler, it) }

        rows += InfoRow(CoreR.string.info_arch, uname?.machine.orUnknown())
        rows += InfoRow(
            CoreR.string.info_userspace,
            if (Process.is64Bit()) "64-bit" else "32-bit"
        )
        runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrNull()?.let {
            rows += InfoRow(CoreR.string.info_kernel_pagesize, "${it / 1024} KB")
        }
        rows += InfoRow(CoreR.string.info_cpu_cores, Runtime.getRuntime().availableProcessors().toString())
        cpuMaxFreq()?.let { rows += InfoRow(CoreR.string.info_cpu_freq, it) }
        rows += InfoRow(CoreR.string.home_info_selinux, selinux())
        rows += InfoRow(CoreR.string.info_uptime, uptime())
        rows += InfoRow(CoreR.string.info_deep_sleep, deepSleep())
        return InfoSection(CoreR.string.home_sec_kernel, rows)
    }

    private fun securitySection(): InfoSection {
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.home_info_selinux, selinux())

        val vbState = prop("ro.boot.verifiedbootstate")
        if (vbState.isNotBlank()) rows += InfoRow(CoreR.string.info_verified_boot, vbState.replaceFirstChar { it.uppercase() })

        val locked = prop("ro.boot.vbmeta.device_state").ifBlank {
            when (prop("ro.boot.flash.locked")) {
                "1" -> "locked"
                "0" -> "unlocked"
                else -> ""
            }
        }
        rows += InfoRow(
            CoreR.string.info_bootloader_lock,
            when (locked.lowercase()) {
                "locked" -> str(CoreR.string.val_locked)
                "unlocked" -> str(CoreR.string.val_unlocked)
                else -> str(CoreR.string.home_selinux_unknown)
            }
        )

        val verity = prop("ro.boot.veritymode")
        if (verity.isNotBlank()) rows += InfoRow(CoreR.string.info_verity, verity)

        val crypto = prop("ro.crypto.state")
        if (crypto.isNotBlank()) {
            val type = prop("ro.crypto.type")
            rows += InfoRow(
                CoreR.string.info_crypto_state,
                crypto.replaceFirstChar { it.uppercase() } + if (type.isNotBlank()) " ($type)" else ""
            )
        }

        rows += InfoRow(CoreR.string.info_treble, yesNo(prop("ro.treble.enabled") == "true"))
        rows += InfoRow(CoreR.string.info_dynamic_parts, yesNo(prop("ro.boot.dynamic_partitions") == "true"))
        rows += InfoRow(CoreR.string.info_virtual_ab, yesNo(prop("ro.virtual_ab.enabled") == "true"))
        rows += InfoRow(CoreR.string.info_debuggable, yesNo(prop("ro.debuggable") == "1"))
        runCatching {
            Settings.Global.getInt(AppContext.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrNull()?.let { rows += InfoRow(CoreR.string.info_adb, onOff(it)) }
        rows += InfoRow(CoreR.string.zygisk, onOff(Info.isZygiskEnabled))
        rows += InfoRow(CoreR.string.denylist, onOff(Config.denyList))
        return InfoSection(CoreR.string.home_sec_security, rows)
    }

    private fun androidSection(): InfoSection {
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.info_android_version, Build.VERSION.RELEASE)
        if (Build.VERSION.CODENAME != "REL") {
            rows += InfoRow(CoreR.string.info_android_codename, Build.VERSION.CODENAME)
        }
        rows += InfoRow(CoreR.string.info_sdk, Build.VERSION.SDK_INT.toString())
        rows += InfoRow(CoreR.string.info_patch, Build.VERSION.SECURITY_PATCH.orUnknown())
        rows += InfoRow(CoreR.string.info_build_id, Build.DISPLAY)
        rows += InfoRow(CoreR.string.info_incremental, Build.VERSION.INCREMENTAL)
        rows += InfoRow(CoreR.string.info_build_type, "${Build.TYPE} / ${Build.TAGS}")
        rows += InfoRow(
            CoreR.string.info_build_time,
            runCatching { DateFormat.format("yyyy-MM-dd HH:mm", Date(Build.TIME)).toString() }.getOrDefault("")
        )
        rows += InfoRow(CoreR.string.info_build_user, "${Build.USER}@${Build.HOST}")
        rows += InfoRow(CoreR.string.info_bootloader, Build.BOOTLOADER)
        runCatching { Build.getRadioVersion() }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
            rows += InfoRow(CoreR.string.info_radio, it)
        }
        rows += InfoRow(CoreR.string.home_info_fingerprint, Build.FINGERPRINT)
        return InfoSection(CoreR.string.home_sec_android, rows)
    }

    private fun deviceSection(): InfoSection {
        val ctx = AppContext
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.info_manufacturer, Build.MANUFACTURER)
        rows += InfoRow(CoreR.string.info_brand, Build.BRAND)
        rows += InfoRow(CoreR.string.info_model, Build.MODEL)
        rows += InfoRow(CoreR.string.info_codename, Build.DEVICE)
        rows += InfoRow(CoreR.string.info_product, Build.PRODUCT)
        rows += InfoRow(CoreR.string.info_board, Build.BOARD)
        rows += InfoRow(CoreR.string.info_hardware, Build.HARDWARE)
        if (Build.VERSION.SDK_INT >= 31) {
            val soc = "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()
            if (soc.isNotBlank() && !soc.contains("unknown", true)) {
                rows += InfoRow(CoreR.string.info_soc, soc)
            }
        }
        cpuName()?.let { rows += InfoRow(CoreR.string.info_cpu, it) }
        rows += InfoRow(CoreR.string.info_abis, Build.SUPPORTED_ABIS.joinToString(", "))
        runCatching {
            val m = ctx.resources.displayMetrics
            rows += InfoRow(
                CoreR.string.info_display,
                "${m.widthPixels}×${m.heightPixels} · ${m.densityDpi} dpi"
            )
        }
        runCatching {
            val mi = ActivityManager.MemoryInfo()
            ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
            rows += InfoRow(CoreR.string.info_ram, Formatter.formatFileSize(ctx, mi.totalMem))
        }
        runCatching {
            val swap = readMeminfo()["SwapTotal"] ?: 0L
            if (swap > 0) rows += InfoRow(CoreR.string.info_swap, Formatter.formatFileSize(ctx, swap))
        }
        runCatching {
            val st = StatFs(Environment.getDataDirectory().path)
            val total = st.blockCountLong * st.blockSizeLong
            val free = st.availableBlocksLong * st.blockSizeLong
            rows += InfoRow(
                CoreR.string.info_storage,
                "${Formatter.formatFileSize(ctx, total - free)} / ${Formatter.formatFileSize(ctx, total)}"
            )
        }
        return InfoSection(CoreR.string.home_sec_device, rows)
    }

    private class BatteryInfo(
        val level: Int,
        val status: Int,
        val health: Int,
        val plugged: Int,
        val tempC: Float,
        val voltageMv: Int,
        val technology: String,
    )

    private fun battery(): BatteryInfo? = runCatching {
        val i: Intent = AppContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return null
        BatteryInfo(
            level = level * 100 / scale,
            status = i.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
            health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
            plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
            technology = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty(),
        )
    }.getOrNull()

    private fun batteryStatusText(status: Int) = str(
        when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> CoreR.string.val_charging
            BatteryManager.BATTERY_STATUS_DISCHARGING -> CoreR.string.val_discharging
            BatteryManager.BATTERY_STATUS_FULL -> CoreR.string.val_full
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> CoreR.string.val_not_charging
            else -> CoreR.string.home_selinux_unknown
        }
    )

    private fun batterySection(): InfoSection? {
        val b = battery() ?: return null
        val health = str(
            when (b.health) {
                BatteryManager.BATTERY_HEALTH_GOOD -> CoreR.string.val_good
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> CoreR.string.val_overheat
                BatteryManager.BATTERY_HEALTH_COLD -> CoreR.string.val_cold
                BatteryManager.BATTERY_HEALTH_DEAD -> CoreR.string.val_dead
                else -> CoreR.string.home_selinux_unknown
            }
        )
        val power = when {
            b.plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> "AC"
            b.plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> "USB"
            b.plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> "Wireless"
            else -> str(CoreR.string.val_none)
        }
        val rows = ArrayList<InfoRow>()
        rows += InfoRow(CoreR.string.meter_battery, "${b.level}%")
        rows += InfoRow(CoreR.string.info_batt_status, batteryStatusText(b.status))
        rows += InfoRow(CoreR.string.info_batt_health, health)
        rows += InfoRow(CoreR.string.info_batt_power, power)
        rows += InfoRow(CoreR.string.info_batt_temp, "${"%.1f".format(Locale.US, b.tempC)} °C")
        if (b.voltageMv > 0) rows += InfoRow(CoreR.string.info_batt_voltage, "${b.voltageMv} mV")
        if (b.technology.isNotBlank()) rows += InfoRow(CoreR.string.info_batt_tech, b.technology)
        return InfoSection(CoreR.string.home_sec_battery, rows)
    }

    private fun managerSection(version: String) = InfoSection(
        CoreR.string.home_sec_manager,
        listOf(
            InfoRow(CoreR.string.home_info_manager, version),
            InfoRow(CoreR.string.home_package, BuildConfig.APP_PACKAGE_NAME),
        )
    )

    private val gkiRegex = Regex("""^(\d+\.\d+)\.\d+-(android\d+)-""")

    private fun gkiLabel(release: String): String? =
        gkiRegex.find(release)?.let { "${str(CoreR.string.yes)} (${it.groupValues[2]}-${it.groupValues[1]})" }

    private val compilerRegex = Regex("""(clang|gcc|GCC) version [^\s)]+""")

    private fun procVersionCompiler(): String? =
        readFile("/proc/version")?.let { compilerRegex.find(it)?.value }

    private fun cpuName(): String? {
        val text = readFile("/proc/cpuinfo") ?: return null
        return text.lineSequence()
            .map { it.split(":", limit = 2) }
            .firstOrNull { it.size == 2 && (it[0].trim() == "Hardware" || it[0].trim() == "model name") }
            ?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun cpuMaxFreq(): String? {
        val cores = Runtime.getRuntime().availableProcessors()
        var max = 0L
        for (i in 0 until cores) {
            val v = readFile("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")?.toLongOrNull()
                ?: readFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_max_freq")?.toLongOrNull()
                ?: continue
            if (v > max) max = v
        }
        return if (max > 0) "%.2f GHz".format(Locale.US, max / 1_000_000.0) else null
    }

    private fun readMeminfo(): Map<String, Long> {
        val map = HashMap<String, Long>()
        File("/proc/meminfo").forEachLine { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size == 2) {
                val kb = parts[1].trim().substringBefore(' ').toLongOrNull()
                if (kb != null) map[parts[0].trim()] = kb * 1024
            }
        }
        return map
    }

    private fun selinux(): String {
        val raw = runCatching { File("/sys/fs/selinux/enforce").readText().trim() }.getOrNull()
        val enforcing = when {
            raw == "1" -> true
            raw == "0" -> false
            Info.isRooted -> Shell.cmd("getenforce").exec().out.firstOrNull()?.trim()?.let {
                when (it.lowercase()) {
                    "enforcing" -> true
                    "permissive" -> false
                    else -> null
                }
            }
            else -> null
        }
        return str(
            when (enforcing) {
                true -> CoreR.string.home_selinux_enforcing
                false -> CoreR.string.home_selinux_permissive
                null -> CoreR.string.home_selinux_unknown
            }
        )
    }

    private fun formatDuration(totalSeconds: Long): String {
        val d = totalSeconds / 86400
        val h = totalSeconds % 86400 / 3600
        val m = totalSeconds % 3600 / 60
        return buildString {
            if (d > 0) append("${d}d ")
            append("${h}h ${m}m")
        }
    }

    private fun uptime() = formatDuration(SystemClock.elapsedRealtime() / 1000)

    private fun deepSleep(): String {
        val total = SystemClock.elapsedRealtime().coerceAtLeast(1)
        val awake = SystemClock.uptimeMillis()
        val sleepPct = ((total - awake) * 100 / total).coerceIn(0, 100)
        return "$sleepPct%"
    }
}
