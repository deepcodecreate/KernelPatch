package su.kernelpatch.deepcode.terminal

import su.kernelpatch.deepcode.core.AppContext
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File

private val busyboxPath: String by lazy {
    Shell.cmd("readlink /proc/self/exe").exec().out.firstOrNull()
        ?: "/data/adb/magisk/busybox"
}

private val terminalScope = CoroutineScope(Dispatchers.Main.immediate)

fun TerminalEmulator.appendOnMain(bytes: ByteArray, len: Int) {
    terminalScope.launch {
        append(bytes, len)
        onScreenUpdate?.invoke()
    }
}

fun TerminalEmulator.appendLineOnMain(line: String) {
    terminalScope.launch {
        val clear = if (inPlaceNewlines > 0) {
            "\r\u001b[${inPlaceNewlines}A\u001b[J"
        } else {
            "\r\u001b[2K"
        }
        val text = if (line.startsWith('\r')) {
            val content = line.substring(1)
            inPlaceNewlines = content.count { it == '\n' }
            "$clear${content.replace("\n", "\r\n")}"
        } else {
            inPlaceNewlines = 0
            "$clear$line\r\n"
        }
        val bytes = text.toByteArray(Charsets.UTF_8)
        append(bytes, bytes.size)
        onScreenUpdate?.invoke()
    }
}

fun String.shellQuoted() = "'" + replace("'", "'\\''") + "'"

fun runSuCommand(emulator: TerminalEmulator, columns: Int, rows: Int, command: String): Boolean {
    val exitFile = File.createTempFile("exit", null, AppContext.cacheDir)
    return try {
        val shellCmd = "export TERM=xterm-256color; " +
            "stty cols $columns rows $rows 2>/dev/null; " +
            "($command); echo \$? > ${exitFile.path.shellQuoted()}"
        val wrappedCmd = "ASH_STANDALONE=1 $busyboxPath sh -c ${shellCmd.shellQuoted()}"

        val process = ProcessBuilder(
            "su", "-c",
            "$busyboxPath script -q -c ${wrappedCmd.shellQuoted()} /dev/null"
        ).redirectErrorStream(true).start()

        process.outputStream.close()

        val buffer = ByteArray(4096)
        process.inputStream.use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n == -1) break
                emulator.appendOnMain(buffer.copyOf(n), n)
            }
        }

        process.waitFor()
        exitFile.readText().trim() == "0"
    } catch (e: Exception) {
        Timber.e(e, "runSuCommand failed")
        emulator.appendLineOnMain("! Error: ${e.message}")
        false
    } finally {
        exitFile.delete()
    }
}
