package com.localtask.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.localtask.app.core.Section
import com.localtask.app.data.Task
import com.localtask.app.work.FocusTimer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(vm: MainViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val view by vm.view.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val autoMove by vm.autoMove.collectAsStateWithLifecycle()

    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // null = composer closed, 0 = new task, otherwise the id being edited.
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) vm.export(it, csv = false)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        if (it != null) vm.export(it, csv = true)
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) vm.import(it)
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { message ->
            // Launched separately so a newer message replaces the current one at once.
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(
                    message.text,
                    actionLabel = if (message.undoTaskId != null) "Undo" else null,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) message.undoTaskId?.let(vm::restore)
            }
        }
    }

    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            AppDrawer(
                vm = vm,
                data = data,
                selected = view,
                onSelect = {
                    vm.view.value = it
                    vm.query.value = ""
                    scope.launch { drawer.close() }
                },
                onExport = { exportJson.launch(vm.backup.fileName("json")) },
            )
        },
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { editing = 0L },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Add Task") },
                )
            },
            topBar = {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Open menu") }
                        OutlinedTextField(
                            value = query,
                            onValueChange = { vm.query.value = it },
                            placeholder = { Text("Search tasks, tags, projects...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = vm::quickBackup) { Icon(Icons.Default.SaveAlt, "Backup to disk") }
                        Column {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Export JSON") }, onClick = {
                                    menu = false; exportJson.launch(vm.backup.fileName("json"))
                                })
                                DropdownMenuItem(text = { Text("Export CSV") }, onClick = {
                                    menu = false; exportCsv.launch(vm.backup.fileName("csv"))
                                })
                                DropdownMenuItem(text = { Text("Import JSON backup") }, onClick = {
                                    menu = false; confirmImport = true
                                })
                            }
                        }
                    }
                    FocusBar()
                    HorizontalDivider()
                }
            },
        ) { padding ->
            val tasks = data.visible(view, query)
            val pending = tasks.filter { it.section == Section.PENDING }
            val todays = tasks.filter { it.section == Section.TODAY }
            val future = tasks.filter { it.section == Section.FUTURE }.sortedBy { it.dueDate }

            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                fun LazyListScope.taskRows(list: List<Task>) = items(list, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        steps = data.steps[task.id].orEmpty(),
                        project = data.projects.find { it.id == task.projectId },
                        today = today,
                        autoMove = autoMove,
                        onComplete = { vm.complete(task.id) },
                        onEdit = { editing = task.id },
                        onToggleStep = vm::toggleStep,
                    )
                }

                if (pending.isNotEmpty()) {
                    item(key = "h-pending") { SectionHeader("⚠️ Pending from Long Time (Backlog)", Amber) }
                    taskRows(pending)
                }
                if (view != View.Upcoming || query.isNotBlank()) {
                    item(key = "h-today") {
                        SectionHeader("☀️ Today's Tasks", MaterialTheme.colorScheme.primary)
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🔄 Auto-move uncompleted to Pending", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = autoMove, onCheckedChange = vm::setAutoMove)
                        }
                    }
                    taskRows(todays.filter { !it.thisEvening })
                    val evening = todays.filter { it.thisEvening }
                    if (evening.isNotEmpty()) {
                        item(key = "h-evening") { SectionHeader("🌙 This Evening", Color.Gray) }
                        taskRows(evening)
                    }
                }
                if (future.isNotEmpty()) {
                    item(key = "h-future") { SectionHeader("🔮 Preparing for Future Tasks", Indigo) }
                    taskRows(future)
                }
                if (tasks.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            if (query.isBlank()) "Nothing here. Tap Add Task." else "No matching tasks.",
                            Modifier.padding(24.dp),
                        )
                    }
                }
            }
        }
    }

    editing?.let { id ->
        val task = data.tasks.find { it.id == id }
        if (id == 0L || task != null) {
            TaskComposer(
                existing = task,
                existingSteps = data.steps[id].orEmpty(),
                view = view,
                data = data,
                today = today,
                onDismiss = { editing = null },
                onSave = { vm.save(it); editing = null },
            )
        }
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Replace all data?") },
            text = { Text("Importing deletes the current tasks, projects and areas, then loads the backup.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importJson.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                }) { Text("Choose file") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionHeader(text: String, color: Color) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        color = color,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun FocusBar() {
    val context = LocalContext.current
    var remaining by remember { mutableLongStateOf(FocusTimer.remaining(context)) }
    var running by remember { mutableStateOf(FocusTimer.isRunning(context)) }
    val refresh = {
        remaining = FocusTimer.remaining(context)
        running = FocusTimer.isRunning(context)
    }
    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            delay(500)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        FocusTimer.start(context)
        refresh()
    }
    val seconds = (remaining + 999) / 1000
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("⏱️ Focus: %02d:%02d".format(seconds / 60, seconds % 60), Modifier.weight(1f))
        IconButton(onClick = {
            when {
                running -> FocusTimer.pause(context)
                Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> FocusTimer.start(context)
            }
            refresh()
        }) {
            Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, if (running) "Pause" else "Start")
        }
        IconButton(onClick = { FocusTimer.reset(context); refresh() }) { Icon(Icons.Default.Refresh, "Reset") }
    }
}
