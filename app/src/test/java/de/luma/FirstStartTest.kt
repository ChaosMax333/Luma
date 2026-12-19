package de.luma

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import de.luma.data.English
import de.luma.data.LumaDatabase
import de.luma.data.Repository
import de.luma.domain.ExerciseEngine
import de.luma.domain.UserProgress
import de.luma.ui.LearningViewModel
import de.luma.ui.Page
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import android.os.Looper
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirstStartTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun firstTransactionPopulatesAllTablesAndReopenPreservesProgress() = runBlocking {
        assertFalse(app.getDatabasePath("luma.db").exists())
        val expected = English.catalog()
        val progress = UserProgress(expected.words.first().id, attempts = 3, errors = 1, stage = 2)
        val database = LumaDatabase.open(app)
        try {
            val repo = Repository(database)
            val actual = repo.initialize()
            assertEquals(expected.languages.toSet(), actual.languages.toSet())
            assertEquals(expected.courses, actual.courses)
            assertEquals(expected.units, actual.units)
            assertEquals(expected.lessons, actual.lessons)
            assertEquals(expected.words.toSet(), actual.words.toSet())
            assertEquals(expected.rules.toSet(), actual.rules.toSet())
            assertEquals(expected.templates.toSet(), actual.templates.toSet())
            ExerciseEngine(actual)
            val data = withTimeout(5000) { repo.observe().first() }
            assertFalse(data.settings.onboarded)
            assertEquals(ZoneId.systemDefault().id, data.settings.zone)
            assertTrue(data.history.isEmpty() && data.progress.isEmpty() && data.badges.isEmpty())
            assertEquals(0, data.streak.count)
            database.dao().save(progress)
            repo.settings { it.copy(onboarded = true, goal = 60) }
        } finally {
            database.close()
        }

        val reopened = LumaDatabase.open(app)
        try {
            val repo = Repository(reopened)
            val catalog = repo.initialize()
            assertEquals(270, catalog.words.size)
            assertEquals(140, catalog.templates.size)
            val data = withTimeout(5000) { repo.observe().first() }
            assertEquals(progress, data.progress[progress.wordId])
            assertTrue(data.settings.onboarded)
            assertEquals(60, data.settings.goal)
        } finally {
            reopened.close()
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "Timed out waiting for startup" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test fun invalidExistingTemplateIsLoggedAndOnlyItsLessonIsUnavailable() {
        val db = LumaDatabase.open(app)
        try {
            runBlocking {
                val pack = Repository(db).initialize()
                db.dao().templates(listOf(pack.templates.first().copy(id = "invalid", targetPattern = "{s} see }")))
            }
        } finally {
            db.close()
        }
        val store = ViewModelStore()
        try {
            val vm = ViewModelProvider.create(store, ViewModelProvider.AndroidViewModelFactory(app))
                .get(LearningViewModel::class.java)
            await { vm.loadFailure.value != null || vm.state.value != null }
            assertNull(vm.loadFailure.value)
            val state = checkNotNull(vm.state.value)
            assertEquals(53, state.lessons.size)
            assertTrue(state.lessons.none { it.id == "de-en-drinks" })
            assertEquals(setOf("de-en-u0"), state.incompleteUnits)
            assertTrue(ShadowLog.getLogsForTag("Luma").any {
                "lesson=de-en-drinks" in it.msg && "invalidTemplates=[invalid]" in it.msg
            })
        } finally {
            store.clear()
        }
    }

    @Test fun freshViewModelReachesOnboardingAndReloadsSavedCourse() {
        val store = ViewModelStore()
        try {
            val vm = ViewModelProvider.create(store, ViewModelProvider.AndroidViewModelFactory(app))
                .get(LearningViewModel::class.java)
            await { vm.loadFailure.value != null || vm.state.value != null }
            assertNull(vm.loadFailure.value)
            assertEquals(Page.WELCOME, vm.state.value?.page)
            assertEquals(54, vm.state.value?.lessons?.size)
            vm.welcome(60)
            await { vm.state.value?.settings?.onboarded == true && vm.state.value?.busy == false }
        } finally {
            store.clear()
        }
        val next = ViewModelStore()
        try {
            val vm = ViewModelProvider.create(next, ViewModelProvider.AndroidViewModelFactory(app))
                .get(LearningViewModel::class.java)
            await { vm.loadFailure.value != null || vm.state.value != null }
            assertNull(vm.loadFailure.value)
            assertEquals(Page.HOME, vm.state.value?.page)
            assertEquals(60, vm.state.value?.settings?.goal)
        } finally {
            next.clear()
        }
    }

    @Test fun previousEightLessonsExpandWithoutLosingHistoryOrWordProgress() = runBlocking {
        val db = LumaDatabase.open(app)
        try {
            val catalog = English.catalog()
            val oldIds = catalog.templates.filter { it.form != "phrase" }.map { it.lessonId }.toSet()
            val oldLessons = catalog.lessons.filter { it.id in oldIds }.mapIndexed { i, lesson -> lesson.copy(position = i) }
            val dao = db.dao()
            dao.languages(catalog.languages)
            dao.courses(catalog.courses)
            dao.units(catalog.units.take(4))
            dao.rules(catalog.rules)
            dao.lessons(oldLessons)
            dao.words(catalog.words.filter { it.lessonId in oldIds })
            dao.templates(catalog.templates.filter { it.lessonId in oldIds })
            assertEquals(8, dao.lessons().size)
            assertEquals(40, dao.words().size)
            val word = UserProgress("de-en-drinks-water", attempts = 5, stage = 3)
            dao.save(word)
            dao.save(de.luma.domain.UserSettings(zone = "Europe/Berlin", onboarded = true))
            val history = de.luma.domain.LearningHistory("old", "de-en-drinks", 1, 0, "Europe/Berlin", 7, 7, 45, false)
            dao.finish(history)
            val repo = Repository(db)
            assertEquals(catalog.lessons, repo.initialize().lessons)
            val round = de.luma.domain.Conversation(de.luma.data.dialogues.first())
                .respond("Tea").respond("Green").respond("To go").respond("Cash")
            repo.finishDialogue(round)
            repo.finishDialogue(round)
            val data = repo.observe().first()
            assertEquals(2, data.history.size)
            assertTrue(history in data.history)
            assertEquals(75, data.history.sumOf { it.xp })
            assertTrue(data.settings.onboarded)
            assertEquals(word, data.progress[word.wordId])
        } finally {
            db.close()
        }
    }
}
