package org.example.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.notes.model.Folder
import org.example.notes.model.FolderKind
import org.example.notes.model.ThemePreference

@Composable
fun FoldersScreen(state: NotesUiState, vm: NotesViewModel) {
    val colors = LocalNotesPalette.current
    var menu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<NameRequest?>(null) }
    var pendingDelete by remember { mutableStateOf<Folder?>(null) }
    Column(Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notes", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Theme")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                ThemePreference.entries.forEach { theme ->
                    DropdownMenuItem(
                        text = { Text(themeLabel(theme)) },
                        leadingIcon = {
                            if (state.theme == theme) Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        onClick = {
                            menu = false
                            vm.setTheme(theme)
                        }
                    )
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionLabel("ON THIS PHONE")
            state.folders.forEach { folder ->
                val selected = state.activeTag == null && folder.id == state.activeFolderId
                FolderRow(
                    folder = folder,
                    count = state.counts[folder.id] ?: 0,
                    selected = selected,
                    onClick = { vm.openFolder(folder.id) },
                    onLongClick = if (folder.kind == FolderKind.USER || folder.kind == FolderKind.DEFAULT) {
                        { naming = NameRequest(folder.id, folder.name, rename = true) }
                    } else null,
                    onDelete = if (folder.kind == FolderKind.USER) {
                        { pendingDelete = folder }
                    } else null
                )
            }
            SectionLabel("TAGS")
            if (state.tags.isEmpty()) {
                Text(
                    "Tags appear when a note contains #word",
                    color = colors.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
            state.tags.forEach { tag ->
                TagRow(tag, selected = tag == state.activeTag) { vm.openTag(tag) }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                naming = NameRequest(null, "", rename = false)
            }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("New Folder", fontSize = 15.sp)
        }
    }
    naming?.let { request ->
        NameDialog(
            title = if (request.rename) "Rename Folder" else "New Folder",
            initial = request.initial,
            onDismiss = { naming = null },
            onConfirm = { name ->
                naming = null
                if (request.rename && request.id != null) vm.renameFolder(request.id, name)
                else vm.createFolder(name)
            }
        )
    }
    pendingDelete?.let { folder ->
        ConfirmDialog(
            title = "Delete Folder",
            body = "Delete “${folder.name}” and move its notes to Recently Deleted?",
            confirm = "Delete",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                vm.deleteFolder(folder.id)
            }
        )
    }
}

private data class NameRequest(val id: String?, val initial: String, val rename: Boolean)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: Folder,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val colors = LocalNotesPalette.current
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.selected else colors.bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null || onDelete != null) {
                    { menu = true }
                } else null
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val trash = folder.kind == FolderKind.DELETED
        Icon(
            if (trash) Icons.Filled.Delete else Icons.Filled.Folder,
            contentDescription = null,
            tint = if (trash) colors.muted else colors.yellow,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(folder.name, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(count.toString(), color = colors.muted, fontSize = 14.sp)
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (onLongClick != null) {
                DropdownMenuItem(text = { Text("Rename") }, onClick = {
                    menu = false
                    onLongClick()
                })
            }
            if (onDelete != null) {
                DropdownMenuItem(text = { Text("Delete") }, onClick = {
                    menu = false
                    onDelete()
                })
            }
        }
    }
}

@Composable
private fun TagRow(tag: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalNotesPalette.current
    Row(
        Modifier
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.selected else colors.bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Sell, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text("#$tag", fontSize = 15.sp)
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Name") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun themeLabel(theme: ThemePreference) = when (theme) {
    ThemePreference.SYSTEM -> "System"
    ThemePreference.LIGHT -> "Light"
    ThemePreference.DARK -> "Dark"
}
