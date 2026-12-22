package com.localtask.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.localtask.app.core.Priority
import com.localtask.app.data.SubStep
import com.localtask.app.data.Task
import com.localtask.app.data.TaskDraft

private const val DAY_MILLIS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskComposer(
    existing: Task?,
    existingSteps: List<SubStep>,
    view: View,
    data: Data,
    today: Long,
    onDismiss: () -> Unit,
    onSave: (TaskDraft) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(existing?.description ?: "") }
    var tags by rememberSaveable { mutableStateOf(existing?.tags ?: "") }
    var priority by rememberSaveable { mutableStateOf(existing?.priority ?: Priority.NORMAL) }
    var due by rememberSaveable {
        mutableStateOf(existing?.dueDate ?: if (view == View.Upcoming) today + 1 else today)
    }
    var evening by rememberSaveable { mutableStateOf(existing?.thisEvening ?: false) }
    var repeat by rememberSaveable { mutableStateOf(existing?.recurrenceRule?.substringBefore(':')) }
    var projectId by rememberSaveable {
        mutableStateOf(if (existing != null) existing.projectId else (view as? View.OfProject)?.id)
    }
    var areaId by rememberSaveable {
        mutableStateOf(if (existing != null) existing.areaId else (view as? View.OfArea)?.id)
    }
    // One sub-step per line. A line matching an old step keeps its tick.
    var steps by rememberSaveable { mutableStateOf(existingSteps.joinToString("\n") { it.title }) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickPlace by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Task") })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.forEach {
                    FilterChip(selected = priority == it, onClick = { priority = it }, label = { Text(it.label()) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = due == today, onClick = { due = today }, label = { Text("Today") })
                FilterChip(selected = due == today + 1, onClick = { due = today + 1; evening = false }, label = { Text("Tomorrow") })
                FilterChip(
                    selected = due != today && due != today + 1,
                    onClick = { pickDate = true },
                    label = { Text(if (due == today || due == today + 1) "Pick date" else formatDay(due)) },
                )
                FilterChip(selected = evening, onClick = { evening = !evening; if (evening) due = today }, label = { Text("🌙 This Evening") })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "No repeat", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (value, label) ->
                    FilterChip(selected = repeat == value, onClick = { repeat = value }, label = { Text(label) })
                }
            }
            Column {
                val project = data.projects.find { it.id == projectId }
                val area = data.areas.find { it.id == areaId }
                OutlinedButton(onClick = { pickPlace = true }) {
                    Text(project?.let { "📁 ${it.title}" } ?: area?.let { "${it.icon} ${it.title}" } ?: "No project or area")
                }
                DropdownMenu(expanded = pickPlace, onDismissRequest = { pickPlace = false }) {
                    DropdownMenuItem(text = { Text("None") }, onClick = { projectId = null; areaId = null; pickPlace = false })
                    data.areas.forEach { a ->
                        DropdownMenuItem(text = { Text("${a.icon} ${a.title}") }, onClick = { areaId = a.id; projectId = null; pickPlace = false })
                    }
                    data.projects.forEach { p ->
                        DropdownMenuItem(text = { Text("📁 ${p.title}") }, onClick = { projectId = p.id; areaId = p.areaId; pickPlace = false })
                    }
                }
            }
            OutlinedTextField(tags, { tags = it }, Modifier.fillMaxWidth(), label = { Text("Tags (comma separated)") }, singleLine = true)
            OutlinedTextField(steps, { steps = it }, Modifier.fillMaxWidth(), label = { Text("Sub-steps (one per line)") }, minLines = 2)
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes (Markdown)") }, minLines = 3)
            Button(
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val unused = existingSteps.toMutableList()
                    val newSteps = steps.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
                        val old = unused.firstOrNull { it.title == line }?.also { unused.remove(it) }
                        SubStep(taskId = 0, title = line, isCompleted = old?.isCompleted ?: false)
                    }
                    val base = existing ?: Task(title = "", createdAt = 0, updatedAt = 0, dueDate = due)
                    onSave(
                        TaskDraft(
                            base.copy(
                                title = title.trim(), description = notes, tags = tags, priority = priority,
                                dueDate = due, thisEvening = evening, projectId = projectId, areaId = areaId,
                            ),
                            repeat,
                            newSteps,
                        )
                    )
                },
            ) { Text(if (existing == null) "Add task" else "Save") }
        }
    }

    if (pickDate) {
        // The date picker works in UTC milliseconds, which maps directly to epoch days.
        val state = rememberDatePickerState(initialSelectedDateMillis = due * DAY_MILLIS)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        due = it / DAY_MILLIS
                        if (due != today) evening = false
                    }
                    pickDate = false
                }) { Text("OK") }
            },
        ) { DatePicker(state) }
    }
}
