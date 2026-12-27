package org.example.notes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.example.notes.model.Folder
import org.example.notes.model.Note
import org.example.notes.model.SortMode
import org.example.notes.model.ThemePreference
import org.example.notes.service.DateGroups
import org.example.notes.service.ListItem
import org.example.notes.service.NotesRepository
import java.nio.file.Paths

enum class Screen { FOLDERS, LIST, EDITOR }

data class NoteCard(
    val id: String,
    val title: String,
    val preview: String,
    val time: String,
    val readOnly: Boolean,
    val selected: Boolean
)

data class EditorModel(
    val noteId: String,
    val html: String,
    val readOnly: Boolean,
    val pinned: Boolean,
    val deleted: Boolean,
    val dateLabel: String,
    val token: Int,
    val focusOnLoad: Boolean
)

data class NotesUiState(
    val screen: Screen = Screen.FOLDERS,
    val folders: List<Folder> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
    val tags: List<String> = emptyList(),
    val activeFolderId: String = Folder.ALL_ID,
    val activeTag: String? = null,
    val listTitle: String = "All Notes",
    val listCountLabel: String = "0 notes",
    val items: List<ListItem> = emptyList(),
    val cards: List<NoteCard> = emptyList(),
    val query: String = "",
    val gallery: Boolean = false,
    val sort: SortMode = SortMode.DATE_EDITED,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val selectedNoteId: String? = null,
    val editor: EditorModel? = null,
    val inTrash: Boolean = false,
    val backLabel: String = "Folders",
    val movableFolders: List<Folder> = emptyList(),
    val canCompose: Boolean = true,
    val loadError: String? = null
)

