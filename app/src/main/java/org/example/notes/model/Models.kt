package org.example.notes.model

import kotlinx.serialization.Serializable

enum class FolderKind {
    ALL,
    DEFAULT,
    USER,
    DELETED
}

enum class SortMode {
    DATE_EDITED,
    DATE_CREATED,
    TITLE
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK;

    fun toJson(): String = name.lowercase()

    companion object {
        fun fromJson(value: String?): ThemePreference = when (value?.trim()?.lowercase()) {
            "dark" -> DARK
            "light" -> LIGHT
            else -> SYSTEM
        }
    }
}

@Serializable
data class Folder(
    val id: String = "",
    var name: String = "",
    var kind: FolderKind = FolderKind.USER,
    var sortOrder: Int = 0
) {
    fun isSystem(): Boolean = kind != FolderKind.USER

    companion object {
        const val ALL_ID = "all"
        const val DEFAULT_ID = "notes"
        const val DELETED_ID = "deleted"

        fun all() = Folder(ALL_ID, "All Notes", FolderKind.ALL, -2)
        fun defaultNotes() = Folder(DEFAULT_ID, "Notes", FolderKind.DEFAULT, 0)
        fun deleted() = Folder(DELETED_ID, "Recently Deleted", FolderKind.DELETED, Int.MAX_VALUE)
    }
}

@Serializable
data class Note(
    val id: String = "",
    var folderId: String = "",
    var title: String = "New Note",
    var html: String = "",
    var plainText: String = "",
    var pinned: Boolean = false,
    var readOnly: Boolean = false,
    var createdAt: String? = null,
    var updatedAt: String? = null,
    var deletedAt: String? = null,
    var originalFolderId: String? = null
) {
    fun isDeleted(): Boolean = !deletedAt.isNullOrBlank()

    fun isEmpty(): Boolean = plainText.replace("\u200B", "").trim().isEmpty()

    fun displayTitle(): String = if (title.isBlank()) "New Note" else title
}

@Serializable
data class NotesData(
    var version: Int = 1,
    var folders: MutableList<Folder> = mutableListOf(),
    var notes: MutableList<Note> = mutableListOf()
)

@Serializable
data class AppSettings(
    var version: Int = 1,
    var theme: String = "system"
)
