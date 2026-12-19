package de.luma.domain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Language(@PrimaryKey val code: String, val name: String)

@Entity
data class Course(@PrimaryKey val id: String, val source: String, val target: String)

@Entity
data class CourseUnit(@PrimaryKey val id: String, val courseId: String, val position: Int, val title: String)

@Entity
data class Lesson(
    @PrimaryKey val id: String, val unitId: String, val position: Int, val title: String,
    val difficulty: Int
)

@Entity
data class Vocabulary(
    @PrimaryKey val id: String, val lessonId: String, val source: String, val target: String
)

@Entity
data class GrammarRule(
    @PrimaryKey val id: String, val courseId: String, val difficulty: Int,
    val sourceSubject: String, val targetSubject: String, val form: String
)

@Entity
data class ExerciseTemplate(
    @PrimaryKey val id: String, val lessonId: String, val form: String,
    val sourcePattern: String, val targetPattern: String
)

data class Catalog(
    val languages: List<Language>, val courses: List<Course>, val units: List<CourseUnit>,
    val lessons: List<Lesson>, val words: List<Vocabulary>,
    val rules: List<GrammarRule>, val templates: List<ExerciseTemplate>
) {
    fun wordsFor(lessonId: String) = words.filter { it.lessonId == lessonId }
    fun courseFor(lesson: Lesson) = units.first { it.id == lesson.unitId }.courseId
}

@Entity
data class UserProgress(
    @PrimaryKey val wordId: String,
    val attempts: Int = 0, val errors: Int = 0, val stage: Int = 0,
    val dueDay: Long = 0, val updatedAt: Long = 0
)

@Entity
data class LearningHistory(
    @PrimaryKey val id: String,
    val lessonId: String, val finishedAt: Long, val day: Long, val zone: String,
    val correct: Int, val total: Int, val xp: Int, val training: Boolean
)

@Entity
data class Streak(
    @PrimaryKey val id: Int = 1, val lastDay: Long? = null,
    val count: Int = 0, val record: Int = 0
)

@Entity
data class Achievement(@PrimaryKey val id: String, val earnedAt: Long)

enum class Appearance { SYSTEM, LIGHT, DARK }

@Entity
data class UserSettings(
    @PrimaryKey val id: Int = 1, val courseId: String = "de-en",
    val goal: Int = 30, val appearance: Appearance = Appearance.SYSTEM,
    val audio: Boolean = true, val onboarded: Boolean = false,
    val zone: String, val updatedAt: Long = 0
)
