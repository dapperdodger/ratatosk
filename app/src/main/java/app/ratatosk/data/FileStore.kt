package app.ratatosk.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.UUID

/** Keeps guide files. New ones are built in staging and moved into place whole, so a half-saved guide never shows up. */
class FileStore(private val root: File) {
    private val staging = File(root, "staging")

    /** A new empty folder to build something in. */
    fun stage(): File = Files.createDirectories(File(staging, UUID.randomUUID().toString()).toPath()).toFile()

    /** Moves a staged folder to [target]. Only call this for a target that nothing in the database uses. */
    fun commit(staged: File, target: String) {
        val to = File(root, target)
        remove(target)
        Files.createDirectories(to.parentFile!!.toPath())
        Files.move(staged.toPath(), to.toPath(), ATOMIC_MOVE)
    }

    fun file(folder: String, name: String) = File(File(root, folder), name)

    fun remove(folder: String) {
        if (!File(root, folder).deleteRecursively()) throw IOException("Couldn't delete $folder")
    }

    /** Clears staging, and folders that aren't in [knownFolders], such as "guides/3". */
    fun cleanUp(knownFolders: Set<String>) {
        staging.deleteRecursively()
        File(root, "guides").list().orEmpty().map { "guides/$it" }.filter { it !in knownFolders }
            .forEach { File(root, it).deleteRecursively() }
    }
}
