package su.kernelpatch.deepcode.core.tasks

import su.kernelpatch.deepcode.core.utils.DataChannel
import su.kernelpatch.deepcode.core.utils.ZipChannel
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipMethod
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer

class PatchFileClassifier @Throws(IOException::class) constructor(
    input: DataChannel
) : Closeable {

    enum class Type {
        RawFile,
        BootZip,
        PayloadBin,
        RecoveryGpt,
        Tar,
    }

    private val zips = mutableListOf<ZipChannel>()
    private val entryNames = mutableListOf<String>()

    private var channel = input
    private var entry: ZipArchiveEntry? = null

    val type: Type

    init {
        try {
            type = classify()
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    val size: Long get() = entry?.size ?: channel.size()

    val rawSize: Long get() = entry?.let {
        if (it.method == ZipMethod.DEFLATED.code) it.compressedSize else it.size
    } ?: channel.size()

    val entryPath: String? get() = if (entryNames.isEmpty()) null else entryNames.joinToString("/")

    @Throws(IOException::class)
    fun openChannel(): DataChannel {
        val entry = entry ?: return channel.slice(0, channel.size())
        return zips.last().open(entry)
    }

    @Throws(IOException::class)
    fun openStream(rawWrapper: (InputStream) -> InputStream = { it }): InputStream {
        val entry = entry ?: return rawWrapper(channel.stream())
        return zips.last().openStream(entry, rawWrapper)
    }

    override fun close() {
        zips.forEach { runCatching { it.close() } }
        zips.clear()
    }

    private fun classify(): Type {
        repeat(MAX_ZIP_DEPTH + 1) {
            val head = ByteArray(HEAD_SIZE)
            if (channel.read(ByteBuffer.wrap(head), 0) != head.size) {
                throw IOException("Invalid input file")
            }

            when {
                head.matches(257, TAR_MAGIC) -> return Type.Tar
                RecoveryGptProcessor.isGpt(head.copyOfRange(512, 1024)) -> return Type.RecoveryGpt
                head.matches(0, PAYLOAD_MAGIC) -> return Type.PayloadBin
                !head.matches(0, ZIP_MAGIC) -> return Type.RawFile
            }

            val zip = ZipChannel(channel)
            zips.add(zip)

            zip.getEntry("payload.bin")?.let { return found(it, Type.PayloadBin) }
            findBootImage(zip)?.let { return found(it, Type.BootZip) }

            val imageZip = zip.find {
                val name = it.name.substringAfterLast('/')
                name.startsWith("image-") && name.endsWith(".zip")
            }
            if (imageZip != null) {
                entryNames.add(imageZip.name)
                channel = zip.open(imageZip)
                return@repeat
            }

            zip.find { it.name.endsWith("recovery_image.bin") }?.let {
                return found(it, Type.RecoveryGpt)
            }

            throw IOException("No supported files found in zip")
        }
        throw IOException("Too many nested zip archives")
    }

    private fun found(entry: ZipArchiveEntry, type: Type): Type {
        this.entry = entry
        entryNames.add(entry.name)
        return type
    }

    private fun findBootImage(zip: ZipChannel): ZipArchiveEntry? =
        zip.find { it.name.substringAfterLast('/') == "init_boot.img" }
            ?: zip.find { it.name.substringAfterLast('/') == "boot.img" }

    private fun ByteArray.matches(offset: Int, magic: ByteArray): Boolean {
        if (offset + magic.size > size) return false
        return magic.indices.all { this[offset + it] == magic[it] }
    }

    companion object {
        private const val HEAD_SIZE = 1024
        private const val MAX_ZIP_DEPTH = 3
        private val TAR_MAGIC = "ustar".toByteArray()
        private val PAYLOAD_MAGIC = "CrAU".toByteArray()
        private val ZIP_MAGIC = "PK\u0003\u0004".toByteArray()
    }
}
