package app.paper.launcher.platform

import android.content.Context
import app.paper.launcher.core.FavoritesStorage
import app.paper.launcher.core.StorageRead
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class FileFavoriteStorage(context: Context) : FavoritesStorage {
    private val directory = File(context.filesDir, "paper")
    private val primary = File(directory, "favorites.v1")
    private val backup = File(directory, "favorites.v1.bak")

    override fun readPrimary(): StorageRead = readStorageFile(primary)

    override fun readBackup(): StorageRead = readStorageFile(backup)

    override fun write(text: String) {
        directory.mkdirs()
        writeAtomic(primary, text)
        writeAtomic(backup, text)
    }

    private fun readStorageFile(file: File): StorageRead = readStorage(file)

    private fun writeAtomic(file: File, text: String) {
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

    companion object {
        const val MAX_SAVED_FILE_BYTES = 64 * 1024

        fun readStorage(file: File, maxBytes: Int = MAX_SAVED_FILE_BYTES): StorageRead = try {
            when {
                !file.exists() -> StorageRead.Missing
                !file.isFile || maxBytes < 0 || file.length() > maxBytes -> StorageRead.Unreadable
                else -> {
                    val text = readCapped(file, maxBytes)
                    if (text == null) StorageRead.Unreadable else StorageRead.Content(text)
                }
            }
        } catch (_: Throwable) {
            StorageRead.Unreadable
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
