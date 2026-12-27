@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package org.example.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.notes.model.SortMode
import org.example.notes.service.DateGroups
import org.example.notes.service.ListItem
import java.time.Clock

@Composable
fun NoteListScreen(state: NotesUiState, vm: NotesViewModel) {
    val colors = LocalNotesPalette.current
    var menu by remember { mutableStateOf(false) }
    var erase by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            ListTopBar(
                backLabel = "Folders",
                gallery = state.gallery,
                onBack = vm::back,
                onToggleGallery = vm::toggleGallery,
                onMore = { menu = true },
                menu = menu,
                onDismissMenu = { menu = false },
                sort = state.sort,
                onSort = {
                    menu = false
                    vm.setSort(it)
                }
            )
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    state.listTitle,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    state.listCountLabel,
                    color = colors.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                if (state.inTrash && state.cards.isNotEmpty()) {
                    Text(
                        "Erase All",
                        color = colors.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .combinedClickable(onClick = { erase = true }, onLongClick = null)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            SearchField(state.query, vm::setQuery)
            if (state.cards.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No Notes", color = colors.muted, fontSize = 16.sp)
                }
            } else if (state.gallery) {
                Gallery(state, vm, Modifier.weight(1f))
            } else {
                NoteColumn(state, vm, Modifier.weight(1f))
            }
        }
        if (state.canCompose) {
            FloatingActionButton(
                onClick = vm::createNote,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 22.dp),
                containerColor = colors.yellow,
                contentColor = colors.text,
                shape = CircleShape
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "New note")
            }
        }
    }
    if (erase) {
        val n = state.cards.size
        ConfirmDialog(
            title = "Erase All",
            body = if (n == 1) {
                "Permanently delete this note? This cannot be undone."
            } else {
                "Permanently delete all $n notes? This cannot be undone."
            },
            confirm = "Erase",
            onDismiss = { erase = false },
            onConfirm = {
                erase = false
                vm.eraseAll()
            }
        )
    }
}

@Composable
private fun ListTopBar(
    backLabel: String,
    gallery: Boolean,
    onBack: () -> Unit,
    onToggleGallery: () -> Unit,
    onMore: () -> Unit,
    menu: Boolean,
    onDismissMenu: () -> Unit,
    sort: SortMode,
    onSort: (SortMode) -> Unit
) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(backLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onToggleGallery) {
            Icon(
                if (gallery) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = if (gallery) "List view" else "Gallery view"
            )
        }
        Box {
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Sort")
            }
            DropdownMenu(expanded = menu, onDismissRequest = onDismissMenu) {
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(sortLabel(mode)) },
                        leadingIcon = {
                            if (sort == mode) Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        onClick = { onSort(mode) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val colors = LocalNotesPalette.current
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = TextStyle(color = colors.text, fontSize = 15.sp),
        cursorBrush = SolidColor(colors.text),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.search)
            .padding(horizontal = 10.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search", color = colors.muted, fontSize = 15.sp)
                    inner()
                }
            }
        }
    )
}

@Composable
private fun NoteColumn(state: NotesUiState, vm: NotesViewModel, modifier: Modifier) {
    val clock = remember { Clock.systemDefaultZone() }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        itemsIndexed(state.items, key = { index, item ->
            when (item) {
                is ListItem.Header -> "h-$index-${item.label}"
                is ListItem.NoteRow -> item.note.id
            }
        }) { _, item ->
            when (item) {
                is ListItem.Header -> Text(
                    item.label.uppercase(),
                    color = LocalNotesPalette.current.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp)
                )
                is ListItem.NoteRow -> NoteRow(
                    title = item.note.displayTitle(),
                    preview = DateGroups.preview(item.note).ifBlank { "No additional text" },
                    time = DateGroups.listTimestamp(item.note, clock),
                    readOnly = item.note.readOnly,
                    selected = item.note.id == state.selectedNoteId,
                    inTrash = state.inTrash,
                    onClick = { vm.openNote(item.note.id) },
                    onReadOnly = { vm.setReadOnly(item.note.id, it) },
                    onPin = { vm.togglePin(item.note.id) },
                    onDelete = { vm.deleteNote(item.note.id) },
                    onRestore = { vm.restoreNote(item.note.id) },
                    folders = state.movableFolders,
                    onMove = { vm.moveNote(item.note.id, it) }
                )
            }
        }
    }
}