class NotesViewModel(
    application: Application,
    private val saved: SavedStateHandle,
    repository: NotesRepository? = null
) : AndroidViewModel(application) {
    private val repo = repository ?: NotesRepository(
        Paths.get(application.filesDir.absolutePath, "notes-data")
    )
    private var screen = Screen.valueOf(saved.get<String>("screen") ?: Screen.FOLDERS.name)
    private var folderId = saved.get<String>("folderId") ?: Folder.ALL_ID
    private var tag: String? = saved.get<String>("tag")
    private var query = saved.get<String>("query") ?: ""
    private var gallery = saved.get<Boolean>("gallery") ?: false
    private var sort = runCatching { SortMode.valueOf(saved.get<String>("sort") ?: "") }
        .getOrDefault(SortMode.DATE_EDITED)
    private var selectedNoteId: String? = saved.get<String>("selected")
    private var editorHtml = ""
    private var editorToken = saved.get<Int>("token") ?: 0
    private var focusOnLoad = false
    private var saveJob: Job? = null
    private val _ui = MutableStateFlow(NotesUiState())
    val ui: StateFlow<NotesUiState> = _ui

    init {
        repo.load()
        if (screen == Screen.EDITOR) {
            val id = selectedNoteId
            val note = id?.let { repo.note(it) }
            if (note == null) {
                screen = Screen.LIST
            } else {
                editorHtml = note.html
            }
        }
        publish()
    }

    fun openFolder(id: String) {
        folderId = id
        tag = null
        screen = Screen.LIST
        ensureSelection()
        publish()
    }

    fun openTag(name: String) {
        folderId = Folder.ALL_ID
        tag = name
        screen = Screen.LIST
        ensureSelection()
        publish()
    }

    fun openNote(id: String) {
        val note = repo.note(id) ?: return
        selectedNoteId = id
        editorHtml = note.html
        editorToken += 1
        focusOnLoad = false
        screen = Screen.EDITOR
        publish()
    }

    fun back() {
        when (screen) {
            Screen.EDITOR -> {
                selectedNoteId?.let { repo.discardIfEmpty(it) }
                flush()
                if (repo.note(selectedNoteId) == null) selectedNoteId = null
                screen = Screen.LIST
                ensureSelection()
            }
            Screen.LIST -> screen = Screen.FOLDERS
            Screen.FOLDERS -> Unit
        }
        publish()
    }

    fun setQuery(value: String) {
        query = value
        publish()
    }

    fun toggleGallery() {
        gallery = !gallery
        publish()
    }

    fun setSort(mode: SortMode) {
        sort = mode
        publish()
    }

    fun setTheme(theme: ThemePreference) {
        repo.setTheme(theme)
        publish()
    }

    fun createNote() {
        if (folderId == Folder.DELETED_ID && tag == null) return
        val note = repo.createNote(if (tag != null) Folder.DEFAULT_ID else folderId)
        selectedNoteId = note.id
        editorHtml = note.html
        editorToken += 1
        focusOnLoad = true
        screen = Screen.EDITOR
        publish()
    }

    fun createFolder(name: String) {
        val folder = repo.createFolder(name)
        openFolder(folder.id)
    }

    fun renameFolder(id: String, name: String) {
        repo.renameFolder(id, name)
        publish()
    }

    fun deleteFolder(id: String) {
        repo.deleteFolder(id)
        if (folderId == id) {
            folderId = Folder.ALL_ID
            screen = Screen.FOLDERS
        }
        publish()
    }

    fun togglePin(id: String? = selectedNoteId) {
        if (id == null) return
        val note = repo.note(id) ?: return
        repo.setPinned(id, !note.pinned)
        publish()
    }

    fun setReadOnly(id: String, readOnly: Boolean) {
        val note = repo.note(id) ?: return
        if (note.readOnly == readOnly) return
        repo.setReadOnly(id, readOnly)
        publish()
    }

    fun toggleReadOnly(id: String) {
        val note = repo.note(id) ?: return
        setReadOnly(id, !note.readOnly)
    }

    fun moveNote(id: String, targetFolderId: String) {
        repo.moveNote(id, targetFolderId)
        publish()
    }

    fun deleteNote(id: String) {
        val wasOpen = screen == Screen.EDITOR && selectedNoteId == id
        repo.deleteNote(id)
        if (wasOpen) {
            screen = Screen.LIST
            selectedNoteId = null
        }
        if (repo.note(selectedNoteId) == null) selectedNoteId = null
        ensureSelection()
        publish()
    }

    fun restoreNote(id: String) {
        repo.restoreNote(id)
        folderId = Folder.ALL_ID
        tag = null
        selectedNoteId = id
        screen = Screen.LIST
        publish()
    }

    fun eraseAll() {
        repo.emptyTrash()
        if (folderId == Folder.DELETED_ID) selectedNoteId = null
        publish()
    }

    fun onContent(noteId: String, html: String, text: String) {
        if (noteId != selectedNoteId) return
        repo.updateContent(noteId, html, text)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(450)
            repo.saveNotes()
        }
        publish()
    }

    fun flush() {
        saveJob?.cancel()
        repo.saveNotes()
    }

    private fun ensureSelection() {
        val ids = currentNotes().map { it.id }
        if (selectedNoteId !in ids) selectedNoteId = ids.firstOrNull()
    }

    private fun currentNotes(): List<Note> = repo.visibleNotes(folderId, query, tag)

    private fun publish() {
        val notes = currentNotes()
        val folder = repo.folder(folderId)
        val title = if (tag != null) "#$tag" else folder?.name ?: "Notes"
        val count = notes.size
        val items = DateGroups.build(notes, sort, repo.clock)
        val cards = DateGroups.ordered(notes, sort).map { note ->
            val preview = DateGroups.preview(note).ifBlank { "No additional text" }
            NoteCard(
                id = note.id,
                title = note.displayTitle(),
                preview = preview,
                time = DateGroups.listTimestamp(note, repo.clock),
                readOnly = note.readOnly,
                selected = note.id == selectedNoteId
            )
        }
        val open = repo.note(selectedNoteId)
        val editor = if (screen == Screen.EDITOR && open != null) {
            EditorModel(
                noteId = open.id,
                html = editorHtml,
                readOnly = open.readOnly,
                pinned = open.pinned,
                deleted = open.isDeleted(),
                dateLabel = DateGroups.editorTimestamp(open, repo.clock),
                token = editorToken,
                focusOnLoad = focusOnLoad
            )
        } else {
            null
        }
        focusOnLoad = false
        _ui.value = NotesUiState(
            screen = screen,
            folders = repo.sidebarFolders(),
            counts = repo.sidebarFolders().associate { it.id to repo.count(it.id) },
            tags = repo.allTags(),
            activeFolderId = if (tag == null) folderId else "",
            activeTag = tag,
            listTitle = title,
            listCountLabel = if (count == 1) "1 note" else "$count notes",
            items = items,
            cards = cards,
            query = query,
            gallery = gallery,
            sort = sort,
            theme = repo.theme(),
            selectedNoteId = selectedNoteId,
            editor = editor,
            inTrash = tag == null && folderId == Folder.DELETED_ID,
            backLabel = if (screen == Screen.EDITOR) title else "Folders",
            movableFolders = repo.movableFolders(),
            canCompose = !(tag == null && folderId == Folder.DELETED_ID),
            loadError = repo.loadError
        )
        saved["screen"] = screen.name
        saved["folderId"] = folderId
        saved["tag"] = tag
        saved["query"] = query
        saved["gallery"] = gallery
        saved["sort"] = sort.name
        saved["selected"] = selectedNoteId
        saved["token"] = editorToken
    }
}
