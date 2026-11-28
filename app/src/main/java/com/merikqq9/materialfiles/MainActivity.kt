package com.merikqq9.materialfiles

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.merikqq9.materialfiles.ui.theme.MaterialFilesTheme
import net.lingala.zip4j.model.FileHeader
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialFilesTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    FileManager()
                }
            }
        }
    }
}

private enum class DialogMode { NONE, NEW_FOLDER, RENAME, ZIP, UNZIP, BROWSE_ARCHIVE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun FileManager() {
    val context = LocalContext.current
    val root = remember { Environment.getExternalStorageDirectory() }
    var current by remember { mutableStateOf(root) }
    var refresh by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("Имя") }
    var search by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(DialogMode.NONE) }
    var text by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    val archiveHeaders = remember { mutableStateListOf<FileHeader>() }
    val archiveSelected = remember { mutableStateListOf<String>() }
    var activeArchive by remember { mutableStateOf<File?>(null) }
    var clipboard by remember { mutableStateOf<List<File>>(emptyList()) }
    var cut by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun hasAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    var access by remember { mutableStateOf(hasAccess()) }
    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = hasAccess()
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        access = hasAccess()
    }

    val allFiles = remember(current, refresh, access, showHidden, sortMode) {
        if (!access) emptyList() else {
            val entries = current.listFiles()?.filter { showHidden || !it.name.startsWith(".") }.orEmpty()
            entries.sortedWith(compareBy<File> { !it.isDirectory }.thenBy {
                when (sortMode) {
                    "Размер" -> if (it.isDirectory) 0L else -it.length()
                    "Дата" -> -it.lastModified()
                    else -> 0L
                }
            }.thenBy { it.name.lowercase() })
        }
    }
    val files = allFiles.filter { query.isBlank() || it.name.contains(query, true) }
    val chosen = selected.mapNotNull { path -> allFiles.find { it.absolutePath == path } }

    fun refreshNow() { refresh++; selected.clear() }
    fun perform(block: () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            val result = runCatching { withContext(Dispatchers.IO) { block() } }
            busy = false
            if (result.isSuccess) refreshNow()
            else Toast.makeText(context, result.exceptionOrNull()?.message ?: "Ошибка операции", Toast.LENGTH_LONG).show()
        }
    }
    fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            try { settingsLauncher.launch(intent) }
            catch (_: Exception) { settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        } else {
            legacyPermission.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }

    BackHandler(access && (current != root || selected.isNotEmpty() || search)) {
        when {
            selected.isNotEmpty() -> selected.clear()
            search -> { search = false; query = "" }
            current != root -> current = current.parentFile ?: root
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (selected.isEmpty()) "Material Files" else "Выбрано: ${selected.size}")
                        Text(current.absolutePath, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                actions = {
                    IconButton(onClick = { search = !search; query = "" }) { Icon(Icons.Outlined.Search, contentDescription = "Поиск") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Меню") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        ActionItem(if (showHidden) "Скрыть скрытые файлы" else "Показать скрытые файлы", Icons.Outlined.Folder) { menu = false; showHidden = !showHidden; refresh++ }\n                        ActionItem("Сортировка: $sortMode", Icons.Outlined.MoreVert) { menu = false; sortMode = when (sortMode) { "Имя" -> "Дата"; "Дата" -> "Размер"; else -> "Имя" } }\n                        ActionItem("Выбрать всё", Icons.Outlined.Folder, files.isNotEmpty()) { menu = false; selected.clear(); selected.addAll(files.map { it.absolutePath }) }
                        ActionItem("Копировать", Icons.Outlined.ContentCopy, chosen.isNotEmpty()) { menu = false; clipboard = chosen; cut = false; selected.clear() }
                        ActionItem("Вырезать", Icons.Outlined.ContentCut, chosen.isNotEmpty()) { menu = false; clipboard = chosen; cut = true; selected.clear() }
                        ActionItem("Вставить сюда", Icons.Outlined.ContentCopy, clipboard.isNotEmpty()) {
                            menu = false
                            val pending = clipboard.toList()
                            val moving = cut
                            clipboard = emptyList()
                            perform { pending.forEach { src -> copyRecursively(src, current); if (moving) deleteRecursively(src) } }
                        }
                        ActionItem("Переименовать", Icons.Outlined.DriveFileRenameOutline, chosen.size == 1) {
                            menu = false; text = chosen.first().name; dialog = DialogMode.RENAME
                        }
                        ActionItem("Создать ZIP", Icons.Outlined.Archive, chosen.isNotEmpty()) {
                            menu = false; text = "archive.zip"; password = ""; dialog = DialogMode.ZIP
                        }
                        ActionItem("Открыть архив", Icons.Outlined.Archive, chosen.size == 1 && chosen.first().extension.equals("zip", true)) {
                            menu = false
                            activeArchive = chosen.first()
                            archiveSelected.clear()
                            runCatching { archiveHeaders.clear(); archiveHeaders.addAll(ZipFile(chosen.first()).fileHeaders) }
                                .onSuccess { dialog = DialogMode.BROWSE_ARCHIVE }
                                .onFailure { Toast.makeText(context, it.message ?: "Не удалось прочитать архив", Toast.LENGTH_LONG).show() }
                        }
                        ActionItem("Распаковать ZIP", Icons.Outlined.Unarchive, chosen.size == 1 && chosen.first().extension.equals("zip", true)) {
                            menu = false; password = ""; dialog = DialogMode.UNZIP
                        }
                        ActionItem("Удалить", Icons.Outlined.Delete, chosen.isNotEmpty()) {
                            menu = false; perform { chosen.forEach { deleteRecursively(it) } }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (access) FloatingActionButton(onClick = { text = ""; dialog = DialogMode.NEW_FOLDER }) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Новая папка")
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Выполняется операция…", modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            if (!access) {
                Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Folder, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Нужен доступ ко всем файлам", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
                    Text("Android откроет системные настройки специального разрешения. Выберите Material Files и включите «Разрешить управление всеми файлами». Выбирать отдельную папку не потребуется.",
                        modifier = Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { requestAccess() }) { Text("Разрешить доступ") }
                }
            } else {
                if (search) OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), singleLine = true, label = { Text("Поиск в текущей папке") })
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${files.size} объектов • $sortMode", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    if (clipboard.isNotEmpty()) Text("Буфер: ${clipboard.size}", color = MaterialTheme.colorScheme.primary)
                }
                if (files.isEmpty()) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                        Text(if (query.isBlank()) "Папка пуста" else "Ничего не найдено", modifier = Modifier.padding(top = 12.dp))
                    }
                } else LazyColumn(Modifier.fillMaxSize()) {
                    items(files, key = { it.absolutePath }) { file ->
                        val isSelected = file.absolutePath in selected
                        Card(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).combinedClickable(
                                onClick = {
                                    if (selected.isNotEmpty()) {
                                        if (isSelected) selected.remove(file.absolutePath) else selected.add(file.absolutePath)
                                    } else if (file.isDirectory) { current = file; query = ""; refresh++ }
                                    else if (file.extension.equals("zip", true)) { activeArchive = file; archiveSelected.clear(); runCatching { archiveHeaders.clear(); archiveHeaders.addAll(ZipFile(file).fileHeaders) }.onSuccess { dialog = DialogMode.BROWSE_ARCHIVE }.onFailure { Toast.makeText(context, it.message ?: "Ошибка архива", Toast.LENGTH_LONG).show() } }
                                    else if (file.extension.equals("apk", true)) installApk(context, file) else openFile(context, file)
                                },
                                onLongClick = { if (isSelected) selected.remove(file.absolutePath) else selected.add(file.absolutePath) }
                            ),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(fileIcon(file), null,
                                    tint = if (file.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Text(file.name, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (file.isDirectory) "Папка" else "${formatSize(file.length())} • ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(file.lastModified()))}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        val mode = dialog
        AlertDialog(
            onDismissRequest = { dialog = DialogMode.NONE },
            title = { Text(when (mode) { DialogMode.NEW_FOLDER -> "Новая папка"; DialogMode.RENAME -> "Переименовать"; DialogMode.ZIP -> "Создать ZIP"; DialogMode.UNZIP -> "Распаковать ZIP"; DialogMode.BROWSE_ARCHIVE -> "Содержимое архива"; else -> "" }) },
            text = {
                Column {
                    if (mode == DialogMode.NEW_FOLDER || mode == DialogMode.RENAME || mode == DialogMode.ZIP) {
                        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(if (mode == DialogMode.ZIP) "Имя архива" else "Название") }, singleLine = true)
                    }
                    if (mode == DialogMode.BROWSE_ARCHIVE) {
                        Text("${archiveHeaders.size} элементов", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                            archiveHeaders.forEach { header ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = header.fileName in archiveSelected, onCheckedChange = { checked ->
                                        if (checked) archiveSelected.add(header.fileName) else archiveSelected.remove(header.fileName)
                                    })
                                    Column(Modifier.weight(1f)) {
                                        Text(header.fileName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(if (header.isDirectory) "Папка" else formatSize(header.uncompressedSize), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (mode == DialogMode.ZIP || mode == DialogMode.UNZIP || mode == DialogMode.BROWSE_ARCHIVE) {
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(if (mode == DialogMode.ZIP) "Пароль AES-256 (необязательно)" else "Пароль архива (если нужен)") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    dialog = DialogMode.NONE
                    perform {
                        when (mode) {
                            DialogMode.NEW_FOLDER -> require(current.resolve(text.trim()).mkdir()) { "Не удалось создать папку" }
                            DialogMode.RENAME -> require(chosen.size == 1 && chosen.first().renameTo(File(current, text.trim()))) { "Не удалось переименовать" }
                            DialogMode.ZIP -> createZip(context, chosen, text.trim().let { if (it.endsWith(".zip", true)) it else "$it.zip" }, password)
                            DialogMode.UNZIP -> extractZip(context, chosen.firstOrNull() ?: error("Выберите архив"), current, password)
                            else -> Unit
                        }
                    }
                }) { Text("Выполнить") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { dialog = DialogMode.NONE }) { Text("Закрыть") } }
        )
    }
}

@Composable
private fun ActionItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) }, enabled = enabled, onClick = onClick)
}

private fun copyRecursively(source: File, targetDir: File) {
    val target = File(targetDir, source.name)
    if (source.isDirectory) {
        require(target.canonicalFile != source.canonicalFile) { "Нельзя копировать папку в саму себя" }
        require(target.mkdirs() || target.isDirectory) { "Не удалось создать ${target.name}" }
        source.listFiles()?.forEach { copyRecursively(it, target) }
    } else source.copyTo(target, overwrite = true)
}
private fun deleteRecursively(file: File) {
    if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
    require(!file.exists() || file.delete()) { "Не удалось удалить ${file.name}" }
}
private fun createZip(context: android.content.Context, files: List<File>, name: String, password: String) {
    require(files.isNotEmpty()) { "Выберите файлы для архива" }
    val target = File(files.first().parentFile, name)
    require(files.none { it.absoluteFile == target.absoluteFile }) { "Архив не может включать сам себя" }
    val params = ZipParameters().apply {
        compressionMethod = CompressionMethod.DEFLATE
        if (password.isNotEmpty()) { isEncryptFiles = true; encryptionMethod = EncryptionMethod.AES; aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256 }
    }
    val zip = if (password.isNotEmpty()) ZipFile(target, password.toCharArray()) else ZipFile(target)
    files.filter { it.isDirectory }.forEach { zip.addFolder(it, params) }
    files.filterNot { it.isDirectory }.takeIf { it.isNotEmpty() }?.let { zip.addFiles(it, params) }
}
private fun extractSelectedZipEntries(archive: File, entries: List<String>, destination: File, password: String) {
    require(entries.isNotEmpty()) { "Выберите элементы для распаковки" }
    val zip = if (password.isNotEmpty()) ZipFile(archive, password.toCharArray()) else ZipFile(archive)
    val root = destination.canonicalFile
    zip.fileHeaders.filter { it.fileName in entries }.forEach { header ->
        val output = File(root, header.fileName).canonicalFile
        require(output.path.startsWith(root.path + File.separator) || output == root) { "Архив содержит небезопасный путь" }
        if (header.isDirectory) require(output.mkdirs() || output.isDirectory) { "Не удалось создать ${output.name}" }
        else {
            require(output.parentFile?.let { it.mkdirs() || it.isDirectory } == true) { "Не удалось создать папку назначения" }
            zip.getInputStream(header).use { input -> output.outputStream().use { out -> input.copyTo(out) } }
        }
    }
}

private fun extractZip(context: android.content.Context, archive: File, destination: File, password: String) {
    val zip = if (password.isNotEmpty()) ZipFile(archive, password.toCharArray()) else ZipFile(archive)
    zip.extractAll(destination.absolutePath)
}
private fun fileIcon(file: File): androidx.compose.ui.graphics.vector.ImageVector {
    if (file.isDirectory) return Icons.Outlined.Folder
    return when (file.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "avif", "svg" -> Icons.Outlined.Image
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Outlined.Movie
        "mp3", "wav", "flac", "ogg", "m4a", "aac", "opus" -> Icons.Outlined.AudioFile
        "apk", "xapk", "apks" -> Icons.Outlined.Android
        "pdf" -> Icons.Outlined.PictureAsPdf
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso" -> Icons.Outlined.Archive
        else -> Icons.Outlined.InsertDriveFile
    }
}

private fun installApk(context: android.content.Context, file: File) {
    try {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"))
            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            Toast.makeText(context, "Разреши установку приложений для Material Files и снова открой APK", Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Не удалось открыть установщик: ${e.message ?: "ошибка"}", Toast.LENGTH_LONG).show()
    }
}

private fun openFile(context: android.content.Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { context.startActivity(intent) } catch (_: Exception) { Toast.makeText(context, "Нет приложения для открытия файла", Toast.LENGTH_SHORT).show() }
}
private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes Б"
    bytes < 1024L * 1024 -> "${bytes / 1024} КБ"
    bytes < 1024L * 1024L * 1024L -> "${bytes / (1024L * 1024L)} МБ"
    else -> "${bytes / (1024L * 1024L * 1024L)} ГБ"
}
