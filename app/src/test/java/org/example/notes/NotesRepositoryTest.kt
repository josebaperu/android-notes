package org.example.notes

import org.example.notes.model.Folder
import org.example.notes.model.SortMode
import org.example.notes.model.ThemePreference
import org.example.notes.service.DateGroups
import org.example.notes.service.ListItem
import org.example.notes.service.NotesRepository
import org.example.notes.service.Tags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class NotesRepositoryTest {
    private val now = Instant.parse("2026-09-16T16:19:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Test
    fun seedMatchesTheWelcomeNotebook() {
        val repo = repo()
        repo.load()
        val notes = repo.visibleNotes(Folder.ALL_ID, "", null)
        assertEquals(3, notes.size)
        assertEquals(listOf("errands", "ideas", "personal", "welcome", "work"), repo.allTags())
        val welcome = notes.first { it.pinned }
        assertEquals("Welcome to Notes", welcome.title)
        assertTrue(welcome.plainText.contains("yellow pencil"))
        assertEquals(2, repo.count(Folder.DEFAULT_ID))
        assertEquals(1, repo.count(repo.sidebarFolders().first { it.name == "Personal" }.id))
        assertEquals(0, repo.count(Folder.DELETED_ID))
        val items = DateGroups.build(notes, SortMode.DATE_EDITED, clock)
        val headers = items.filterIsInstance<ListItem.Header>().map { it.label }
        assertEquals(listOf("Pinned", "Today", "Previous 7 Days"), headers)
        assertEquals("16:19", DateGroups.listTimestamp(welcome, clock))
    }

    @Test
    fun softDeleteRestoresAndPurgesAfterThirtyDays() {
        val dir = Files.createTempDirectory("notes")
        val repo = NotesRepository(dir, clock, seedIfEmpty = false)
        repo.load()
        val note = repo.createNote(Folder.DEFAULT_ID)
        repo.updateContent(note.id, "<h1>Keep</h1>", "Keep")
        repo.saveNotes()
        repo.deleteNote(note.id)
        assertEquals(0, repo.count(Folder.ALL_ID))
        assertEquals(1, repo.count(Folder.DELETED_ID))
        repo.restoreNote(note.id)
        assertEquals(Folder.DEFAULT_ID, repo.note(note.id)?.folderId)
        assertFalse(repo.note(note.id)!!.isDeleted())

        repo.deleteNote(note.id)
        val stale = repo.note(note.id)!!
        stale.deletedAt = now.minus(Duration.ofDays(31)).toString()
        repo.saveNotes()
        val reloaded = NotesRepository(dir, clock, seedIfEmpty = false)
        reloaded.load()
        assertNull(reloaded.note(note.id))
    }

    @Test
    fun readOnlyBlocksEditsAndEmptyNotesAreDiscarded() {
        val repo = repo(seed = false)
        repo.load()
        val note = repo.createNote(Folder.ALL_ID)
        assertEquals(Folder.DEFAULT_ID, note.folderId)
        assertTrue(repo.discardIfEmpty(note.id))
        assertNull(repo.note(note.id))

        val kept = repo.createNote(Folder.DEFAULT_ID)
        repo.updateContent(kept.id, "<h1>Locked</h1>", "Locked")
        repo.setReadOnly(kept.id, true)
        repo.updateContent(kept.id, "<h1>Changed</h1>", "Changed")
        assertEquals("Locked", repo.note(kept.id)?.plainText)
    }

    @Test
    fun tagsAndSearch() {
        assertEquals(setOf("ideas", "welcome"), Tags.extract("see #Ideas and #welcome"))
        val repo = repo()
        repo.load()
        assertEquals(listOf("Shopping list"), repo.visibleNotes(Folder.ALL_ID, "oat", null).map { it.title })
        assertEquals(listOf("Staff meeting"), repo.visibleNotes(Folder.ALL_ID, "", "work").map { it.title })
    }

    @Test
    fun themeRoundTripAndFolderDelete() {
        val repo = repo()
        repo.load()
        repo.setTheme(ThemePreference.DARK)
        assertEquals(ThemePreference.DARK, repo.theme())
        val personal = repo.sidebarFolders().first { it.name == "Personal" }
        val shopping = repo.visibleNotes(personal.id, "", null).single()
        repo.deleteFolder(personal.id)
        assertTrue(repo.note(shopping.id)!!.isDeleted())
        assertTrue(repo.sidebarFolders().none { it.name == "Personal" })
    }

    private fun repo(seed: Boolean = true): NotesRepository =
        NotesRepository(Files.createTempDirectory("notes"), clock, seedIfEmpty = seed)
}
