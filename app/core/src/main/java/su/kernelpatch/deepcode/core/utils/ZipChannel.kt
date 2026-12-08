package su.kernelpatch.deepcode.core.utils

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.archivers.zip.ZipMethod
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

class ZipChannel(private val source: DataChannel) : Closeable {

    private val zip = ZipFile.builder()
        .setSeekableByteChannel(source.slice(0, source.size()))
        .setIgnoreLocalFileHeader(true)
        .get()

    val entries: List<ZipArchiveEntry> by lazy {
        zip.entries.toList().filter { !it.isDirectory }
    }

    fun getEntry(name: String): ZipArchiveEntry? = zip.getEntry(name)

    fun find(predicate: (ZipArchiveEntry) -> Boolean) = entries.find(predicate)

    @Throws(IOException::class)
    fun open(entry: ZipArchiveEntry): DataChannel {
        if (entry.method != ZipMethod.STORED.code) {
            throw IOException("${entry.name} is compressed, expected STORED method")
        }
        if (entry.size <= 0) {
            throw IOException("Empty entry: ${entry.name}")
        }
        return source.slice(dataOffset(entry), entry.size)
    }

    @Throws(IOException::class)
    fun openStream(
        entry: ZipArchiveEntry,
        rawWrapper: (InputStream) -> InputStream = { it }
    ): InputStream {
        return when (entry.method) {
            ZipMethod.STORED.code -> rawWrapper(source.stream(dataOffset(entry), entry.size))
            ZipMethod.DEFLATED.code -> {
                val raw = rawWrapper(source.stream(dataOffset(entry), entry.compressedSize))
                InflaterInputStream(raw, Inflater(true), BUFFER_SIZE)
            }
            else -> throw IOException("Unsupported compression method ${entry.method}: ${entry.name}")
        }
    }

    private fun dataOffset(entry: ZipArchiveEntry): Long {
        zip.getRawInputStream(entry).close()
        return entry.dataOffset
    }

    override fun close() = zip.close()

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
    }
}
