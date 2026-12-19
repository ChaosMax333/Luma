package de.luma

import de.luma.course.Packs
import de.luma.data.English
import de.luma.domain.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class LessonDiversityTest {
    private val en = English.catalog()
    private val fr = Packs["de-fr"].trainer()
    private val day = 20600L

    private fun progress(pool: List<Vocabulary>) = pool.mapIndexedNotNull { i,w ->
        when (i%5) {
            0,1 -> null
            2 -> w.id to UserProgress(w.id,5,4,0,day)
            else -> w.id to UserProgress(w.id,6,0,3,day+2)
        }
    }.toMap()

    private fun audit(label: String, deck: List<Exercise>, n: Int) {
        fun detail() = label+" "+deck.joinToString { it.kind.name+"/"+it.word.target }
        if (deck.size != n) fail("size $n vs "+deck.size+" "+detail())
        assertEquals(label,n,deck.map { it.fingerprint }.distinct().size)
        assertEquals(label,n,deck.map { it.silent().fingerprint }.distinct().size)
        val actual = deck.filter { it.info?.repeatWord != false }.flatMap { it.terms() }.toSet()
        if (actual.size != LessonLength.target(n)) fail("terms "+actual.size+" "+detail())
        for ((a,b) in deck.zipWithNext()) {
            if (a.terms().intersect(b.terms().toSet()).isNotEmpty()) fail("adjacent word "+detail())
            if (a.pattern()!=null && a.pattern()==b.pattern()) fail("adjacent frame "+detail())
            if (a.kind == b.kind) fail("adjacent type "+detail())
        }
        if (deck.map { it.kind }.distinct().size < if (n < 15) 3 else 4) fail("formats "+detail())
        if (n >= 15) {
            assertEquals(Kind.CHOICE,deck.first().kind)
            assertTrue(label,deck.any { it.kind == Kind.ORDER })
            assertTrue(label,deck.any { it.kind == Kind.GAP })
        }
        for (q in deck) {
            val matches = q.pairs.associate { it.id to it.target }
            assertTrue("$label "+q.solution,q.evaluate(q.solution,matches).values.all { it })
            if (q.kind == Kind.CHOICE || q.kind == Kind.GAP) {
                assertTrue(q.solution in q.options)
                assertEquals(1,q.options.count { q.evaluate(it).values.single() })
            }
        }
    }

    @Test fun eighteenHundredSeededLessons() {
        val topics = EnglishA1.topics.associateWith(EnglishA1::load)
        val totals = mutableMapOf<Kind,Int>()
        val coverage = mutableMapOf<String,Int>()
        val problems = mutableMapOf<String,Int>()
        repeat(1800) { seed ->
            val rng = Random(seed)
            val group = seed%3
            val length = LessonLength.entries[seed/3%3]
            val n = length.tasks.random(rng)
            val level = 1+seed/9%4
            val audio = seed/36%2 == 0
            val experienced = seed/72%2 == 1
            val deck = if (group == 2) {
                val topic = EnglishA1.topics[(seed/3)%25]
                val rows = topics.getValue(topic)
                A1Generator(topic,rows,rng).generate(level,if (experienced) progress(rows.map { it.word }) else emptyMap(),
                    Evidence(),day,audio,n)
            } else {
                val catalog = if (group == 0) en else fr
                val lesson = catalog.lessons[(seed/9)%catalog.lessons.size]
                ExerciseEngine(catalog,rng).generate(catalog.wordsFor(lesson.id),
                    if (experienced) progress(catalog.words) else emptyMap(),day,audio,count = n,level = level)
            }
            try { audit("seed=$seed n=$n group=$group level=$level",deck,n) }
            catch (e: AssertionError) {
                val kind = e.message.orEmpty().substringBefore("seed=").take(30)
                if (kind !in problems) println("Problem "+e.message)
                problems[kind] = (problems[kind] ?: 0)+1
            }
            for (q in deck) totals[q.kind] = (totals[q.kind] ?: 0)+1
            val k = "$group/$length"
            coverage[k] = (coverage[k] ?: 0)+1
        }
        assertTrue(problems.toString(),problems.isEmpty())
        assertEquals(9,coverage.size)
        assertTrue(coverage.values.all { it == 200 })
        assertEquals(Kind.entries.toSet()-Kind.SPEAK,totals.keys)
        println("Diversity samples=$coverage tasks=$totals total="+totals.values.sum())
    }

    @Test fun normalizedKeysAndFiniteExhaustion() {
        val w = en.words.first()
        val q = Exercise(Kind.CHOICE,w,"  café?  ","coffee",listOf("tea","coffee"))
        assertEquals(q.fingerprint,q.copy(prompt="CAFÉ!",options=q.options.reversed()).fingerprint)
        assertEquals(q.fingerprint,q.copy(kind=Kind.WORD,options=emptyList()).fingerprint)
        val m = Exercise(Kind.MATCH,w,"","",pairs=en.words.take(3))
        assertEquals(m.fingerprint,m.copy(pairs=m.pairs.reversed()).fingerprint)
        val engine = ExerciseEngine(en,Random(9))
        val small = engine.generate(listOf(w),emptyMap(),day,false,count=35)
        assertTrue(small.size in 1..6)
        assertEquals(small.size,small.distinctBy { it.fingerprint }.size)
        assertTrue(engine.generate(listOf(w),emptyMap(),day,false,count=35,
            history=TaskHistory(small.map { it.fingerprint }.toSet())).isEmpty())
        assertTrue(engine.generate(emptyList(),emptyMap(),day,false).isEmpty())
        val graded = Session(w.lessonId,false,listOf(q)).graded(mapOf(w.id to false))
        val retry = graded.next()
        assertTrue(retry.question.correction)
        assertNotEquals(graded.taskId,retry.taskId)
        assertEquals(graded.question.fingerprint,retry.question.fingerprint)
    }

    @Test fun mixAndRecentContexts() {
        val p = progress(en.words)
        val picked = selectTerms(en.words,10,p,day,Random(8))
        assertEquals(4,picked.count { it.id !in p })
        assertEquals(2,picked.count { p[it.id].weak(day) })
        assertEquals(4,picked.count { (p[it.id]?.stage ?: 0) > 0 })
        val first = ExerciseEngine(en,Random(2)).generate(en.words,p,day,true)
        val second = ExerciseEngine(en,Random(2)).generate(en.words,p,day,true,
            history=TaskHistory(recent=first.map { it.fingerprint }.toSet()))
        assertTrue(first.map { it.fingerprint }.intersect(second.map { it.fingerprint }.toSet()).size < 4)
    }

    @Test fun deepKeepsHistoryAcrossBlocks() {
        val topic = EnglishA1.topics.first()
        val rows = EnglishA1.load(topic)
        for (engine in 0..2) {
            var history = TaskHistory()
            val keys = mutableSetOf<String>()
            val stats = mutableMapOf<String,UserProgress>()
            repeat(12) { block ->
                val seed = Random(489 + block)
                val deck = if (engine == 2) {
                    A1Generator(topic,rows,seed).generate(1,stats,Evidence(),day,false,5,history = history)
                } else {
                    val catalog = if (engine == 0) en else fr
                    ExerciseEngine(catalog,seed).generate(catalog.words,stats,day,false,count=5,history = history)
                }
                assertEquals("engine=$engine block=$block",5,deck.size)
                for (q in deck) {
                    assertTrue(keys.add(q.fingerprint))
                    stats[q.word.id] = UserProgress(q.word.id,2,0,1,day+1)
                }
                history.previous?.let { assertTrue(it.terms().intersect(deck.first().terms().toSet()).isEmpty()) }
                history = TaskHistory(keys.toSet(),keys.toList().takeLast(64).toSet(),deck.last())
            }
        }
    }
}