@Composable
private fun NoteRow(
    title: String,
    preview: String,
    time: String,
    readOnly: Boolean,
    selected: Boolean,
    inTrash: Boolean,
    onClick: () -> Unit,
    onReadOnly: (Boolean) -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    folders: List<org.example.notes.model.Folder>,
    onMove: (String) -> Unit
) {
    val colors = LocalNotesPalette.current
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    Row(
        Modifier
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.yellowRow else colors.bg)
            .padding(start = 2.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReadBox(readOnly, selected, onReadOnly)
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                .combinedClickable(onClick = onClick, onLongClick = { menu = true }),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(time, color = if (selected) colors.onYellow else colors.muted, fontSize = 12.sp)
            }
            Text(
                preview,
                color = if (selected) colors.onYellow else colors.muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
    NoteMenu(
        expanded = menu,
        inTrash = inTrash,
        onDismiss = { menu = false },
        onPin = { menu = false; onPin() },
        onMove = { menu = false; moving = true },
        onDelete = {
            menu = false
            if (inTrash) confirm = true else onDelete()
        },
        onRestore = { menu = false; onRestore() }
    )
    if (confirm) {
        ConfirmDialog(
            title = "Delete Permanently",
            body = "This note cannot be recovered.",
            confirm = "Delete",
            onDismiss = { confirm = false },
            onConfirm = { confirm = false; onDelete() }
        )
    }
    if (moving) {
        AlertMove(folders, onDismiss = { moving = false }) {
            moving = false
            onMove(it)
        }
    }
}

@Composable
private fun ReadBox(readOnly: Boolean, selected: Boolean, onReadOnly: (Boolean) -> Unit) {
    val colors = LocalNotesPalette.current
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = readOnly,
                role = Role.Checkbox,
                onValueChange = onReadOnly
            )
            .semantics { contentDescription = if (readOnly) "Read-only" else "Mark as read-only" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.bg)
                .border(1.6.dp, if (selected) colors.yellow else colors.muted, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (readOnly) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun Gallery(state: NotesUiState, vm: NotesViewModel, modifier: Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(state.cards, key = { it.id }) { card ->
            GalleryCard(card, state.inTrash, state.movableFolders, vm)
        }
    }
}

@Composable
private fun GalleryCard(
    card: NoteCard,
    inTrash: Boolean,
    folders: List<org.example.notes.model.Folder>,
    vm: NotesViewModel
) {
    val colors = LocalNotesPalette.current
    var menu by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (card.selected) colors.yellowRow else colors.bg)
            .border(
                width = if (card.selected) 2.dp else 1.dp,
                color = if (card.selected) colors.yellow else colors.line,
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(onClick = { vm.openNote(card.id) }, onLongClick = { menu = true })
            .padding(12.dp)
    ) {
        Text(card.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            card.preview,
            color = if (card.selected) colors.onYellow else colors.muted,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp).weight(1f)
        )
        Text(card.time, color = colors.muted, fontSize = 12.sp)
        NoteMenu(
            expanded = menu,
            inTrash = inTrash,
            onDismiss = { menu = false },
            onPin = { menu = false; vm.togglePin(card.id) },
            onMove = { menu = false; moving = true },
            onDelete = {
                menu = false
                if (inTrash) confirm = true else vm.deleteNote(card.id)
            },
            onRestore = { menu = false; vm.restoreNote(card.id) }
        )
    }
    if (moving) {
        AlertMove(folders, onDismiss = { moving = false }) {
            moving = false
            vm.moveNote(card.id, it)
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Delete Permanently",
            body = "This note cannot be recovered.",
            confirm = "Delete",
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                vm.deleteNote(card.id)
            }
        )
    }
}

@Composable
private fun NoteMenu(
    expanded: Boolean,
    inTrash: Boolean,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!inTrash) {
            DropdownMenuItem(text = { Text("Pin") }, onClick = onPin)
            DropdownMenuItem(text = { Text("Move") }, onClick = onMove)
        } else {
            DropdownMenuItem(text = { Text("Restore") }, onClick = onRestore)
        }
        DropdownMenuItem(text = { Text(if (inTrash) "Delete Permanently" else "Delete") }, onClick = onDelete)
    }
}

@Composable
private fun AlertMove(folders: List<org.example.notes.model.Folder>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Folder") },
        text = {
            Column {
                folders.forEach { folder ->
                    Text(
                        folder.name,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).combinedClickable(
                            onClick = { onPick(folder.id) },
                            onLongClick = null
                        ).padding(vertical = 10.dp),
                        fontSize = 16.sp
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun sortLabel(mode: SortMode) = when (mode) {
    SortMode.DATE_EDITED -> "Date Edited"
    SortMode.DATE_CREATED -> "Date Created"
    SortMode.TITLE -> "Title"
}
