package com.localtask.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.room.withTransaction
import com.localtask.app.core.Priority
import com.localtask.app.core.Rules
import com.localtask.app.core.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class Backup(private val context: Context, private val repo: Repository) {
    private val dao = repo.db.dao()

    fun fileName(extension: String): String =
        "localtask-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "." + extension

    suspend fun toJson(): String = repo.db.withTransaction {
        JSONObject()
            .put("version", 1)
            .put("areas", JSONArray(dao.areas().map {
                JSONObject().put("id", it.id).put("title", it.title).put("icon", it.icon)
            }))
            .put("projects", JSONArray(dao.projects().map {
                JSONObject().put("id", it.id).put("title", it.title).putOpt("area_id", it.areaId).put("color", it.color)
            }))
            .put("tasks", JSONArray(dao.tasks().map { t ->
                JSONObject()
                    .put("id", t.id).put("title", t.title).put("description", t.description).put("tags", t.tags)
                    .put("created_at", t.createdAt).put("updated_at", t.updatedAt).put("due_date", t.dueDate)
                    .put("priority", t.priority.name).put("section", t.section.name)
                    .putOpt("pending_since_date", t.pendingSince).put("this_evening", t.thisEvening)
                    .put("is_deleted", t.isDeleted).putOpt("deleted_at", t.deletedAt)
                    .putOpt("project_id", t.projectId).putOpt("area_id", t.areaId)
                    .putOpt("recurrence_rule", t.recurrenceRule).putOpt("spawned_id", t.spawnedId)
            }))
            .put("sub_steps", JSONArray(dao.subSteps().map {
                JSONObject().put("id", it.id).put("task_id", it.taskId).put("title", it.title).put("is_completed", it.isCompleted)
            }))
            .toString(2)
    }

    suspend fun toCsv(): String {
        val projects = dao.projects().associate { it.id to it.title }
        val header = "title,description,tags,priority,section,due_date,project,in_bin"
        val rows = dao.tasks().map { t ->
            listOf(
                t.title, t.description, t.tags, t.priority.name, t.section.name,
                LocalDate.ofEpochDay(t.dueDate).toString(), projects[t.projectId], t.isDeleted,
            ).joinToString(",") { Rules.csvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\r\n")
    }

    /** Replaces all data. The whole file is parsed before anything is deleted. */
    suspend fun importJson(text: String) {
        val root = JSONObject(text)
        require(root.getInt("version") == 1) { "Unsupported backup version" }
        val areas = root.getJSONArray("areas").objects().map {
            Area(it.getLong("id"), it.getString("title"), it.getString("icon"))
        }
        val projects = root.getJSONArray("projects").objects().map {
            Project(it.getLong("id"), it.getString("title"), it.longOrNull("area_id"), it.getInt("color"))
        }
        val tasks = root.getJSONArray("tasks").objects().map {
            Task(
                id = it.getLong("id"),
                title = it.getString("title"),
                description = it.getString("description"),
                tags = it.getString("tags"),
                createdAt = it.getLong("created_at"),
                updatedAt = it.getLong("updated_at"),
                dueDate = it.getLong("due_date"),
                priority = Priority.valueOf(it.getString("priority")),
                section = Section.valueOf(it.getString("section")),
                pendingSince = it.longOrNull("pending_since_date"),
                thisEvening = it.getBoolean("this_evening"),
                isDeleted = it.getBoolean("is_deleted"),
                deletedAt = it.longOrNull("deleted_at"),
                projectId = it.longOrNull("project_id"),
                areaId = it.longOrNull("area_id"),
                recurrenceRule = if (it.has("recurrence_rule")) it.getString("recurrence_rule") else null,
                spawnedId = it.longOrNull("spawned_id"),
            )
        }
        val steps = root.getJSONArray("sub_steps").objects().map {
            SubStep(it.getLong("id"), it.getLong("task_id"), it.getString("title"), it.getBoolean("is_completed"))
        }
        repo.db.withTransaction {
            dao.clearSubSteps(); dao.clearTasks(); dao.clearProjects(); dao.clearAreas()
            areas.forEach { dao.insert(it) }
            projects.forEach { dao.insert(it) }
            tasks.forEach { dao.insert(it) }
            steps.forEach { dao.insert(it) }
        }
        repo.runMaintenance()
    }

    suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open file")
        stream.use { it.write(text.toByteArray()) }
    }

    suspend fun read(uri: Uri): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: error("Cannot open file")
        stream.bufferedReader().use { it.readText() }
    }

    /** One-tap JSON backup into the Downloads folder. */
    suspend fun backupToDownloads(): String {
        val name = fileName("json")
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Cannot create backup file")
        write(uri, toJson())
        return name
    }

    fun storageBytes(): Long = listOf("", "-wal", "-shm")
        .sumOf { context.getDatabasePath(AppDatabase.NAME + it).length() }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.longOrNull(key: String): Long? = if (has(key) && !isNull(key)) getLong(key) else null
}
