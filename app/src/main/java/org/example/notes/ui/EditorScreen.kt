package org.example.notes.ui

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

private val highlights = listOf("#E9D5FF", "#FECDD3", "#FED7AA", "#BBF7D0", "#BFDBFE")

class ContentBridge {
    var onChange: (String, String) -> Unit = { _, _ -> }
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onContentChanged(html: String, text: String) {
        main.post { onChange(html, text) }
    }
}

private class EditorHandle {
    var web: WebView? = null
    var ready = false
    var token = Int.MIN_VALUE
    var html = ""
    var readOnly = false
    var dark = false
    var focus = false
    private var applied = Int.MIN_VALUE
    private var appliedReadOnly: Boolean? = null
    private var appliedDark: Boolean? = null
    val bridge = ContentBridge()

    fun command(name: String, value: String?) {
        val web = web ?: return
        val quoted = JSONObject.quote(name)
        val arg = if (value == null) "null" else JSONObject.quote(value)
        web.evaluateJavascript("applyCommand($quoted, $arg)", null)
    }

    fun push() {
        val web = web ?: return
        if (!ready) return
        if (appliedDark != dark) {
            appliedDark = dark
            web.setBackgroundColor(if (dark) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt())
            web.evaluateJavascript("setDark($dark)", null)
        }
        if (appliedReadOnly != readOnly) {
            appliedReadOnly = readOnly
            web.evaluateJavascript("setReadOnly($readOnly)", null)
        }
        if (token != applied) {
            applied = token
            appliedReadOnly = readOnly
            web.evaluateJavascript("setHtml(${JSONObject.quote(html)})", null)
            web.evaluateJavascript("setReadOnly($readOnly)", null)
            if (focus) {
                web.requestFocus()
                web.evaluateJavascript("focusEditor()", null)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(state: NotesUiState, vm: NotesViewModel, dark: Boolean) {
    val editor = state.editor ?: return
    val colors = LocalNotesPalette.current
    val handle = remember { EditorHandle() }
    var menu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    handle.bridge.onChange = { html, text -> vm.onContent(editor.noteId, html, text) }
    handle.html = editor.html
    handle.readOnly = editor.readOnly || editor.deleted
    handle.dark = dark
    handle.token = editor.token
    handle.focus = editor.focusOnLoad

    Column(Modifier.fillMaxSize().background(colors.bg).imePadding()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                state.backLabel,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            if (!editor.deleted) {
                IconButton(onClick = { vm.togglePin(editor.noteId) }) {
                    Icon(
                        if (editor.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "Pin"
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Note actions")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (editor.deleted) {
                        DropdownMenuItem(text = { Text("Restore") }, onClick = {
                            menu = false
                            vm.restoreNote(editor.noteId)
                        })
                        DropdownMenuItem(text = { Text("Delete Permanently") }, onClick = {
                            menu = false
                            confirm = true
                        })
                    } else {
                        DropdownMenuItem(
                            text = { Text(if (editor.readOnly) "Allow Editing" else "Mark as Read-only") },
                            onClick = {
                                menu = false
                                vm.toggleReadOnly(editor.noteId)
                            }
                        )
                        DropdownMenuItem(text = { Text("Move") }, onClick = {
                            menu = false
                            moving = true
                        })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = {
                            menu = false
                            vm.deleteNote(editor.noteId)
                        })
                    }
                }
            }
        }
        Text(
            editor.dateLabel,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            color = colors.muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        AndroidEditor(handle, Modifier.weight(1f).fillMaxWidth())
        FormatBar(
            enabled = !editor.readOnly && !editor.deleted,
            onFormat = { sheet = true },
            onChecklist = { handle.command("checklist", null) },
            onTable = { handle.command("table", null) },
            onPin = { vm.togglePin(editor.noteId) },
            onDelete = {
                if (editor.deleted) confirm = true else vm.deleteNote(editor.noteId)
            }
        )
    }
    if (sheet) {
        ModalBottomSheet(
            onDismissRequest = { sheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.bg
        ) {
            FormatSheet(onCommand = { command, value ->
                handle.command(command, value)
                sheet = false
            })
        }
    }
    if (moving) {
        MoveDialog(state.movableFolders, onDismiss = { moving = false }) {
            moving = false
            vm.moveNote(editor.noteId, it)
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
                vm.deleteNote(editor.noteId)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AndroidEditor(handle: EditorHandle, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                settings.domStorageEnabled = false
                isVerticalScrollBarEnabled = false
                setBackgroundColor(if (handle.dark) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt())
                addJavascriptInterface(handle.bridge, "javaApp")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        handle.ready = true
                        handle.push()
                    }
                }
                handle.web = this
                loadUrl("file:///android_asset/editor.html")
            }
        },
        update = {
            handle.web = it
            handle.push()
        }
    )
}

@Composable
private fun FormatBar(
    enabled: Boolean,
    onFormat: () -> Unit,
    onChecklist: () -> Unit,
    onTable: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalNotesPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.bg),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton("Aa", enabled, onFormat)
        BarIcon(Icons.Filled.CheckBox, "Checklist", enabled, onChecklist)
        BarIcon(Icons.Filled.TableChart, "Table", enabled, onTable)
        BarIcon(Icons.Outlined.PushPin, "Pin", true, onPin)
        BarIcon(Icons.Filled.Delete, "Delete", true, onDelete)
    }
}

@Composable
private fun BarButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalNotesPalette.current
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .size(width = 40.dp, height = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
    }
}

@Composable
private fun BarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FormatSheet(onCommand: (String, String?) -> Unit) {
    val colors = LocalNotesPalette.current
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        FormatItem("Title", 18, true) { onCommand("title", null) }
        FormatItem("Heading", 16, true) { onCommand("heading", null) }
        FormatItem("Subheading", 14, true) { onCommand("subheading", null) }
        FormatItem("Body", 15, false) { onCommand("body", null) }
        FormatItem("Monostyled", 15, false) { onCommand("mono", null) }
        Spacer(Modifier.height(4.dp).fillMaxWidth().padding(horizontal = 12.dp).background(colors.line))
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mini("B", FontWeight.Bold, null) { onCommand("bold", null) }
            Mini("I", FontWeight.Normal, null, italic = true) { onCommand("italic", null) }
            Mini("U", FontWeight.Normal, TextDecoration.Underline) { onCommand("underline", null) }
            Mini("S", FontWeight.Normal, TextDecoration.LineThrough) { onCommand("strikeThrough", null) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mini("•", FontWeight.Normal, null) { onCommand("insertUnorderedList", null) }
            Mini("1.", FontWeight.Normal, null) { onCommand("insertOrderedList", null) }
            Mini("☑", FontWeight.Normal, null) { onCommand("checklist", null) }
            Mini("⊞", FontWeight.Normal, null) { onCommand("table", null) }
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Highlight", color = colors.muted, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            highlights.forEach { color ->
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(color)))
                        .clickable { onCommand("hiliteColor", color) }
                )
            }
        }
    }
}

@Composable
private fun FormatItem(label: String, size: Int, bold: Boolean, onClick: () -> Unit) {
    Text(
        label,
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Mini(
    label: String,
    fontWeight: FontWeight,
    decoration: TextDecoration?,
    italic: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalNotesPalette.current
    Box(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.sidebar)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontWeight = fontWeight,
            fontSize = 15.sp,
            textDecoration = decoration,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal
        )
    }
}

@Composable
private fun MoveDialog(
    folders: List<org.example.notes.model.Folder>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Folder") },
        text = {
            Column {
                folders.forEach { folder ->
                    Text(
                        folder.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(folder.id) }
                            .padding(vertical = 10.dp),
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
