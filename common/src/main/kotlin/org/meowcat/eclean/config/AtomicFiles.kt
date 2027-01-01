package org.meowcat.eclean.config

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

object AtomicFiles {
    fun write(path: Path, text: String) {
        Files.createDirectories(path.toAbsolutePath().parent)
        val temp = Files.createTempFile(path.toAbsolutePath().parent, ".eclean-", ".tmp")
        try {
            Files.writeString(temp, text, Charsets.UTF_8)
            try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
            catch (_: AtomicMoveNotSupportedException) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING) }
        } finally { Files.deleteIfExists(temp) }
    }

    /** Publication state must not fall back to a non-atomic replacement. */
    fun writeDurably(path: Path, bytes: ByteArray) {
        val target = path.toAbsolutePath()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".eclean-sync-", ".tmp")
        try {
            FileChannel.open(temporary, StandardOpenOption.WRITE).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            flushDirectory(target.parent)
        } finally {
            // An already committed replacement cannot become a rejected transaction during cleanup.
            runCatching { Files.deleteIfExists(temporary) }
        }
    }

    fun flushDirectory(directory: Path) {
        // Some providers, notably Windows, do not expose directory descriptors as FileChannel.
        runCatching { FileChannel.open(directory, StandardOpenOption.READ).use { it.force(true) } }
    }
}
