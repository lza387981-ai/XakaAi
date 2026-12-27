package com.xaka.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import com.xaka.ai.engine.*

private val Bg = Color(0xFF101018)
private val Panel = Color(0xFF1B1B29)
private val Purple = Color(0xFF9B78FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val chatsStore = ChatHistoryStore(this)
        val workspace = WorkspaceStore(this)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = Panel)) { XakaApp(chatsStore, workspace) } }
    }
}

@Composable
private fun XakaApp(store: ChatHistoryStore, workspace: WorkspaceStore) {
    var chats by remember { mutableStateOf(store.load()) }
    var activeId by remember { mutableStateOf(chats.first().id) }
    var input by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(false) }
    var showChats by remember { mutableStateOf(false) }
    val active = chats.firstOrNull { it.id == activeId } ?: chats.first()
    var projects by remember { mutableStateOf(workspace.projects()) }
    var newProject by remember { mutableStateOf("") }
    var selectedProject by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val ai = remember { LocalAiEngine(context) }
    var modelStatus by remember { mutableStateOf(ai.status()) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val messageListState = rememberLazyListState()

    val sendMessage: () -> Unit = {
        val prompt = input.trim()
        if (prompt.isNotEmpty() && !busy && !page && !showChats) {
            val targetChat = active
            val requestContext = store.buildContext(targetChat, prompt)
            targetChat.messages.add(ChatMessage("user", prompt))
            if (targetChat.title == "Новый чат") targetChat.title = prompt.take(28)
            targetChat.updatedAt = System.currentTimeMillis()
            store.save(chats)
            chats = chats.toList().toMutableList()
            input = ""
            busy = true
            scope.launch {
                val answer = withContext(Dispatchers.IO) {
                    try { ai.answer(requestContext) }
                    catch (e: Exception) { "Не удалось получить ответ: ${e.message ?: "ошибка локального движка"}. Проверь, что GGUF-модель загружена и движок llama.cpp доступен." }
                }
                targetChat.messages.add(ChatMessage("assistant", answer.ifBlank { "Модель вернула пустой ответ. Попробуй другой запрос или проверь выбранную GGUF-модель." }))
                targetChat.updatedAt = System.currentTimeMillis()
                store.save(chats)
                chats = chats.toList().toMutableList()
                busy = false
            }
        }
    }

    LaunchedEffect(active.id, active.messages.size, busy) {
        if (active.messages.isNotEmpty()) messageListState.animateScrollToItem(active.messages.lastIndex)
    }

    LaunchedEffect(Unit) {
        if (ai.hasModel()) {
            busy = true
            modelStatus = "Загружаю сохранённую модель…"
            val loaded = withContext(Dispatchers.IO) { runCatching { ai.load() }.getOrDefault(false) }
            modelStatus = if (loaded) "Qwen2.5 загружена • работает офлайн" else "Модель сохранена, но не загрузилась. Попробуй освободить память или импортировать модель поменьше."
            busy = false
        }
    }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            modelStatus = "Импорт модели…"
            try {
                val file = withContext(Dispatchers.IO) { ai.importModel(uri) }
                modelStatus = "Модель сохранена (${ai.modelSizeMb()} МБ). Загружаю…"
                val loaded = withContext(Dispatchers.IO) { ai.load() }
                modelStatus = if (loaded) "Модель загружена и готова" else "Файл сохранён, но движок не собран или модель не загрузилась"
            } catch (e: Exception) { modelStatus = e.message ?: "Ошибка импорта модели" }
            busy = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("XakaAI", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(if (page) "Локальные проекты" else active.title, color = Purple, style = MaterialTheme.typography.labelMedium)
                }
                Row {
                    if (!page) {
                        TextButton(enabled = !busy && !NativeLlama.isLoaded(), onClick = {
                            busy = true
                            modelStatus = "Подключаюсь к серверу модели…"
                            scope.launch {
                                try {
                                    if (!ai.hasModel()) {
                                        withContext(Dispatchers.IO) {
                                            ai.downloadRecommended { done, total ->
                                            scope.launch {
                                                val downloaded = done / (1024 * 1024)
                                                val size = if (total > 0) total / (1024 * 1024) else 986
                                                modelStatus = "Загрузка модели: $downloaded / $size МБ"
                                            }
                                        }
                                    }
                                    }
                                    modelStatus = "Загружаю модель в память…"
                                    val loaded = withContext(Dispatchers.IO) { ai.load() }
                                    modelStatus = if (loaded) "Qwen2.5 загружена • готова отвечать офлайн" else "Модель скачана, но не удалось загрузить. Возможно, мало свободной памяти."
                                } catch (e: Exception) {
                                    modelStatus = e.message ?: "Не удалось скачать модель"
                                }
                                busy = false
                            }
                        }) { Text(if (ai.hasModel()) "Загрузить ИИ" else "Скачать ИИ", color = Purple) }
                        TextButton(enabled = !busy, onClick = { modelPicker.launch(arrayOf("application/octet-stream", "*/*")) }) { Text("Импорт GGUF", color = Purple) }
                        if (NativeLlama.isLoaded()) TextButton(enabled = !busy, onClick = {
                            busy = true
                            scope.launch {
                                withContext(Dispatchers.IO) { ai.unload() }
                                modelStatus = "Модель выгружена — память освобождена"
                                busy = false
                            }
                        }) { Text("Выгрузить", color = Color.LightGray) }
                    }
                    IconButton(onClick = { page = !page; showChats = false }) { Icon(Icons.Default.FolderOpen, "Проекты", tint = Purple) }
                    if (!page) IconButton(onClick = { showChats = !showChats }) { Icon(Icons.Default.Add, "Новый чат", tint = Purple) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (page) {
                if (selectedProject == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Field(newProject, { newProject = it }, "Название проекта", Modifier.weight(1f))
                        IconButton(onClick = { if (workspace.createProject(newProject)) { projects = workspace.projects(); newProject = "" } }) { Icon(Icons.Default.Add, "Создать", tint = Purple) }
                    }
                    LazyColumn { items(projects) { name -> Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selectedProject = name }, colors = CardDefaults.cardColors(containerColor = Panel)) { Text(name, Modifier.padding(16.dp), color = Color.White) } } }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("‹  $selectedProject", Modifier.weight(1f).clickable { selectedProject = null }, color = Purple)
                        TextButton(onClick = { workspace.createEntry(selectedProject!!, "", "new-file.txt", false) }) { Text("+ Файл") }
                    }
                    val entries = workspace.entries(selectedProject!!)
                    LazyColumn { items(entries) { entry -> Text((if (entry.folder) "📁 " else "📄 ") + entry.name, Modifier.fillMaxWidth().padding(12.dp), color = Color.White) } }
                    Text("Файлы хранятся только на этом устройстве.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                if (showChats) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ваши чаты", color = Color.White)
                        TextButton(onClick = { val c = store.newChat(); chats = (chats + c).takeLast(50).toMutableList(); activeId = c.id; showChats = false; store.save(chats) }) { Text("+ Создать") }
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        items(chats, key = { it.id }) { chat ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Panel, RoundedCornerShape(12.dp)).clickable { activeId = chat.id; showChats = false }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(chat.title, Modifier.weight(1f), color = Color.White)
                                IconButton(onClick = { chats = chats.filterNot { it.id == chat.id }.ifEmpty { listOf(store.newChat()) }.toMutableList(); if (activeId == chat.id) activeId = chats.first().id; store.save(chats) }) { Icon(Icons.Default.Delete, "Удалить чат", tint = Color.LightGray) }
                            }
                        }
                    }
                } else {
                    Text(modelStatus, color = Color.Gray, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
                    LazyColumn(Modifier.weight(1f), state = messageListState, reverseLayout = false) {
                        items(active.messages) { msg ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(if (msg.role == "user") Color(0xFF29223B) else Panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
                                Text(if (msg.role == "user") "Вы" else "XakaAI", color = Purple, style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.height(4.dp)); Text(msg.text, color = Color.White)
                            }
                        }
                        if (active.messages.isEmpty()) item { Text("Привет! Это восстановленная оболочка XakaAI. Чаты изолированы друг от друга.", color = Color.LightGray, modifier = Modifier.padding(12.dp)) }
                    }
                    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Field(input, { input = it }, "Напишите сообщение…", Modifier.weight(1f), onSend = sendMessage)
                        IconButton(enabled = !busy, onClick = sendMessage) { Icon(Icons.Default.Send, "Отправить", tint = Purple) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(if (busy) "XakaAI • ОБРАБОТКА…" else "OFFLINE • UNIVERSAL • ALPHA 13", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Field(value: String, onValue: (String) -> Unit, hint: String, modifier: Modifier = Modifier, onSend: (() -> Unit)? = null) {
    Box(modifier.padding(vertical = 8.dp)) {
        if (value.isEmpty()) Text(hint, color = Color.Gray)
        BasicTextField(value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = if (onSend != null) ImeAction.Send else ImeAction.Done), keyboardActions = KeyboardActions(onSend = { onSend?.invoke() }))
    }
}
