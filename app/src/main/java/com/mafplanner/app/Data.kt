package com.mafplanner.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "subjects")
data class Subject(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "topics")
data class Topic(@PrimaryKey(autoGenerate = true) val id: Long = 0, val subject: String, val name: String)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val subject: String,
    val topic: String = "",
    val startTime: String = "09:00",
    val durationMinutes: Int = 60,
    val priority: Int = 1,
    val targetExercises: Int = 0,
    val goal: String = "",
    val done: Boolean = false,
    val isBreak: Boolean = false
)

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startMillis: Long,
    val durationSec: Long,
    val type: String,
    val subject: String,
    val productive: Boolean = true,
    val date: String
)

@Entity(tableName = "mistakes")
data class Mistake(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String, val topic: String, val description: String, val date: String,
    val category: Int, val explanation: String, val solution: String, val notes: String,
    val resolved: Boolean = false
)

@Entity(tableName = "exams")
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val subject: String, val date: String,
    val total: Double, val score: Double,
    val correct: Int, val wrong: Int, val unanswered: Int,
    val durationMin: Int, val notes: String
)

@Entity(tableName = "goals")
data class Goal(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val done: Boolean = false)

@Dao
interface AppDao {
    @Query("SELECT * FROM subjects ORDER BY name") fun subjects(): Flow<List<Subject>>
    @Insert suspend fun addSubject(s: Subject): Long
    @Delete suspend fun deleteSubject(s: Subject)

    @Query("SELECT * FROM topics ORDER BY name") fun topics(): Flow<List<Topic>>
    @Insert suspend fun addTopic(t: Topic): Long
    @Delete suspend fun deleteTopic(t: Topic)

    @Query("SELECT * FROM tasks ORDER BY date, startTime") fun tasks(): Flow<List<Task>>
    @Insert suspend fun addTask(t: Task): Long
    @Insert suspend fun addTasks(t: List<Task>)
    @Update suspend fun updateTask(t: Task)
    @Delete suspend fun deleteTask(t: Task)

    @Query("SELECT * FROM sessions ORDER BY startMillis DESC") fun sessions(): Flow<List<Session>>
    @Insert suspend fun addSession(s: Session): Long
    @Update suspend fun updateSession(s: Session)
    @Delete suspend fun deleteSession(s: Session)

    @Query("SELECT * FROM mistakes ORDER BY date DESC, id DESC") fun mistakes(): Flow<List<Mistake>>
    @Insert suspend fun addMistake(m: Mistake): Long
    @Update suspend fun updateMistake(m: Mistake)
    @Delete suspend fun deleteMistake(m: Mistake)

    @Query("SELECT * FROM exams ORDER BY date DESC, id DESC") fun exams(): Flow<List<Exam>>
    @Insert suspend fun addExam(e: Exam): Long
    @Delete suspend fun deleteExam(e: Exam)

    @Query("SELECT * FROM goals ORDER BY id DESC") fun goals(): Flow<List<Goal>>
    @Insert suspend fun addGoal(g: Goal): Long
    @Update suspend fun updateGoal(g: Goal)
    @Delete suspend fun deleteGoal(g: Goal)
}

@Database(
    entities = [Subject::class, Topic::class, Task::class, Session::class, Mistake::class, Exam::class, Goal::class],
    version = 1, exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "maf.db").build().also { inst = it }
        }
    }
}
