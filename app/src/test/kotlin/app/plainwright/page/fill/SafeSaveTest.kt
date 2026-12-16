package app.plainwright.page.fill

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Saving over the original: whatever goes wrong, the file ends up either filled in or exactly as it was. */
class SafeSaveTest {
    @get:Rule val temp = TemporaryFolder()

    private val originalBytes = ByteArray(5000) { (it % 251).toByte() }
    private val resultBytes = ByteArray(3000) { (it % 13).toByte() }

    private fun file(name: String, bytes: ByteArray) = temp.newFile(name).apply { writeBytes(bytes) }

    /**
     * A file in another app, as Android hands it over. Each write can be told to fail: before anything is written,
     * half-way, or by leaving the old end of the file in place (an app that doesn't empty the file first).
     */
    private class Target(var bytes: ByteArray) : SaveTarget {
        enum class Fault { NONE, BEFORE, HALF_WAY, NOT_EMPTIED }

        val faults = ArrayDeque<Fault>()
        var readable = true
        var writes = 0

        override fun write(from: File) {
            writes++
            val new = from.readBytes()
            when (faults.removeFirstOrNull() ?: Fault.NONE) {
                Fault.NONE -> bytes = new
                Fault.BEFORE -> throw SecurityException("No permission to write")
                Fault.HALF_WAY -> {
                    bytes = new.copyOf(new.size / 2)
                    throw IOException("Disk full")
                }
                Fault.NOT_EMPTIED -> bytes = if (new.size >= bytes.size) new else new + bytes.copyOfRange(new.size, bytes.size)
            }
        }

        override fun digest(): ByteArray? = if (readable) SafeSave.digest(bytes.inputStream()) else null
    }

    private fun replace(target: Target, rescue: File = File(temp.root, "rescue/form.pdf")): SaveOutcome {
        val original = file("original.pdf", originalBytes)
        return SafeSave.replace(target, file("result.pdf", resultBytes), original, SafeSave.digest(original), rescue)
    }

    @Test fun savesAndChecksTheResult() {
        val target = Target(originalBytes)
        assertEquals(SaveOutcome.Saved, replace(target))
        assertArrayEquals(resultBytes, target.bytes)
    }

    @Test fun aFileChangedByAnotherAppIsLeftAlone() {
        val changed = originalBytes.copyOf().also { it[10] = 99 }
        val target = Target(changed)
        assertEquals(SaveOutcome.ChangedMeanwhile, replace(target))
        assertArrayEquals(changed, target.bytes)
        assertEquals(0, target.writes)
    }

    @Test fun aFileThatCantBeReadIsLeftAlone() {
        val target = Target(originalBytes).apply { readable = false }
        assertEquals(SaveOutcome.NotSaved, replace(target))
        assertEquals(0, target.writes)
    }

    @Test fun aWriteRefusedBeforeItStartsLeavesTheFileAsItWas() {
        val target = Target(originalBytes).apply { faults += Target.Fault.BEFORE }
        assertEquals(SaveOutcome.NotSaved, replace(target))
        assertArrayEquals(originalBytes, target.bytes)
    }

    @Test fun aHalfWrittenFileIsPutBack() {
        val target = Target(originalBytes).apply { faults += Target.Fault.HALF_WAY }
        assertEquals(SaveOutcome.NotSaved, replace(target))
        assertArrayEquals(originalBytes, target.bytes)
    }

    @Test fun aFileThatWasNotEmptiedFirstIsPutBack() {
        // The result is shorter than the original, so the original's end would be left behind it.
        val target = Target(originalBytes).apply { faults += Target.Fault.NOT_EMPTIED }
        assertEquals(SaveOutcome.NotSaved, replace(target))
        assertArrayEquals(originalBytes, target.bytes)
    }

    @Test fun whenTheFileCantBePutBackTheOriginalIsKeptSafe() {
        val target = Target(originalBytes).apply {
            faults += Target.Fault.HALF_WAY
            faults += Target.Fault.HALF_WAY
        }
        val rescue = File(temp.root, "rescue/form.pdf")
        val outcome = replace(target, rescue)
        assertEquals(SaveOutcome.NotRestored(rescue), outcome)
        assertArrayEquals(originalBytes, rescue.readBytes())
    }

    @Test fun aCopyIsCheckedByteForByte() {
        val result = file("result.pdf", resultBytes)
        val good = Target(ByteArray(0))
        assertTrue(SafeSave.copy(good, result))
        assertArrayEquals(resultBytes, good.bytes)

        val broken = Target(ByteArray(0)).apply { faults += Target.Fault.HALF_WAY }
        assertFalse(SafeSave.copy(broken, result))
    }
}
