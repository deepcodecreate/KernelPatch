package su.kernelpatch.deepcode.core.tasks

import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.ktx.copyAll
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.nio.ExtendedFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.lz4.FramedLZ4CompressorInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

class TarProcessor(
    private val workingDir: ExtendedFile,
    output: OutputStream,
    private val console: MutableList<String>,
    private val logs: MutableList<String>,
) : WholeFilePatcher {
    class NoBootException : IOException()

    private val tarOut = TarArchiveOutputStream(output).apply {
        setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_STAR)
        setLongFileMode(TarArchiveOutputStream.LONGFILE_GNU)
    }

    private lateinit var target: BootItem

    @Throws(IOException::class)
    override suspend fun start(input: InputStream): ExtendedFile {
        val tarIn = TarArchiveInputStream(input.buffered(1024 * 1024))
        return tarIn.use { processEntries(tarIn) }
    }

    @Throws(IOException::class)
    private suspend fun processEntries(tarIn: TarArchiveInputStream): ExtendedFile {
        console.add("- Processing tar file")
        var entry: TarArchiveEntry? = tarIn.nextEntry

        fun decompressedStream(): InputStream {
            val stream = if (tarIn.currentEntry.name.endsWith(".lz4"))
                FramedLZ4CompressorInputStream(tarIn, true) else tarIn
            return NoAvailableStream(stream)
        }

        var boot: BootItem? = null
        var initBoot: BootItem? = null
        var recovery: BootItem? = null

        while (entry != null) {
            val bootItem: BootItem?
            if (entry.name.startsWith("boot.img")) {
                bootItem = BootItem(entry)
                boot = bootItem
            } else if (entry.name.startsWith("init_boot.img")) {
                bootItem = BootItem(entry)
                initBoot = bootItem
            } else if (Config.recovery && entry.name.contains("recovery.img")) {
                bootItem = BootItem(entry)
                recovery = bootItem
            } else {
                bootItem = null
            }

            if (bootItem != null) {
                console.add("-- Extracting: ${bootItem.name}")
                bootItem.file.newOutputStream().use {
                    decompressedStream().copyAll(it, 1024 * 1024)
                }
            } else if (entry.name.contains("vbmeta.img")) {
                val rawData = decompressedStream().readBytes()
                val name = entry.name.replace(".lz4", "")

                if (rawData.size >= 256) {
                    Info.patchBootVbmeta = false
                    console.add("-- Patching  : $name")

                    ByteBuffer.wrap(rawData).putInt(120, 3)
                } else {
                    console.add("-- Copying   : $name")
                }

                val vbmeta = entry
                entry = tarIn.nextEntry

                vbmeta.name = name
                vbmeta.size = rawData.size.toLong()

                tarOut.putArchiveEntry(vbmeta)
                tarOut.write(rawData)
                tarOut.closeArchiveEntry()
                continue
            } else if (entry.name.contains("userdata.img")) {
                console.add("-- Skipping  : ${entry.name}")
            } else {
                console.add("-- Copying   : ${entry.name}")
                tarOut.putArchiveEntry(entry)
                tarIn.copyAll(tarOut)
                tarOut.closeArchiveEntry()
            }
            entry = tarIn.nextEntry ?: break
        }

        target = when {
            recovery != null -> {
                if (boot != null) {
                    Shell.cmd(
                        "cd $workingDir",
                        "chmod -R 755 .",
                        "./magiskboot unpack boot.img",
                        "./magiskboot repack boot.img",
                        "cat new-boot.img > boot.img",
                        "./magiskboot cleanup",
                        "rm -f new-boot.img",
                        "cd /"
                    ).to(console, logs).exec()
                    boot.write()
                }
                recovery
            }
            initBoot != null -> {
                boot?.write()
                initBoot
            }
            boot != null -> boot
            else -> throw NoBootException()
        }
        return target.file
    }

    @Throws(IOException::class)
    override suspend fun finish(patched: ExtendedFile) {
        target.write(patched)
        tarOut.finish()
    }

    private class NoAvailableStream(s: InputStream) : FilterInputStream(s) {
        override fun available() = 0
    }

    private inner class BootItem(private val entry: TarArchiveEntry) {
        val name = entry.name.replace(".lz4", "")
        val file: ExtendedFile = workingDir.getChildFile(name)

        suspend fun write(image: ExtendedFile = file) {
            entry.name = name
            entry.size = image.length()
            image.newInputStream().use {
                console.add("-- Writing   : $name")
                tarOut.putArchiveEntry(entry)
                it.copyAll(tarOut)
                tarOut.closeArchiveEntry()
            }
        }
    }
}
