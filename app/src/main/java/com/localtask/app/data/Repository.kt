package com.localtask.app.data

import android.content.Context
import androidx.room.withTransaction
import com.localtask.app.core.Placement
import com.localtask.app.core.Rules
import com.localtask.app.core.Section
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _autoMove = MutableStateFlow(prefs.getBoolean("auto_move_to_pending", true))
    private val _retention = MutableStateFlow(prefs.getInt("bin_retention_days", 30))
    val autoMove: StateFlow<Boolean> = _autoMove
    val retentionDays: StateFlow<Int> = _retention

    fun setAutoMove(value: Boolean) {
        prefs.edit().putBoolean("auto_move_to_pending", value).apply()
        _autoMove.value = value
    }

    fun setRetentionDays(value: Int) {
        prefs.edit().putInt("bin_retention_days", value).apply()
        _retention.value = value
    }
}

/** What the composer collects. `repeat` is null, "WEEKLY" or "MONTHLY". */
data class TaskDraft(
    val task: Task,
    val repeat: String?,
    val steps: List<SubStep>,
)

class Repository(val db: AppDatabase, val settings: Settings) {
    private val dao = db.dao()

    val tasks = dao.observeTasks()
    val subSteps = dao.observeSubSteps()
    val projects = dao.observeProjects()
    val areas = dao.observeAreas()

    fun today(): Long = LocalDate.now().toEpochDay()

    /** Rollover plus Bin pruning. Runs at midnight, on app start and when the date changes. */
    suspend fun runMaintenance() = db.withTransaction {
        val today = today()
        val now = System.currentTimeMillis()
        for (task in dao.tasks()) {
            if (task.isDeleted) {
                if (Rules.shouldPrune(task.deletedAt, now, settings.retentionDays.value)) dao.deleteTask(task.id)
                continue
            }
            val old = Placement(task.section, task.pendingSince)
            val new = Rules.rollover(old, task.dueDate, today, settings.autoMove.value)
            if (new != old) {
                val evening = task.thisEvening && new.section == Section.TODAY
                dao.update(task.copy(section = new.section, pendingSince = new.pendingSince, thisEvening = evening))
            }
        }
    }

    suspend fun save(draft: TaskDraft) = db.withTransaction {
        val input = draft.task
        val existing = if (input.id == 0L) null else dao.task(input.id)
        val dateChanged = existing == null || existing.dueDate != input.dueDate
        val placement = if (dateChanged) Rules.placementFor(input.dueDate, today())
        else Placement(existing!!.section, existing.pendingSince)
        val rule = when (draft.repeat) {
            "WEEKLY" -> "WEEKLY"
            "MONTHLY" -> if (!dateChanged && existing?.recurrenceRule?.startsWith("MONTHLY") == true) {
                existing.recurrenceRule
            } else Rules.monthlyRule(input.dueDate)
            else -> null
        }
        val now = System.currentTimeMillis()
        val task = input.copy(
            section = placement.section,
            pendingSince = placement.pendingSince,
            thisEvening = input.thisEvening && placement.section == Section.TODAY,
            recurrenceRule = rule,
            createdAt = existing?.createdAt ?: now,
            updatedAt = if (existing == null) now else maxOf(now, existing.createdAt + 1),
        )
        val id = if (existing == null) dao.insert(task) else task.id.also { dao.update(task) }
        dao.deleteSubStepsOf(id)
        draft.steps.filter { it.title.isNotBlank() }.forEach { dao.insert(it.copy(id = 0, taskId = id)) }
    }

    /** Checking a task: move it to the Bin and schedule the next repeat. */
    suspend fun complete(id: Long) = db.withTransaction {
        val task = dao.task(id) ?: return@withTransaction
        if (task.isDeleted) return@withTransaction
        val today = today()
        val now = System.currentTimeMillis()
        val spawned = Rules.nextOccurrence(task.recurrenceRule, task.dueDate, today)?.let { due ->
            val placement = Rules.placementFor(due, today)
            val newId = dao.insert(
                task.copy(
                    id = 0, dueDate = due, section = placement.section, pendingSince = null,
                    createdAt = now, updatedAt = now, spawnedId = null,
                )
            )
            dao.subStepsOf(id).forEach { dao.insert(it.copy(id = 0, taskId = newId, isCompleted = false)) }
            newId
        }
        dao.update(task.copy(isDeleted = true, deletedAt = now, spawnedId = spawned))
    }

    /**
     * Restore from the Bin to the original section. An untouched next repeat is removed.
     * If that repeat was already edited or completed, the restored copy becomes a one-off.
     */
    suspend fun restore(id: Long) = db.withTransaction {
        val task = dao.task(id) ?: return@withTransaction
        var rule = task.recurrenceRule
        task.spawnedId?.let { spawnedId ->
            val next = dao.task(spawnedId)
            if (next != null && !next.isDeleted && next.updatedAt == next.createdAt) dao.deleteTask(spawnedId)
            else rule = null
        }
        dao.update(task.copy(isDeleted = false, deletedAt = null, spawnedId = null, recurrenceRule = rule))
        runMaintenance()
    }

    suspend fun toggleStep(step: SubStep) = db.withTransaction {
        dao.update(step.copy(isCompleted = !step.isCompleted))
        dao.task(step.taskId)?.let {
            dao.update(it.copy(updatedAt = maxOf(System.currentTimeMillis(), it.createdAt + 1)))
        }
    }

    suspend fun addArea(title: String, icon: String) { dao.insert(Area(title = title, icon = icon)) }
    suspend fun addProject(title: String, areaId: Long?) { dao.insert(Project(title = title, areaId = areaId)) }

    suspend fun deleteProject(id: Long) = db.withTransaction {
        dao.detachProject(id)
        dao.deleteProject(id)
    }

    suspend fun deleteArea(id: Long) = db.withTransaction {
        dao.detachAreaTasks(id)
        dao.detachAreaProjects(id)
        dao.deleteArea(id)
    }
}
