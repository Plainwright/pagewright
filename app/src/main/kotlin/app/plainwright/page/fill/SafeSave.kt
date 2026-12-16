package app.plainwright.page.fill

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** Somewhere a finished PDF goes: the file being filled in, or a new copy of it. */
interface SaveTarget {
    /** Replaces everything in the target with the bytes of [from]. Throws if it can't. */
    fun write(from: File)

    /** A SHA-256 fingerprint of what the target holds now, or null if it can't be read. */
    fun digest(): ByteArray?
}

/** How saving over the original file went. */
sealed interface SaveOutcome {
    /** The file now holds the filled-in PDF, checked byte for byte. */
    data object Saved : SaveOutcome

    /** Another app changed the file after Fill & sign opened it. Nothing was written. */
    data object ChangedMeanwhile : SaveOutcome

    /** Saving failed, and the file is exactly as it was. */
    data object NotSaved : SaveOutcome

    /**
     * Saving failed half-way and the file couldn't be put back. [rescue] holds the original, byte for byte, so it can
     * be saved somewhere else.
     */
    data class NotRestored(val rescue: File) : SaveOutcome
}

/**
 * Saving that never leaves a damaged PDF behind. The finished file is made and checked first, written in one go, then
 * read back and compared. If that comparison fails, the original goes back in, and is compared again.
 */
object SafeSave {
    /**
     * Replaces the file at [target] with [result]. [original] is PageWright's copy of the file as it was when Fill & sign
     * opened it, with the fingerprint [originalDigest]. If the file can't be put back after a failed save, [original]
     * is copied to [rescue].
     */
    fun replace(target: SaveTarget, result: File, original: File, originalDigest: ByteArray, rescue: File): SaveOutcome {
        val before = target.digest() ?: return SaveOutcome.NotSaved
        if (!before.matches(originalDigest)) return SaveOutcome.ChangedMeanwhile
        val wanted = try {
            digest(result)
        } catch (_: IOException) {
            return SaveOutcome.NotSaved
        }
        if (attempt { target.write(result) } && target.digest().matches(wanted)) return SaveOutcome.Saved

        // Something went wrong. A write that failed before it started leaves the file as it was.
        if (target.digest().matches(originalDigest)) return SaveOutcome.NotSaved
        if (attempt { target.write(original) } && target.digest().matches(originalDigest)) return SaveOutcome.NotSaved

        // The file couldn't be put back: keep the original safe where PageWright can offer it.
        return try {
            rescue.parentFile?.mkdirs()
            original.copyTo(rescue, overwrite = true)
            SaveOutcome.NotRestored(rescue)
        } catch (_: IOException) {
            SaveOutcome.NotRestored(original)
        }
    }

    /** Writes [result] into a new file at [target] and checks it byte for byte. False if the copy isn't complete. */
    fun copy(target: SaveTarget, result: File): Boolean {
        val wanted = try {
            digest(result)
        } catch (_: IOException) {
            return false
        }
        return attempt { target.write(result) } && target.digest().matches(wanted)
    }

    fun digest(file: File): ByteArray = file.inputStream().use { digest(it) }

    fun digest(input: InputStream): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            sha.update(buffer, 0, read)
        }
        return sha.digest()
    }

    private inline fun attempt(write: () -> Unit): Boolean = try {
        write()
        true
    } catch (_: Exception) {
        false
    }

    private fun ByteArray?.matches(other: ByteArray): Boolean = this != null && java.security.MessageDigest.isEqual(this, other)
}
