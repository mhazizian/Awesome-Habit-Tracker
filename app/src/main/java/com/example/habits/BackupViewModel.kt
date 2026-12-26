package com.example.habits

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * @param current how many habits are on the phone now
 * @param undo whether [backup] is what was on the phone before the last import
 */
class PendingImport(val backup: Backup, val current: Int, val undo: Boolean)

data class BackupState(
    /** Whether a copy is made every week. */
    val weekly: Boolean = false,
    val folderName: String = "",
    val lastCopy: LocalDate? = null,
    /** The last weekly copy could not be written, such as when the folder is gone. */
    val copyFailed: Boolean = false,
    /** When the first habit was seen on this phone. */
    val since: LocalDate? = null,
    /** There was an export, an import or a weekly copy, so the user knows about them and has a file. */
    val hasCopy: Boolean = false,
    /** The user closed the line about it. */
    val reminderClosed: Boolean = false,
    /** What an import replaced is still there. */
    val canUndoImport: Boolean = false,
    val busy: Boolean = false,
    /** Waits for the user to confirm. */
    val pending: PendingImport? = null,
    @get:StringRes val message: Int? = null,
)

/** Whether to say on the Today screen that there is no copy: after two weeks, until there is one or it was closed. */
fun BackupState.needsReminder(today: LocalDate): Boolean =
    (!weekly || copyFailed) && !hasCopy && !reminderClosed && since != null && today >= since.plusDays(14)

/** Whether something weekly is due, such as a copy. A [last] time in the future means that the clock was wrong. */
fun isWeekOver(last: LocalDate?, today: LocalDate): Boolean = last == null || today >= last.plusDays(7) || today < last

/** Export, import and the weekly copy. All files are chosen by the user, so this needs no permission. */
class BackupViewModel(private val app: HabitsApplication) : ViewModel() {
    private val preferences = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val beforeImport = File(app.filesDir, "before-import.json")
    private val copying = Mutex()
    private val current = MutableStateFlow(stored())
    val state: StateFlow<BackupState> = current.asStateFlow()

    private val folder: Uri? get() = preferences.getString(FOLDER, null)?.toUri()

    private fun stored() = BackupState(
        weekly = folder != null,
        folderName = preferences.getString(FOLDER_NAME, null).orEmpty(),
        lastCopy = preferences.getString(LAST_COPY, null)?.let(LocalDate::parse),
        copyFailed = preferences.getBoolean(FAILED, false),
        since = preferences.getString(SINCE, null)?.let(LocalDate::parse),
        hasCopy = preferences.getBoolean(HAS_COPY, false) || preferences.contains(LAST_COPY),
        reminderClosed = preferences.getBoolean(REMINDER_CLOSED, false),
        canUndoImport = beforeImport.exists(),
    )

    /** Its own id is often only a number. */
    private suspend fun nameOf(folder: Uri): String = withContext(Dispatchers.IO) {
        val document = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        app.contentResolver.query(document, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }.orEmpty()
    }

    /** Call when there are habits. */
    fun habitsSeen() {
        if (current.value.since != null) return
        preferences.edit { putString(SINCE, LocalDate.now().toString()) }
        showStored()
    }

    fun closeReminder() = remember(REMINDER_CLOSED)

    private fun remember(key: String) {
        preferences.edit { putBoolean(key, true) }
        showStored()
    }

    fun noPicker() = current.update { it.copy(message = R.string.no_file_app) }

    fun messageShown() = current.update { it.copy(message = null) }

    private suspend fun read(): Backup =
        app.database.backupDao().read().copy(settings = app.settings.state.value, homeOptions = app.homeOptions.state.value)

    private suspend fun json(): String = read().let { withContext(Dispatchers.Default) { it.toJson(LocalDate.now()) } }

