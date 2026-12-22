package com.localtask.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.localtask.app.core.Section
import com.localtask.app.data.Project
import com.localtask.app.data.SubStep
import com.localtask.app.data.Task

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text,
        Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
        color = color,
        style = MaterialTheme.typography.labelSmall,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRow(
    task: Task,
    steps: List<SubStep>,
    project: Project?,
    today: Long,
    autoMove: Boolean,
    onComplete: () -> Unit,
    onEdit: () -> Unit,
    onToggleStep: (SubStep) -> Unit,
) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(end = 12.dp, top = 2.dp, bottom = 6.dp)) {
        Checkbox(checked = false, onCheckedChange = { onComplete() })
        Column(Modifier.weight(1f).padding(top = 12.dp)) {
            Text(task.title, style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Pill(task.priority.label(), task.priority.color())
                if (task.section == Section.PENDING) {
                    val days = (today - (task.pendingSince ?: task.dueDate)).coerceAtLeast(0)
                    Pill("Pending $days ${if (days == 1L) "day" else "days"} • Overdue", Amber)
                }
                if (task.section == Section.FUTURE) Pill("Future • ${formatDay(task.dueDate)}", Indigo)
                if (task.recurrenceRule != null) {
                    Pill(if (task.recurrenceRule == "WEEKLY") "🔁 Weekly" else "🔁 Monthly", Color.Gray)
                }
                if (steps.isNotEmpty()) Pill("${steps.count { it.isCompleted }}/${steps.size}", Color.Gray)
                if (project != null) Pill("📁 ${project.title}", Color(project.color))
                task.tags.split(',', ' ').filter { it.isNotBlank() }.forEach { Pill("#${it.removePrefix("#")}", Color.Gray) }
            }
            if (task.section == Section.TODAY && autoMove) {
                Text("🔄 Moves to Pending if incomplete tonight", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }
            if (!expanded && steps.isNotEmpty()) {
                Text(steps.joinToString(" • ") { "⬦ ${it.title}" }, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            if (expanded) {
                steps.forEach { step ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = step.isCompleted, onCheckedChange = { onToggleStep(step) })
                        Text(step.title, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (task.description.isNotBlank()) MarkdownText(task.description)
                TextButton(onClick = onEdit) { Text("Edit") }
            }
        }
    }
    HorizontalDivider(Modifier.padding(start = 48.dp))
}
