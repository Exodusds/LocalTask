package com.localtask.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import com.localtask.app.core.Priority
import com.localtask.app.core.Section
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val tags: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "due_date") val dueDate: Long,
    val priority: Priority = Priority.NORMAL,
    val section: Section = Section.TODAY,
    @ColumnInfo(name = "pending_since_date") val pendingSince: Long? = null,
    @ColumnInfo(name = "this_evening") val thisEvening: Boolean = false,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "project_id") val projectId: Long? = null,
    @ColumnInfo(name = "area_id") val areaId: Long? = null,
    @ColumnInfo(name = "recurrence_rule") val recurrenceRule: String? = null,
    /** The next occurrence created when this repeating task was checked off. */
    @ColumnInfo(name = "spawned_id") val spawnedId: Long? = null,
)

@Entity(
    tableName = "sub_steps",
    foreignKeys = [ForeignKey(entity = Task::class, parentColumns = ["id"], childColumns = ["task_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("task_id")],
)
data class SubStep(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long,
    val title: String,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
)

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "area_id") val areaId: Long? = null,
    val color: Int = 0xFF5B5BD6.toInt(),
)

@Entity(tableName = "areas")
data class Area(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val icon: String = "📂",
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks") fun observeTasks(): Flow<List<Task>>
    @Query("SELECT * FROM sub_steps ORDER BY id") fun observeSubSteps(): Flow<List<SubStep>>
    @Query("SELECT * FROM projects ORDER BY title") fun observeProjects(): Flow<List<Project>>
    @Query("SELECT * FROM areas ORDER BY id") fun observeAreas(): Flow<List<Area>>

    @Query("SELECT * FROM tasks") suspend fun tasks(): List<Task>
    @Query("SELECT * FROM sub_steps") suspend fun subSteps(): List<SubStep>
    @Query("SELECT * FROM projects") suspend fun projects(): List<Project>
    @Query("SELECT * FROM areas") suspend fun areas(): List<Area>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: Long): Task?
    @Query("SELECT * FROM sub_steps WHERE task_id = :taskId ORDER BY id") suspend fun subStepsOf(taskId: Long): List<SubStep>

    @Insert suspend fun insert(task: Task): Long
    @Insert suspend fun insert(step: SubStep): Long
    @Insert suspend fun insert(project: Project): Long
    @Insert suspend fun insert(area: Area): Long
    @Update suspend fun update(task: Task)
    @Update suspend fun update(step: SubStep)

    @Query("DELETE FROM tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM sub_steps WHERE task_id = :taskId") suspend fun deleteSubStepsOf(taskId: Long)
    @Query("UPDATE tasks SET project_id = NULL WHERE project_id = :id") suspend fun detachProject(id: Long)
    @Query("DELETE FROM projects WHERE id = :id") suspend fun deleteProject(id: Long)
    @Query("UPDATE tasks SET area_id = NULL WHERE area_id = :id") suspend fun detachAreaTasks(id: Long)
    @Query("UPDATE projects SET area_id = NULL WHERE area_id = :id") suspend fun detachAreaProjects(id: Long)
    @Query("DELETE FROM areas WHERE id = :id") suspend fun deleteArea(id: Long)

    @Query("DELETE FROM sub_steps") suspend fun clearSubSteps()
    @Query("DELETE FROM tasks") suspend fun clearTasks()
    @Query("DELETE FROM projects") suspend fun clearProjects()
    @Query("DELETE FROM areas") suspend fun clearAreas()
}

@Database(entities = [Task::class, SubStep::class, Project::class, Area::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): TaskDao

    companion object {
        const val NAME = "localtask.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("INSERT INTO areas (title, icon) VALUES ('Work','💼'), ('Family & Personal','🏠'), ('Finance','💵')")
                    }
                })
                .build()
    }
}
