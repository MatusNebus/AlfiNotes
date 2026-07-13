package sk.alfi.alfinotes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import sk.alfi.alfinotes.data.LocalTask

private val Dark = Color(0xFF05080A)
private val Panel = Color(0xFF101820)
private val Cyan = Color(0xFF00797F)

@Composable
fun AlfiNotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.darkColorScheme(
            primary = Cyan,
            surface = Dark,
            background = Dark,
            secondary = Color(0xFF85F4FF),
        ),
        content = content,
    )
}

@Composable
fun AlfiNotesScreen(model: MainViewModel) {
    val tasks by model.tasks.collectAsState()
    val notes by model.notes.collectAsState()
    val settings by model.settings.collectAsState()
    val settingsMessage by model.settingsMessage.collectAsState()
    val syncState by model.syncState.collectAsState()
    val outboxCount by model.outboxCount.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    val syncMessage: String? = when {
        syncState.syncing -> "Syncing..."
        syncState.message != null -> syncState.message.orEmpty()
        outboxCount > 0 -> "Not synced: $outboxCount items"
        else -> null
    }

    Scaffold(
        containerColor = Dark,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                syncMessage?.let {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            it,
                            color = if (syncState.error) Color(0xFFFFD1D1) else Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (syncState.error) {
                            TextButton(onClick = model::clearSyncMessage) {
                                Text("OK")
                            }
                        }
                    }
                }
                FloatingActionButton(
                    onClick = {
                        if (!syncState.syncing) {
                            model.sync()
                        }
                    },
                    containerColor = Cyan,
                    contentColor = Color.Black,
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("Sync", modifier = Modifier.padding(horizontal = 12.dp))
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("AlfiNotes", style = MaterialTheme.typography.headlineMedium, color = Cyan, modifier = Modifier.weight(1f))
                TextButton(onClick = { showSettings = !showSettings }) {
                    Text(if (showSettings) "Tasks" else "⚙", style = MaterialTheme.typography.titleLarge, color = Cyan)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (showSettings) {
                SettingsPane(settings = settings, message = settingsMessage, onSave = model::saveSettings)
            } else {
                TabRow(selectedTabIndex = tab, containerColor = Dark, contentColor = Cyan) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Tasks") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Notes") })
                }
                Spacer(Modifier.height(12.dp))
                when (tab) {
                    0 -> TaskPane(
                        tasks = tasks,
                        onAdd = model::addTask,
                        onDoneChange = model::setTaskDone,
                    )

                    else -> NotePane(
                        notes = notes.map { note -> (note.title ?: "Note") to note.text },
                        onAdd = model::addNote,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskPane(tasks: List<LocalTask>, onAdd: (String) -> Unit, onDoneChange: (Long, Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    val activeTasks = tasks.filter { !it.done }
    val doneTasks = tasks.filter { it.done }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Quick task") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            Button(onClick = {
                onAdd(text)
                text = ""
            }) {
                Text("Add")
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Active", color = Cyan, style = MaterialTheme.typography.titleMedium)
            }
            if (activeTasks.isEmpty()) {
                item {
                    Text("No active tasks", color = Color.White)
                }
            }
            items(activeTasks, key = { it.id }) { task ->
                TaskRow(task = task, onDoneChange = onDoneChange)
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text("Done", color = Cyan, style = MaterialTheme.typography.titleMedium)
            }
            if (doneTasks.isEmpty()) {
                item {
                    Text("No done tasks", color = Color.White)
                }
            }
            items(doneTasks, key = { it.id }) { task ->
                TaskRow(task = task, onDoneChange = onDoneChange)
            }
        }
    }
}

@Composable
private fun TaskRow(task: LocalTask, onDoneChange: (Long, Boolean) -> Unit) {
    val contentColor = if (task.done) Color.White.copy(alpha = 0.45f) else Color.White
    val cardColor = if (task.done) Panel.copy(alpha = 0.62f) else Panel
    Surface(color = cardColor, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(checked = task.done, onCheckedChange = { onDoneChange(task.id, it) })
            Text(
                if (task.synced) task.text else "${task.text} *",
                modifier = Modifier.weight(1f),
                color = contentColor,
            )
        }
    }
}

@Composable
private fun NotePane(notes: List<Pair<String, String>>, onAdd: (String?, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    fun addNote() {
        onAdd(title, text)
        title = ""
        text = ""
    }

    Column {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Quick note") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addNote() }),
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { addNote() }) {
            Text("Add note")
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notes) { note ->
                Surface(color = Panel, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(note.first, color = Cyan, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(note.second, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPane(settings: SettingsState, message: String?, onSave: (String, String) -> Unit) {
    var serverUrl by remember { mutableStateOf(settings.serverUrl) }
    var token by remember { mutableStateOf(settings.token) }

    LaunchedEffect(settings) {
        serverUrl = settings.serverUrl
        token = settings.token
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sync settings", color = Cyan, style = MaterialTheme.typography.titleMedium)
        Text("For first testing, I will give you the URL and token here in Telegram.", color = Color.White)
        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("Server URL") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("Token") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(
            onClick = { onSave(serverUrl, token) },
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color.Black),
        ) {
            Text("Save settings")
        }
        if (message != null) {
            Text(message, color = Color.White)
        }
    }
}
