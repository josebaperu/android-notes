package org.example.notes.service

import org.example.notes.model.Note
import org.example.notes.model.SortMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

sealed interface ListItem {
    data class Header(val label: String) : ListItem
    data class NoteRow(val note: Note) : ListItem
}

object DateGroups {
    fun build(notes: List<Note>, sortMode: SortMode, clock: Clock): List<ListItem> {
        if (notes.isEmpty()) return emptyList()
        val zone = clock.zone
        val today = LocalDate.now(clock)
        val pinned = notes.filter { it.pinned }.sortedWith(comparator(sortMode))
        val rest = notes.filter { !it.pinned }.sortedWith(comparator(sortMode))
        val items = mutableListOf<ListItem>()
        if (pinned.isNotEmpty()) {
            items.add(ListItem.Header("Pinned"))
            pinned.forEach { items.add(ListItem.NoteRow(it)) }
        }
        if (sortMode == SortMode.TITLE) {
            if (rest.isNotEmpty() && pinned.isNotEmpty()) items.add(ListItem.Header("Notes"))
            rest.forEach { items.add(ListItem.NoteRow(it)) }
            return items
        }
        var lastHeader: String? = null
        for (note in rest) {
            val header = headerFor(note, sortMode, today, zone)
            if (header != lastHeader) {
                items.add(ListItem.Header(header))
                lastHeader = header
            }
            items.add(ListItem.NoteRow(note))
        }
        return items
    }

    fun ordered(notes: List<Note>, sortMode: SortMode): List<Note> {
        val pinned = notes.filter { it.pinned }.sortedWith(comparator(sortMode))
        val rest = notes.filter { !it.pinned }.sortedWith(comparator(sortMode))
        return pinned + rest
    }

    fun listTimestamp(note: Note, clock: Clock): String {
        val instant = parse(note.updatedAt) ?: clock.instant()
        val zone = clock.zone
        val date = instant.atZone(zone).toLocalDate()
        val today = LocalDate.now(clock)
        val days = ChronoUnit.DAYS.between(date, today)
        return when {
            days <= 0 -> DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(instant)
            days == 1L -> "Yesterday"
            days < 7 -> DateTimeFormatter.ofPattern("EEEE", Locale.UK).format(date)
            date.year == today.year -> DateTimeFormatter.ofPattern("d MMM", Locale.UK).format(date)
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK).format(date)
        }
    }

    fun editorTimestamp(note: Note, clock: Clock): String {
        val instant = parse(note.createdAt) ?: clock.instant()
        return DateTimeFormatter.ofPattern("d MMMM yyyy 'at' HH:mm", Locale.UK)
            .withZone(clock.zone)
            .format(instant)
    }

    fun preview(note: Note): String {
        val title = note.displayTitle()
        var text = note.plainText.replace('\u200B', ' ').trim()
        if (text.startsWith(title)) text = text.substring(title.length).trim()
        return text.replace(Regex("\\s+"), " ")
    }

    fun headerFor(note: Note, sortMode: SortMode, today: LocalDate, zone: ZoneId): String {
        val raw = if (sortMode == SortMode.DATE_CREATED) note.createdAt else note.updatedAt
        val instant = parse(raw) ?: return "Today"
        val date = instant.atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        return when {
            days <= 0 -> "Today"
            days == 1L -> "Yesterday"
            days <= 7 -> "Previous 7 Days"
            days <= 30 -> "Previous 30 Days"
            date.year == today.year -> DateTimeFormatter.ofPattern("MMMM", Locale.UK).format(date)
            else -> {
                val month = YearMonth.from(date)
                if (month.year == today.year - 1 && days < 400) {
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK).format(date)
                } else {
                    date.year.toString()
                }
            }
        }
    }

    private fun comparator(sortMode: SortMode): Comparator<Note> = when (sortMode) {
        SortMode.TITLE -> compareBy<Note> { it.displayTitle().lowercase(Locale.ROOT) }
            .thenByDescending { parse(it.updatedAt) ?: Instant.EPOCH }
        SortMode.DATE_CREATED -> compareByDescending<Note> { parse(it.createdAt) ?: Instant.EPOCH }
            .thenByDescending { parse(it.updatedAt) ?: Instant.EPOCH }
        SortMode.DATE_EDITED -> compareByDescending<Note> { parse(it.updatedAt) ?: Instant.EPOCH }
            .thenByDescending { parse(it.createdAt) ?: Instant.EPOCH }
    }

    fun parse(value: String?): Instant? = if (value.isNullOrBlank()) null else try {
        Instant.parse(value)
    } catch (_: Exception) {
        null
    }
}
