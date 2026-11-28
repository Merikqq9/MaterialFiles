package com.merikqq9.materialfiles

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.merikqq9.materialfiles.ui.theme.MaterialFilesTheme
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialFilesTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MaterialFileBrowser()
                }
            }
        }
    }
}

private enum class DialogMode { NONE, NEW_FOLDER, RENAME, NEW_ARCHIVE, EXTRACT }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MaterialFileBrowser() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("material-files", 0) }
    val rootUri = remember { prefs.getString("tree_uri", null) }
    val root = remember(rootUri) { rootUri?.let { DocumentFile.fromTreeUri(context, Uri.parse(it)) } }
    val stack = remember { mutableStateListOf<DocumentFile>().apply { if (root != null) add(root) } }
    val selected = remember { mutableStateListOf<String>() }
    var refresh by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(DialogMode.NONE) }
    var dialogText by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var clipboard by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var cutMode by remember { mutableStateOf(false) }

    val current = stack.lastOrNull()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                prefs.edit().putString("tree_uri", uri.toString()).apply()
                stack.clear()
                DocumentFile.fromTreeUri(context, uri)?.let { stack.add(it) }
                selected.clear()
                refresh++
            } catch (_: SecurityException) {
                toast(context, "Не удалось получить доступ к папке")
            }
        }
    }

    val allEntries = remember(current, refresh) {
        current?.listFiles()?.sortedWith(
            compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name?.lowercase().orEmpty() }
        ).orEmpty()
    }
    val entries = allEntries.filter {
        query.isBlank() || it.name.orEmpty().contains(query, ignoreCase = true)
    }
    val chosen = selected.mapNotNull { uri -> allEntries.find { it.uri.toString() == uri } }

    fun refreshNow() { refresh++; selected.clear() }
    fun runAction(block: () -> Unit) {
        try {
            block()
            refreshNow()
        } catch (e: Exception) {
            toast(context, e.message ?: "Операция не выполнена")
        }
    }

    BackHandler(stack.size > 1 || selected.isNotEmpty() || searching) {
        when {
            selected.isNotEmpty() -> selected.clear()
            searching -> { searching = false; query = "" }
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (selected.isEmpty()) "Material Files" else "Выбрано: ${selected.size}")
                        Text(
                            current?.name ?: "Выберите папку",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (stack.size > 1) TextButton(onClick = { stack.removeAt(stack.lastIndex); selected.clear() }) { Text("‹") }
                },
                actions = {
                    IconButton(onClick = { searching = !searching; query = "" }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Меню") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuAction("Открыть папку", Icons.Outlined.Storage) { menu = false; folderPicker.launch(null) }
                        MenuAction("Новая папка", Icons.Outlined.CreateNewFolder, current != null) {
                            menu = false; dialogText = ""; dialog = DialogMode.NEW_FOLDER
                        }
                        MenuAction("Выбрать всё", Icons.Outlined.Folder, entries.isNotEmpty()) {
                            menu = false; selected.clear(); selected.addAll(entries.map { it.uri.toString() })
                        }
                        MenuAction("Копировать", Icons.Outlined.ContentCopy, chosen.isNotEmpty()) {
                            menu = false; clipboard = chosen; cutMode = false; selected.clear()
                        }
                        MenuAction("Вырезать", Icons.Outlined.ContentCut, chosen.isNotEmpty()) {
                            menu = false; clipboard = chosen; cutMode = true; selected.clear()
                        }
                        MenuAction("Вставить сюда", Icons.Outlined.ContentCopy, clipboard.isNotEmpty() && current != null) {
                            menu = false
                            runAction {
                                clipboard.forEach { source ->
                                    val copied = FileOperations.copyDocument(context.contentResolver, source, current!!)
                                    if (cutMode) FileOperations.deleteRecursively(source)
                                }
                                clipboard = emptyList()
                            }
                        }
                        MenuAction("Переименовать", Icons.Outlined.DriveFileRenameOutline, chosen.size == 1) {
                            menu = false; dialogText = chosen.first().name.orEmpty(); dialog = DialogMode.RENAME
                        }
                        MenuAction("Создать ZIP", Icons.Outlined.Archive, chosen.isNotEmpty()) {
                            menu = false; dialogText = "archive.zip"; password = ""; dialog = DialogMode.NEW_ARCHIVE
                        }
                        MenuAction("Распаковать ZIP", Icons.Outlined.Unarchive, chosen.size == 1 && chosen.first().name.orEmpty().endsWith(".zip", true)) {
                            menu = false; password = ""; dialog = DialogMode.EXTRACT
                        }
                        MenuAction("Удалить", Icons.Outlined.Delete, chosen.isNotEmpty()) {
                            menu = false; dialog = DialogMode.NONE
                            runAction { chosen.forEach { FileOperations.deleteRecursively(it) } }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (current != null) FloatingActionButton(onClick = {
                dialogText = ""; dialog = DialogMode.NEW_FOLDER
            }) { Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Новая папка") }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (searching) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true, label = { Text("Поиск в текущей папке") }
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${entries.size} объектов", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (clipboard.isNotEmpty()) Text("Буфер: ${clipboard.size}", color = MaterialTheme.colorScheme.primary)
            }
            if (current == null) {
                Column(
                    Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.Folder, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Добро пожаловать", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
                    Text("Выберите папку, чтобы управлять файлами и архивами.", modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { folderPicker.launch(null) }) { Text("Выбрать хранилище") }
                }
            } else if (entries.isEmpty()) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Archive, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                    Text(if (query.isBlank()) "Папка пуста" else "Ничего не найдено", modifier = Modifier.padding(top = 10.dp))
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(entries, key = { it.uri.toString() }) { file ->
                        val isSelected = file.uri.toString() in selected
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                                .combinedClickable(
                                    onClick = {
                                        if (selected.isNotEmpty()) {
                                            if (isSelected) selected.remove(file.uri.toString()) else selected.add(file.uri.toString())
                                        } else if (file.isDirectory) {
                                            stack.add(file)
                                            query = ""
                                            refresh++
                                        } else if (file.name.orEmpty().endsWith(".zip", true)) {
                                            selected.add(file.uri.toString())
                                            dialog = DialogMode.EXTRACT
                                            password = ""
                                        } else openFile(context, file)
                                    },
                                    onLongClick = {
                                        if (isSelected) selected.remove(file.uri.toString()) else selected.add(file.uri.toString())
                                    }
                                ),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                                    null, tint = if (file.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Text(file.name ?: "Без имени", fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (file.isDirectory) "Папка" else "${formatSize(file.length())} • ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(file.lastModified()))}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (dialog != DialogMode.NONE) {
        val title = when (dialog) {
            DialogMode.NEW_FOLDER -> "Новая папка"
            DialogMode.RENAME -> "Переименовать"
            DialogMode.NEW_ARCHIVE -> "Создать ZIP"
            DialogMode.EXTRACT -> "Распаковать ZIP"
            else -> ""
        }
        AlertDialog(
            onDismissRequest = { dialog = DialogMode.NONE },
            title = { Text(title) },
            text = {
                Column {
                    when (dialog) {
                        DialogMode.NEW_FOLDER, DialogMode.RENAME, DialogMode.NEW_ARCHIVE -> {
                            OutlinedTextField(
                                value = dialogText, onValueChange = { dialogText = it },
                                label = { Text(if (dialog == DialogMode.NEW_ARCHIVE) "Имя архива" else "Название") },
                                singleLine = true
                            )
                            if (dialog == DialogMode.NEW_ARCHIVE) {
                                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Пароль (необязательно, AES-256)") }, singleLine = true)
                            }
                        }
                        DialogMode.EXTRACT -> OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Пароль, если архив защищён") }, singleLine = true)
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val mode = dialog
                    dialog = DialogMode.NONE
                    runAction {
                        when (mode) {
                            DialogMode.NEW_FOLDER -> requireNotNull(current).createDirectory(dialogText.trim().ifEmpty { error("Введите имя папки") }) ?: error("Не удалось создать папку")
                            DialogMode.RENAME -> {
                                require(chosen.size == 1) { "Выберите один файл" }
                                if (!chosen.first().renameTo(dialogText.trim())) error("Переименование не удалось")
                            }
                            DialogMode.NEW_ARCHIVE -> {
                                val name = dialogText.trim().let { if (it.endsWith(".zip", true)) it else "$it.zip" }
                                FileOperations.createZip(context, context.contentResolver, chosen, requireNotNull(current), name, password.takeIf { it.isNotEmpty() }?.toCharArray())
                            }
                            DialogMode.EXTRACT -> {
                                val archive = chosen.firstOrNull() ?: error("Выберите ZIP-файл")
                                FileOperations.extractZip(context, context.contentResolver, archive, requireNotNull(current), password.takeIf { it.isNotEmpty() }?.toCharArray())
                            }
                            else -> Unit
                        }
                    }
                }) { Text("Выполнить") }
            },
            dismissButton = { TextButton(onClick = { dialog = DialogMode.NONE }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun MenuAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick
    )
}

private fun openFile(context: android.content.Context, file: DocumentFile) {
    val mime = file.type ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(file.uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try { context.startActivity(intent) }
    catch (_: Exception) { toast(context, "Не найдено приложение для открытия файла") }
}

private fun toast(context: android.content.Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes Б"
    bytes < 1024L * 1024 -> "${bytes / 1024} КБ"
    bytes < 1024L * 1024L * 1024L -> "${bytes / (1024L * 1024L)} МБ"
    else -> "${bytes / (1024L * 1024L * 1024L)} ГБ"
}
