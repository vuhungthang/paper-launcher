package app.paper.launcher.platform

import android.content.Context
import app.paper.launcher.core.FavoritesStorage
import app.paper.launcher.core.StorageRead
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

class FileFavoriteStorage(context: Context) : FavoritesStorage {
    private val directory = File(context.filesDir, "paper")
    private val primary = File(directory, "favorites.v1")
    private val backup = File(directory, "favorites.v1.bak")

    override fun readPrimary(): StorageRead = readStorageFile(primary)

    override fun readBackup(): StorageRead = readStorageFile(backup)

    override fun write(text: String): Boolean = writeFiles(primary, backup, text)

    private fun readStorageFile(file: File): StorageRead = readStorage(file)

    companion object {
        const val MAX_SAVED_FILE_BYTES = 256 * 1024

        fun writeFiles(primary: File, backup: File, text: String): Boolean {
            val primaryWritten = try {
                primary.parentFile?.mkdirs()
                writeAtomicFile(primary, text)
                true
            } catch (_: Throwable) {
                false
            }
            if (!primaryWritten) return false
            runCatching { writeAtomicFile(backup, text) }
            return true
        }

        private fun writeAtomicFile(file: File, text: String) {
            val temp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Throwable) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }

        fun readStorage(
            file: File,
            maxBytes: Int = MAX_SAVED_FILE_BYTES,
            attributes: (Path) -> BasicFileAttributes = {
                Files.readAttributes(it, BasicFileAttributes::class.java)
            },
        ): StorageRead {
            val attrs = try {
                attributes(file.toPath())
            } catch (_: NoSuchFileException) {
                return StorageRead.Missing
            } catch (_: Throwable) {
                return StorageRead.Unreadable
            }
            if (maxBytes < 0 || !attrs.isRegularFile || attrs.size() > maxBytes) {
                return StorageRead.Unreadable
            }
            return try {
                val text = readCapped(file, maxBytes)
                if (text == null) StorageRead.Unreadable else StorageRead.Content(text)
            } catch (_: Throwable) {
                StorageRead.Unreadable
            }
        }

        fun readCapped(file: File, maxBytes: Int = MAX_SAVED_FILE_BYTES): String? {
            if (maxBytes < 0 || !file.exists() || !file.isFile || file.length() > maxBytes) return null
            val bytes = ByteArray(maxBytes + 1)
            var total = 0
            file.inputStream().use { input ->
                while (total < bytes.size) {
                    val read = input.read(bytes, total, bytes.size - total)
                    if (read < 0) break
                    total += read
                }
            }
            if (total > maxBytes) return null
            return String(bytes, 0, total, Charsets.UTF_8)
        }
    }
}
