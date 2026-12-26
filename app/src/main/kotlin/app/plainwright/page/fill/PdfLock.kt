package app.plainwright.page.fill

import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.util.UUID

/**
 * How a PDF was protected, kept in memory while it is worked on, so what is saved gets the same protection.
 *
 * @property opens the password that opens the file, or "" if it opens without one.
 * @property changes the password that allows everything, or null if the person didn't type that one.
 * @property allowed what the file lets people do who only have [opens], as the PDF format writes it.
 */
class Lock(val opens: String, val changes: String?, val allowed: Int) {
    /** Never lets a password end up in a log. */
    override fun toString() = "Lock"
}

/**
 * A password PageWright needs before it can go on.
 *
 * @property forChanges the file opens, but is protected against changes, and only its other password allows them.
 * @property wrong the password just typed didn't work.
 * @property opens the password that opens the file, if it is known by now.
 */
data class PasswordAsk(val forChanges: Boolean, val wrong: Boolean, val opens: String?) {
    override fun toString() = "PasswordAsk(forChanges=$forChanges, wrong=$wrong)"
}

/** What the tool about to open a protected file does with it, which the file must allow. */
enum class LockedUse {
    /** Change the file's pages: Fill & sign. */
    CHANGE,

    /** Change them and take them over into a new PDF: Organise pages. */
    REUSE,

    /** Only put its pages on paper. */
    PRINT,
}

sealed interface Unlocked {
    /** The file can be worked on. [lock] is null if it wasn't protected; otherwise its protection is off now. */
    data class Open(val lock: Lock?) : Unlocked
    data class NeedsPassword(val ask: PasswordAsk) : Unlocked

    /** Protected in a way that needs more than a password, such as a certificate. */
    data object Unsupported : Unlocked

    /** Not a PDF, or too damaged to change. */
    data object Unreadable : Unlocked
}

/**
 * Password-protected PDFs. PageWright takes the protection off its own private copy, with the password, works on that,
 * and puts the same protection on what it saves. A file that doesn't allow changes stays refused until its password
 * for changes is typed.
 */
object PdfLock {
    private const val KEY_BITS = 256

    private fun memory() = MemoryUsageSetting.setupMixed(32L * 1024 * 1024)

    /**
     * Gets [file], PageWright's private copy, ready to work on. If it is protected and [password] (or no password at
     * all) allows [use], the copy is replaced by one without protection. [opens] is what an earlier [PasswordAsk] found.
     */
    fun unlock(file: File, use: LockedUse, password: String? = null, opens: String? = null): Unlocked {
        val plain = File(file.path + ".plain")
        return try {
            val lock = PDDocument.load(file, password.orEmpty(), memory()).use { doc ->
                if (!doc.isEncrypted) return Unlocked.Open(null)
                val may = doc.currentAccessPermission
                val allowed = when (use) {
                    LockedUse.CHANGE -> may.canModify()
                    LockedUse.REUSE -> may.canModify() && may.canExtractContent()
                    LockedUse.PRINT -> may.canPrint()
                }
                if (!may.isOwnerPermission && !allowed) {
                    // The password (or none) opens the file, but not for changes.
                    return Unlocked.NeedsPassword(PasswordAsk(forChanges = true, wrong = password != null && opens != null, opens = opens ?: password.orEmpty()))
                }
                val rights = doc.encryption.permissions
                doc.isAllSecurityToBeRemoved = true
                doc.save(plain)
                val typed = password.orEmpty()
                when {
                    !may.isOwnerPermission -> Lock(typed, null, rights)
                    else -> Lock(opens ?: if (opensWithout(file)) "" else typed, typed, rights)
                }
            }
            if (!plain.renameTo(file)) {
                plain.copyTo(file, overwrite = true)
            }
            Unlocked.Open(lock)
        } catch (_: InvalidPasswordException) {
            Unlocked.NeedsPassword(PasswordAsk(forChanges = opens != null, wrong = password != null, opens = opens))
        } catch (_: LinkageError) {
            // Files locked with certificates need a library PageWright doesn't ship.
            Unlocked.Unsupported
        } catch (_: Exception) {
            Unlocked.Unreadable
        } catch (_: OutOfMemoryError) {
            Unlocked.Unreadable
        } finally {
            plain.delete()
        }
    }

    /** The protection for a PDF locked with [password] and nothing else: whoever has it may do everything. */
    fun withPassword(password: String) = Lock(password, password, AccessPermission.getOwnerAccessPermission().permissionBytes)

    /** True when [file] is protected at all, whether or not it opens without a password. Null when it isn't a readable PDF. */
    fun isLocked(file: File): Boolean? = try {
        PDDocument.load(file, "", memory()).use { it.isEncrypted }
    } catch (_: InvalidPasswordException) {
        true
    } catch (_: LinkageError) {
        true
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    private fun opensWithout(file: File): Boolean = try {
        PDDocument.load(file, "", memory()).close()
        true
    } catch (_: InvalidPasswordException) {
        false
    }

    /**
     * Writes [plain] to [out] protected as [lock] says, and reads it back with the password to check it opens and has
     * the same pages. False, with nothing at [out], if that fails.
     *
     * Without the password for changes, the original one can't be put back, as nobody but its owner knows it: a
     * random one takes its place, so the copy allows just what the original did.
     */
    fun protect(plain: File, out: File, lock: Lock): Boolean {
        out.delete()
        val ok = try {
            val pages = PDDocument.load(plain, memory()).use { doc ->
                val policy = StandardProtectionPolicy(lock.changes ?: UUID.randomUUID().toString(), lock.opens, AccessPermission(lock.allowed))
                policy.encryptionKeyLength = KEY_BITS
                policy.isPreferAES = true
                doc.protect(policy)
                doc.save(out)
                doc.numberOfPages
            }
            PDDocument.load(out, lock.opens, memory()).use { it.isEncrypted && it.numberOfPages == pages }
        } catch (_: Exception) {
            false
        } catch (_: LinkageError) {
            false
        } catch (_: OutOfMemoryError) {
            false
        }
        if (!ok) out.delete()
        return ok
    }
}
