package com.localtask.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.localtask.app.LocalTaskApp
import com.localtask.app.core.Rules
import com.localtask.app.core.Section
import com.localtask.app.data.Area
import com.localtask.app.data.Backup
import com.localtask.app.data.Project
import com.localtask.app.data.SubStep
import com.localtask.app.data.Task
import com.localtask.app.data.TaskDraft
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface View {
    data object Today : View
    data object Upcoming : View
    data object All : View
    data class OfArea(val id: Long) : View
    data class OfProject(val id: Long) : View
}

data class Data(
    val tasks: List<Task> = emptyList(),
    val steps: Map<Long, List<SubStep>> = emptyMap(),
    val projects: List<Project> = emptyList(),
    val areas: List<Area> = emptyList(),
) {
    val active get() = tasks.filter { !it.isDeleted }
    val bin get() = tasks.filter { it.isDeleted }.sortedByDescending { it.deletedAt }

    fun visible(view: View, query: String): List<Task> {
        val byId = projects.associateBy { it.id }
        return active.filter { t ->
            // Search is global, whichever list is open.
            val inView = query.isNotBlank() || when (view) {
                View.Today -> t.section != Section.FUTURE
                View.Upcoming -> t.section == Section.FUTURE
                View.All -> true
                is View.OfArea -> t.areaId == view.id || byId[t.projectId]?.areaId == view.id
                is View.OfProject -> t.projectId == view.id
            }
            inView && Rules.matches(query, t.title, t.description, t.tags, byId[t.projectId]?.title)
        }.sortedWith(compareBy<Task>({ it.priority }, { it.dueDate }, { it.createdAt }))
    }
}

data class Message(val text: String, val undoTaskId: Long? = null)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as LocalTaskApp).repository
    val backup = Backup(app, repo)

    val data = combine(repo.tasks, repo.subSteps, repo.projects, repo.areas) { tasks, steps, projects, areas ->
        Data(tasks, steps.groupBy { it.taskId }, projects, areas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Data())

    val autoMove = repo.settings.autoMove
    val retentionDays = repo.settings.retentionDays
    val today = MutableStateFlow(repo.today())
    val view = MutableStateFlow<View>(View.Today)
    val query = MutableStateFlow("")

    private val messageChannel = Channel<Message>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    init { launchSafely { repo.runMaintenance() } }

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                messageChannel.send(Message("Something went wrong: ${e.message}"))
            }
        }
    }

    fun checkDate() {
        if (today.value != repo.today()) {
            today.value = repo.today()
            launchSafely { repo.runMaintenance() }
        }
    }

    fun save(draft: TaskDraft) = launchSafely { repo.save(draft) }
    fun complete(id: Long) = launchSafely {
        repo.complete(id)
        messageChannel.send(Message("Task moved to Bin.", id))
    }
    fun restore(id: Long) = launchSafely { repo.restore(id) }
    fun toggleStep(step: SubStep) = launchSafely { repo.toggleStep(step) }
    fun addArea(title: String, icon: String) = launchSafely { repo.addArea(title, icon) }
    fun addProject(title: String, areaId: Long?) = launchSafely { repo.addProject(title, areaId) }
    fun deleteArea(id: Long) = launchSafely { view.value = View.Today; repo.deleteArea(id) }
    fun deleteProject(id: Long) = launchSafely { view.value = View.Today; repo.deleteProject(id) }

    fun setAutoMove(value: Boolean) = launchSafely {
        repo.settings.setAutoMove(value)
        repo.runMaintenance()
    }
    fun setRetentionDays(value: Int) = launchSafely {
        repo.settings.setRetentionDays(value)
        repo.runMaintenance()
    }

    fun quickBackup() = launchSafely {
        val name = backup.backupToDownloads()
        messageChannel.send(Message("Saved Downloads/$name"))
    }
    fun export(uri: Uri, csv: Boolean) = launchSafely {
        backup.write(uri, if (csv) backup.toCsv() else backup.toJson())
        messageChannel.send(Message("Export saved"))
    }
    fun import(uri: Uri) = launchSafely {
        backup.importJson(backup.read(uri))
        view.value = View.Today
        messageChannel.send(Message("Backup restored"))
    }
}
