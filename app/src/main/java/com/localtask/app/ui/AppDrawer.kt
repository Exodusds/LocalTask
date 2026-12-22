package com.localtask.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.localtask.app.core.Section
import com.localtask.app.data.Project

/** areaId is only used when adding a project; isArea picks which dialog is shown. */
private data class NewItem(val isArea: Boolean, val areaId: Long? = null)

@Composable
fun AppDrawer(
    vm: MainViewModel,
    data: Data,
    selected: View,
    onSelect: (View) -> Unit,
    onExport: () -> Unit,
) {
    val retention by vm.retentionDays.collectAsStateWithLifecycle()
    var binOpen by rememberSaveable { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var adding by remember { mutableStateOf<NewItem?>(null) }
    var deleting by remember { mutableStateOf<View?>(null) }
    val active = data.active
    val size = remember(data) { vm.backup.storageBytes() / 1024 }

    @Composable
    fun nav(label: String, view: View, count: Int? = null) {
        NavigationDrawerItem(
            label = { Text(label) },
            selected = selected == view,
            onClick = { onSelect(view) },
            badge = { if (count != null) Text("$count") },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }

    @Composable
    fun projectRow(project: Project) {
        val all = data.tasks.filter { it.projectId == project.id }
        val done = all.count { it.isDeleted }
        val filled = if (all.isEmpty()) 0 else done * 4 / all.size
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                nav("📁 ${project.title}  ${"●".repeat(filled)}${"○".repeat(4 - filled)}", View.OfProject(project.id))
            }
            IconButton(onClick = { deleting = View.OfProject(project.id) }) { Icon(Icons.Default.Close, "Delete project") }
        }
    }

    ModalDrawerSheet {
        LazyColumn {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text("✅ LocalTask", style = MaterialTheme.typography.titleLarge)
                    Text("🔒 Local Only · No Cloud", color = MaterialTheme.colorScheme.primary)
                    Text("Local Storage: ~$size KB used • 100% Offline", style = MaterialTheme.typography.labelSmall)
                }
                nav("☀️ Today", View.Today, active.count { it.section == Section.TODAY })
                nav("🔮 Upcoming / Plan", View.Upcoming, active.count { it.section == Section.FUTURE })
                nav("🗂️ All Tasks", View.All, active.size)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
            items(data.areas, key = { "a${it.id}" }) { area ->
                val open = area.id !in collapsed
                Column {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { collapsed = if (open) collapsed + area.id else collapsed - area.id }) {
                            Text(if (open) "▾" else "▸")
                        }
                        Text(
                            "${area.icon} ${area.title}",
                            Modifier.weight(1f).clickable { onSelect(View.OfArea(area.id)) }.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(onClick = { adding = NewItem(false, area.id) }) { Text("+") }
                        IconButton(onClick = { deleting = View.OfArea(area.id) }) { Icon(Icons.Default.Close, "Delete area") }
                    }
                    if (open) data.projects.filter { it.areaId == area.id }.forEach { projectRow(it) }
                }
            }
            items(data.projects.filter { it.areaId == null }, key = { "p${it.id}" }) { projectRow(it) }
            item {
                Row(Modifier.padding(horizontal = 16.dp)) {
                    TextButton(onClick = { adding = NewItem(true) }) { Text("+ Area") }
                    TextButton(onClick = { adding = NewItem(false) }) { Text("+ Project") }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("🗑️ Bin (${data.bin.size})  ${if (binOpen) "▾" else "▸"}") },
                    selected = false,
                    onClick = { binOpen = !binOpen },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                if (binOpen) {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Text("Delete permanently after", style = MaterialTheme.typography.labelSmall)
                        Row {
                            listOf(7 to "7d", 30 to "30d", 90 to "90d", 0 to "Never").forEach { (days, label) ->
                                FilterChip(
                                    selected = retention == days,
                                    onClick = { vm.setRetentionDays(days) },
                                    label = { Text(label) },
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (binOpen) {
                items(data.bin, key = { "b${it.id}" }) { task ->
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(task.title, Modifier.weight(1f), maxLines = 2)
                        TextButton(onClick = { vm.restore(task.id) }) {
                            Icon(Icons.AutoMirrored.Filled.Undo, null)
                            Text(" Restore")
                        }
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                TextButton(onClick = onExport, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("↓ Backup & Export")
                }
            }
        }
    }

    adding?.let { item ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = null },
            title = { Text(if (item.isArea) "New area" else "New project") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    if (item.isArea) vm.addArea(name.trim(), "📂") else vm.addProject(name.trim(), item.areaId)
                    adding = null
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = null }) { Text("Cancel") } },
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(if (target is View.OfArea) "Delete this area?" else "Delete this project?") },
            text = { Text("Its tasks are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        is View.OfArea -> vm.deleteArea(target.id)
                        is View.OfProject -> vm.deleteProject(target.id)
                        else -> Unit
                    }
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}
