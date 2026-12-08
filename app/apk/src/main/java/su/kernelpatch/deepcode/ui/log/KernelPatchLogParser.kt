package su.kernelpatch.deepcode.ui.log

data class KernelPatchLogEntry(
    val timestamp: String = "",
    val pid: Int = 0,
    val tid: Int = 0,
    val level: Char = 'I',
    val message: String = "",
    val isParsed: Boolean = false,
)

object KernelPatchLogParser {

    private val logRegex = Regex(
        """(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEF])\s+(?::\s*)?(.*)"""
    )

    private const val MAX_RAW_CHARS = 400_000
    private const val MAX_ENTRIES = 2_000

    private fun looksLikeLogLine(line: String) =
        line.length > 20 && line[2] == '-' && line[5] == ' ' && line[8] == ':'

    fun parse(fullRaw: String): List<KernelPatchLogEntry> {
        if (fullRaw.isBlank()) return emptyList()
        val raw = if (fullRaw.length > MAX_RAW_CHARS) {
            val cut = fullRaw.length - MAX_RAW_CHARS
            val nl = fullRaw.indexOf('\n', cut)
            fullRaw.substring(if (nl in 0 until fullRaw.length - 1) nl + 1 else cut)
        } else fullRaw

        val result = ArrayList<KernelPatchLogEntry>()
        var current: KernelPatchLogEntry? = null
        val extra = StringBuilder()

        fun flush() {
            val c = current ?: return
            result.add(if (extra.isEmpty()) c else c.copy(message = c.message + extra))
            extra.setLength(0)
            current = null
        }

        raw.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val match = if (looksLikeLogLine(line)) logRegex.find(line) else null
            if (match != null) {
                flush()
                current = KernelPatchLogEntry(
                    timestamp = match.groupValues[1],
                    pid = match.groupValues[2].toIntOrNull() ?: 0,
                    tid = match.groupValues[3].toIntOrNull() ?: 0,
                    level = match.groupValues[4].firstOrNull() ?: 'I',
                    message = match.groupValues[5],
                    isParsed = true,
                )
            } else if (current != null) {
                extra.append('\n').append(line.trimEnd())
            } else {
                result.add(KernelPatchLogEntry(message = line.trimEnd()))
            }
        }
        flush()
        return if (result.size > MAX_ENTRIES) result.subList(result.size - MAX_ENTRIES, result.size).toList()
        else result
    }
}
