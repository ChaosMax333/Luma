package de.luma

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import de.luma.data.LumaDatabase
import de.luma.data.Repository
import de.luma.domain.ExerciseEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/** Exercise the real Android runtime without touching the installed user's luma.db. */
class FirstStartDeviceTest {
    @Test fun freshDatabaseAndAndroidTemplateParser() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "first-start-${UUID.randomUUID()}.db"
        val database = Room.databaseBuilder(context, LumaDatabase::class.java, name).build()
        try {
            runBlocking {
                withTimeout(15_000) {
                    val repo = Repository(database)
                    val catalog = repo.initialize()
                    val engine = ExerciseEngine(catalog)
                    val data = repo.observe().first()
                    assertFalse(data.settings.onboarded)
                    assertTrue(data.history.isEmpty())
                    assertEquals(140, catalog.templates.size)
                    assertEquals(54, catalog.lessons.size)
                    assertEquals(270, catalog.words.size)
                    assertEquals(18, de.luma.data.dialogues.size)
                    for (lesson in catalog.lessons) {
                        val round = engine.generate(catalog.wordsFor(lesson.id), data.progress, 1, false)
                        assertEquals(18, round.size)
                    }
                }
            }
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