    /** [failure] is shown when anything goes wrong, unless the problem has a message of its own. */
    private fun run(@StringRes failure: Int, work: suspend () -> Unit) {
        if (current.value.busy) return
        current.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Habits", "Backup failed", e)
                val newer = e is BackupException && e.newer
                current.update { it.copy(message = if (newer) R.string.import_newer else failure) }
            } finally {
                current.update { it.copy(busy = false) }
            }
        }
    }

    fun export(file: Uri) = run(R.string.export_failed) {
        write(file, json())
        remember(HAS_COPY)
        current.update { it.copy(message = R.string.exported) }
    }

    fun exportCsv(file: Uri) = run(R.string.export_failed) {
        val today = LocalDate.now()
        val data = read()
        val csv = withContext(Dispatchers.Default) {
            val state = habitsState(data.habits, data.completions, data.pastSchedules, data.skips, today, notes = data.notes, pauses = data.pauses)
            toCsv(state.histories, today)
        }
        write(file, csv)
        current.update { it.copy(message = R.string.exported) }
    }

    /** Only reads the file. [confirmImport] replaces the data. */
    fun openImport(file: Uri) = run(R.string.import_unreadable) {
        val text = withContext(Dispatchers.IO) {
            val stream = app.contentResolver.openInputStream(file) ?: throw IOException("No content")
            stream.use(::readLimited).decodeToString()
        }
        prepare(text, undo = false)
    }

    /** Any file can be chosen, also a film that does not fit in memory. */
    private fun readLimited(stream: InputStream): ByteArray {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) return bytes.toByteArray()
            bytes.write(buffer, 0, count)
            if (bytes.size() > MAX_BYTES) throw IOException("Too large")
        }
    }

    fun openUndo() = run(R.string.import_unreadable) {
        prepare(withContext(Dispatchers.IO) { beforeImport.readText() }, undo = true)
    }

    private suspend fun prepare(text: String, undo: Boolean) {
        val backup = withContext(Dispatchers.Default) { parseBackup(text) }
        val count = app.database.backupDao().habits().size
        current.update { it.copy(pending = PendingImport(backup, count, undo)) }
    }

    fun cancelImport() = current.update { it.copy(pending = null) }

    /** What is replaced is kept on the phone first, so that the import can be undone. */
    fun confirmImport() {
        val pending = current.value.pending ?: return
        current.update { it.copy(pending = null) }
        run(R.string.import_failed) {
            // Its habit may be another one afterwards, or none.
            app.timer.discard()
            val replaced = json()
            withContext(Dispatchers.IO) {
                val new = File(app.filesDir, "before-import.new")
                new.writeText(replaced)
                app.database.backupDao().replaceAll(pending.backup)
                // Only now, because an import that fails must not cost the copy from the one before.
                if (!new.renameTo(beforeImport)) throw IOException("Cannot keep the replaced data")
            }
            // They may be about habits that no longer exist.
            NotificationManagerCompat.from(app).cancelAll()
            pending.backup.settings?.let(app.settings::save)
            pending.backup.homeOptions?.let(app.homeOptions::save)
            if (!pending.undo) remember(HAS_COPY)
            current.update { it.copy(canUndoImport = true, message = if (pending.undo) R.string.import_undone else R.string.imported) }
        }
    }

    /** Also makes the first copy. */
    fun startWeekly(newFolder: Uri) = run(R.string.weekly_failed) {
        stopUsingFolder()
        app.contentResolver.takePersistableUriPermission(newFolder, FOLDER_ACCESS)
        val name = nameOf(newFolder)
        preferences.edit {
            putString(FOLDER, newFolder.toString())
            putString(FOLDER_NAME, name)
            remove(LAST_COPY)
            remove(FAILED)
        }
        showStored()
        copy()
        current.update { it.copy(message = R.string.weekly_started) }
    }

    /** The copies made so far stay in the folder. */
    fun stopWeekly() {
        stopUsingFolder()
        val copied = current.value.hasCopy
        preferences.edit {
            for (key in listOf(FOLDER, FOLDER_NAME, LAST_COPY, FAILED)) remove(key)
            putBoolean(HAS_COPY, copied)
        }
        showStored()
    }

    private fun stopUsingFolder() {
        val old = folder ?: return
        // The permission is already gone when the folder was deleted.
        runCatching { app.contentResolver.releasePersistableUriPermission(old, FOLDER_ACCESS) }
    }

    /**
     * Call when the app is opened. Nothing changes while it is closed, so this misses nothing,
     * and works on phones that stop background work.
     */
    fun copyIfDue() {
        viewModelScope.launch {
            if (folder == null || !isWeekOver(current.value.lastCopy, LocalDate.now())) return@launch
            try {
                copy()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Habits", "The weekly copy failed", e)
            }
        }
    }

    private suspend fun copy() = copying.withLock {
        val target = folder ?: return@withLock
        val today = LocalDate.now()
        // The first of two calls at the same time has done it.
        if (!isWeekOver(current.value.lastCopy, today)) return@withLock
        try {
            val text = json()
            withContext(Dispatchers.IO) {
                val parent = DocumentsContract.buildDocumentUriUsingTree(target, DocumentsContract.getTreeDocumentId(target))
                val file = DocumentsContract.createDocument(app.contentResolver, parent, JSON_TYPE, "habits-weekly-$today.json")
                    ?: throw IOException("Cannot create the file")
                write(file, text)
            }
            preferences.edit { putString(LAST_COPY, today.toString()).remove(FAILED) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            preferences.edit { putBoolean(FAILED, true) }
            throw e
        } finally {
            showStored()
        }
    }

    private fun showStored() = stored().let { new ->
        current.update { new.copy(busy = it.busy, pending = it.pending, message = it.message) }
    }

    /** "t" also empties a file that was longer. */
    private suspend fun write(file: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = app.contentResolver.openOutputStream(file, "wt") ?: throw IOException("Cannot write")
        stream.use { it.write(text.encodeToByteArray()) }
    }

    companion object {
        const val JSON_TYPE = "application/json"
        /** Far more than decades of habits need. */
        private const val MAX_BYTES = 50_000_000
        private const val FOLDER = "folder"
        private const val FOLDER_NAME = "folderName"
        private const val LAST_COPY = "lastCopy"
        private const val FAILED = "failed"
        private const val SINCE = "since"
        private const val HAS_COPY = "hasCopy"
        private const val REMINDER_CLOSED = "reminderClosed"
        private const val FOLDER_ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
