package de.luma

import androidx.room.Room
import de.luma.data.*
import de.luma.grammar.GrammarNote
import de.luma.safe.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudioStorageTest {
    @Test fun explicitReviewIsScopedDeduplicatedAndSurvivesEncryptedRestore() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context,LumaDatabase::class.java).build()
        val folder = File(context.cacheDir,"test-grammar-studio")
        try {
            Repository(db).initialize()
            val en = GrammarProgressRepository(db)
            val fr = GrammarProgressRepository(db,courseId = "de-fr")
            fr.note(GrammarNote("fr-accord","Mein eigener Merkzettel"))
            repeat(2) { fr.studioReview("fr-accord",false,"one",true) }
            fr.studioReview("fr-accord",true,"two",false)
            en.studioReview("present",false,"three",true)
            val before = fr.read()
            assertEquals(2,before.progress.values.single().attempts)
            assertEquals(1,before.progress.values.single().errors)
            assertEquals("Mein eigener Merkzettel",before.notes.values.single().text)
            assertEquals("present",en.read().notes.keys.single())
            val safe = BackupRepository(db,folder)
            val doc = MemoryDocument()
            val pass = "StudioTest-123".toCharArray()
            safe.export(doc,pass)
            fr.studioReview("fr-accord",false,"four",false)
            safe.restore(safe.prepare(doc,pass))
            assertEquals(before,fr.read())
            assertEquals(0,db.dao().xp())
        } finally { db.close(); folder.deleteRecursively() }
    }
}
