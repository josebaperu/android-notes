package org.example.notes.service

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.example.notes.model.AppSettings
import org.example.notes.model.Folder
import org.example.notes.model.FolderKind
import org.example.notes.model.Note
import org.example.notes.model.NotesData
import org.example.notes.model.ThemePreference
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Locale
import java.util.UUID

class NotesRepository(
    private val directory: Path,
    val clock: Clock = Clock.systemDefaultZone(),
    private val seedIfEmpty: Boolean = true
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
        prettyPrint = true
    }
    private val notesFile: Path = directory.resolve("notes.json")
    private val settingsFile: Path = directory.resolve("settings.json")
    private var data = NotesData()
    private var settings = AppSettings()
    var loadError: String? = null
        private set
    private var notesDirty = false

    fun load() {
        Files.createDirectories(directory)
        loadSettings()
        loadNotes()
    }

    fun theme(): ThemePreference = ThemePreference.fromJson(settings.theme)

    fun setTheme(theme: ThemePreference) {
        settings.theme = theme.toJson()
        write(settingsFile, json.encodeToString(settings))
    }

    fun sidebarFolders(): List<Folder> {
        val stored = data.folders
            .filter { it.kind != FolderKind.ALL && it.kind != FolderKind.DELETED }
            .sortedWith(compareBy<Folder> { it.sortOrder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        return listOf(Folder.all()) + stored + Folder.deleted()
    }

    fun movableFolders(): List<Folder> = data.folders
        .filter { it.kind == FolderKind.DEFAULT || it.kind == FolderKind.USER }
        .sortedWith(compareBy<Folder> { it.sortOrder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    fun folder(id: String?): Folder? = when (id) {
        Folder.ALL_ID -> Folder.all()
        Folder.DELETED_ID -> Folder.deleted()
        else -> data.folders.firstOrNull { it.id == id }
    }

    fun note(id: String?): Note? = data.notes.firstOrNull { it.id == id }

    fun count(folderId: String): Int = visibleNotes(folderId, "", null).size

    fun visibleNotes(folderId: String?, query: String?, tag: String?): List<Note> =
        data.notes.filter { matchesFolder(it, folderId) && matchesQuery(it, query) && Tags.contains(it.plainText, tag) }

    fun allTags(): List<String> = data.notes
        .filter { !it.isDeleted() }
        .flatMap { Tags.extract(it.plainText) }
        .toSortedSet()
        .toList()

    fun createNote(folderId: String?): Note {
        val note = Note(
            id = UUID.randomUUID().toString(),
            folderId = resolveCreateFolder(folderId),
            html = "<h1><br></h1>",
            plainText = "",
            createdAt = clock.instant().toString(),
            updatedAt = clock.instant().toString()
        )
        data.notes.add(note)
        saveNotes()
        return note
    }

    fun updateContent(noteId: String, html: String, plainText: String) {
        val note = note(noteId) ?: return
        if (note.readOnly) return
        note.html = html
        note.plainText = plainText
        note.title = titleFrom(plainText)
        note.updatedAt = clock.instant().toString()
        notesDirty = true
    }

    fun saveNotes() {
        if (!notesDirty && Files.exists(notesFile)) {
            notesDirty = false
        }
        write(notesFile, json.encodeToString(data))
        notesDirty = false
    }

    fun deleteNote(noteId: String) {
        val note = note(noteId) ?: return
        if (note.isDeleted()) {
            data.notes.remove(note)
        } else {
            note.originalFolderId = note.folderId
            note.deletedAt = clock.instant().toString()
            note.pinned = false
            note.updatedAt = note.deletedAt
        }
        saveNotes()
    }

    fun restoreNote(noteId: String) {
        val note = note(noteId) ?: return
        if (!note.isDeleted()) return
        var target = note.originalFolderId
        val targetFolder = folder(target)
        if (target == null || targetFolder == null || target == Folder.DELETED_ID || target == Folder.ALL_ID) {
            target = Folder.DEFAULT_ID
        }
        note.folderId = target
        note.deletedAt = null
        note.originalFolderId = null
        note.updatedAt = clock.instant().toString()
        saveNotes()
    }

    fun emptyTrash() {
        data.notes.removeIf { it.isDeleted() }
        saveNotes()
    }

    fun setPinned(noteId: String, pinned: Boolean) {
        val note = note(noteId) ?: return
        if (note.isDeleted()) return
        note.pinned = pinned
        note.updatedAt = clock.instant().toString()
        saveNotes()
    }

    fun setReadOnly(noteId: String, readOnly: Boolean) {
        val note = note(noteId) ?: return
        note.readOnly = readOnly
        saveNotes()
    }

    fun moveNote(noteId: String, folderId: String) {
        val note = note(noteId) ?: return
        if (note.isDeleted() || folderId == Folder.ALL_ID || folderId == Folder.DELETED_ID) return
        if (folder(folderId) == null) return
        note.folderId = folderId
        note.updatedAt = clock.instant().toString()
        saveNotes()
    }

    fun discardIfEmpty(noteId: String): Boolean {
        val note = note(noteId) ?: return false
        if (!note.isEmpty() || note.isDeleted() || note.readOnly) return false
        data.notes.remove(note)
        saveNotes()
        return true
    }

    fun createFolder(name: String): Folder {
        val folder = Folder(UUID.randomUUID().toString(), sanitize(name), FolderKind.USER, nextSortOrder())
        data.folders.add(folder)
        saveNotes()
        return folder
    }

    fun renameFolder(folderId: String, name: String) {
        val folder = folder(folderId) ?: return
        if (folder.kind != FolderKind.USER && folder.kind != FolderKind.DEFAULT) return
        folder.name = sanitize(name)
        saveNotes()
    }

    fun deleteFolder(folderId: String) {
        val folder = data.folders.firstOrNull { it.id == folderId } ?: return
        if (folder.kind != FolderKind.USER) return
        val now = clock.instant().toString()
        data.notes.filter { it.folderId == folderId && !it.isDeleted() }.forEach {
            it.originalFolderId = folderId
            it.deletedAt = now
            it.pinned = false
            it.updatedAt = now
        }
        data.folders.remove(folder)
        saveNotes()
    }

    private fun loadSettings() {
        settings = if (!Files.exists(settingsFile)) {
            AppSettings().also { write(settingsFile, json.encodeToString(it)) }
        } else {
            try {
                json.decodeFromString<AppSettings>(readText(settingsFile))
            } catch (e: Exception) {
                loadError = e.message
                AppSettings()
            }
        }
    }

    private fun loadNotes() {
        if (!Files.exists(notesFile)) {
            data = NotesData()
        } else {
            try {
                data = json.decodeFromString(readText(notesFile))
                loadError = null
            } catch (e: Exception) {
                loadError = e.message ?: "Could not read notes"
                data = NotesData()
                ensureSystemFolders()
                return
            }
        }
        ensureSystemFolders()
        purgeExpiredTrash()
        if (seedIfEmpty && data.notes.isEmpty()) seedWelcomeNotes()
        saveNotes()
    }

    private fun purgeExpiredTrash() {
        val cutoff = clock.instant().minus(TRASH_RETENTION)
        data.notes.removeIf { note ->
            val deleted = DateGroups.parse(note.deletedAt) ?: return@removeIf false
            deleted.isBefore(cutoff)
        }
    }

    private fun ensureSystemFolders() {
        if (data.folders.none { it.id == Folder.DEFAULT_ID }) {
            data.folders.add(Folder.defaultNotes())
        }
        data.folders.removeIf { it.kind == FolderKind.ALL || it.kind == FolderKind.DELETED }
        for (folder in data.folders) {
            if (folder.id == Folder.DEFAULT_ID) {
                folder.kind = FolderKind.DEFAULT
                if (folder.name.isBlank()) folder.name = "Notes"
            } else if (folder.kind == FolderKind.ALL || folder.kind == FolderKind.DELETED) {
                folder.kind = FolderKind.USER
            }
        }
    }

    private fun seedWelcomeNotes() {
        val now = clock.instant()
        val personal = Folder(UUID.randomUUID().toString(), "Personal", FolderKind.USER, 1)
        data.folders.add(personal)
        data.notes.add(welcome(now))
        data.notes.add(meeting(now))
        data.notes.add(shopping(now, personal.id))
    }

    private fun matchesFolder(note: Note, folderId: String?): Boolean {
        if (folderId == Folder.DELETED_ID) return note.isDeleted()
        if (note.isDeleted()) return false
        if (folderId == null || folderId == Folder.ALL_ID) return true
        return note.folderId == folderId
    }

    private fun matchesQuery(note: Note, query: String?): Boolean {
        if (query.isNullOrBlank()) return true
        val q = query.lowercase(Locale.ROOT).trim()
        return note.displayTitle().lowercase(Locale.ROOT).contains(q) ||
            note.plainText.lowercase(Locale.ROOT).contains(q)
    }

    private fun resolveCreateFolder(folderId: String?): String {
        if (folderId == null || folderId == Folder.ALL_ID || folderId == Folder.DELETED_ID) return Folder.DEFAULT_ID
        return folder(folderId)?.id ?: Folder.DEFAULT_ID
    }

    private fun nextSortOrder(): Int = data.folders.maxOfOrNull { it.sortOrder }?.plus(1) ?: 1

    private fun sanitize(name: String?): String {
        val trimmed = name?.trim().orEmpty()
        return trimmed.ifEmpty { "New Folder" }
    }

    private fun readText(file: Path): String =
        Files.newBufferedReader(file, StandardCharsets.UTF_8).use { it.readText() }

    private fun write(file: Path, contents: String) {
        try {
            Files.createDirectories(file.parent)
            val temp = file.resolveSibling(file.fileName.toString() + ".tmp")
            // writeString is API 34; newBufferedWriter is available from API 26.
            Files.newBufferedWriter(temp, StandardCharsets.UTF_8).use { it.write(contents) }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            throw IllegalStateException("Could not write ${file.fileName}", e)
        }
    }

    companion object {
        val TRASH_RETENTION: Duration = Duration.ofDays(30)

        fun titleFrom(plainText: String?): String {
            if (plainText == null) return "New Note"
            for (line in plainText.replace('\u200B', ' ').split("\n", "\r")) {
                val stripped = line.trim()
                if (stripped.isNotEmpty()) return stripped.take(120)
            }
            return "New Note"
        }

        private fun welcome(now: Instant): Note {
            val plain = """
                Welcome to Notes
                A notes app that lives on this phone. Everything is stored in a JSON file, so your notes stay with you.
                Get started
                Tap the yellow pencil for a new note. The first line is the title — keep typing and the rest becomes the body.
                Pin important notes to keep them at the top
                Group related notes in folders
                Tag notes in the body, for example #ideas
                Try a tag: #welcome
            """.trimIndent()
            return Note(
                id = UUID.randomUUID().toString(),
                folderId = Folder.DEFAULT_ID,
                title = "Welcome to Notes",
                pinned = true,
                html = """
                    <h1>Welcome to Notes</h1>
                    <p>A notes app that lives on this phone. Everything is stored in a JSON file, so your notes stay with you.</p>
                    <h2>Get started</h2>
                    <p>Tap the <b>yellow pencil</b> for a new note. The first line is the title — keep typing and the rest becomes the body.</p>
                    <ul>
                    <li>Pin important notes to keep them at the top</li>
                    <li>Group related notes in folders</li>
                    <li>Tag notes in the body, for example #ideas</li>
                    </ul>
                    <p>Try a tag: #welcome</p>
                """.trimIndent(),
                plainText = plain,
                createdAt = now.toString(),
                updatedAt = now.toString()
            )
        }

        private fun meeting(now: Instant): Note {
            val plain = """
                Staff meeting
                Tuesday
                Review the Q3 timeline
                Demo the notes prototype
                Assign follow-ups
                Next steps live in #work
            """.trimIndent()
            return Note(
                id = UUID.randomUUID().toString(),
                folderId = Folder.DEFAULT_ID,
                title = "Staff meeting",
                html = """
                    <h1>Staff meeting</h1>
                    <h3>Tuesday</h3>
                    <ul>
                    <li>Review the Q3 timeline</li>
                    <li>Demo the notes prototype</li>
                    <li>Assign follow-ups</li>
                    </ul>
                    <p>Next steps live in #work</p>
                """.trimIndent(),
                plainText = plain,
                createdAt = now.minus(Duration.ofDays(1)).toString(),
                updatedAt = now.minus(Duration.ofHours(5)).toString()
            )
        }

        private fun shopping(now: Instant, folderId: String): Note {
            val plain = """
                Shopping list
                Oat milk
                Sourdough
                Lemons
                Coffee beans
                #personal #errands
            """.trimIndent()
            return Note(
                id = UUID.randomUUID().toString(),
                folderId = folderId,
                title = "Shopping list",
                html = """
                    <h1>Shopping list</h1>
                    <div class="checklist-item"><input type="checkbox" checked><span class="cl-text">Oat milk</span></div>
                    <div class="checklist-item"><input type="checkbox"><span class="cl-text">Sourdough</span></div>
                    <div class="checklist-item"><input type="checkbox"><span class="cl-text">Lemons</span></div>
                    <div class="checklist-item"><input type="checkbox"><span class="cl-text">Coffee beans</span></div>
                    <p>#personal #errands</p>
                """.trimIndent(),
                plainText = plain,
                createdAt = now.minus(Duration.ofDays(3)).toString(),
                updatedAt = now.minus(Duration.ofDays(2)).toString()
            )
        }
    }
}
