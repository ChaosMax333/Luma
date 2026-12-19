package de.luma

import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class EnglishA1Test {
    private val topics = EnglishA1.topics
    private fun key(text: String) = text.lowercase().trim().trimEnd('.','?','!').replace('’','\'')
    @Test fun auditIndependentEntriesFramesAndQuestions() {
        val old = English.catalog().words.map { key(it.target) }
        val dictionary = ContentValidator.bundled().fields.flatMap { it.words }.map { key(it.term) }
        assertEquals(314,(old+dictionary).distinct().size)
        val rows = topics.flatMap(EnglishA1::load)
        assertEquals(25,topics.size)
        assertEquals(EnglishA1.WORD_COUNT,rows.size)
        assertEquals(1000,rows.map { key(it.word.target) }.distinct().size)
        assertEquals(1314,(old + dictionary + rows.map { key(it.word.target) }).distinct().size)
        assertEquals(2000,rows.flatMap { row -> (0..1).map { key(row.sentence(it)) } }.distinct().size)
        assertEquals(25,topics.distinctBy { it.passage }.size)
        for (topic in topics) {
            assertTrue(topic.scene,dialogues.any { it.id == "dialogue-de-en-${topic.scene}" })
            val words = EnglishA1.load(topic)
            assertEquals(40,words.size)
            for (row in words) {
                assertTrue(row.part.isNotBlank() && row.band in 1..4)
                for (i in 0..1) {
                    assertTrue(row.source(i),row.source(i).isNotBlank() && '*' !in row.source(i))
                    assertTrue(row.sentence(i),row.sentence(i).contains(row.word.target,true))
                }
            }
        }
        for ((term,translation) in mapOf("science" to "Naturwissenschaften","nose" to "die Nase","wake up" to "aufwachen","Good morning" to "Guten Morgen","a shelf" to "ein Regal",
            "quarter to five" to "Viertel vor fünf","hungry" to "hungrig","a fever" to "Fieber",
            "half past three" to "halb vier","turn left" to "links abbiegen"))
            assertEquals(translation,rows.single { it.word.target == term }.word.source)
    }

    private fun validate(q: Exercise) {
        assertTrue(q.toString(),q.solution.isNotBlank() && '*' !in q.prompt && '{' !in q.solution)
        assertTrue(q.evaluate(q.solution,q.pairs.associate { it.id to it.target }).values.all { it })
        if (q.kind == Kind.ORDER) assertEquals(q.solution.split(" ").sorted(),q.options.sorted())
        if (q.kind == Kind.CHOICE || q.kind == Kind.GAP) {
            assertTrue(q.options.size in 2..4)
            assertEquals(q.options.size,q.options.distinct().size)
            assertEquals(q.toString(),1,q.options.count { q.evaluate(it).values.single() })
            if (q.kind == Kind.GAP) assertTrue(q.prompt.contains("___"))
        }
        if (q.kind == Kind.MATCH) assertEquals(3,q.pairs.size)
        if (q.kind == Kind.SENTENCE || q.kind == Kind.WORD) assertEquals(true,q.assessment(q.solution)?.correct)
    }

    @Test fun exhaustiveConservativeTaskCount() {
        val unique = mutableSetOf<Triple<Kind,String,String>>()
        for (topic in topics) {
            val rows = EnglishA1.load(topic)
            val engine = A1Generator(topic,rows,Random(9))
            for (row in rows) {
                val questions = listOf(engine.make(ActivityType.WORD,row,2,0)) +
                    (0..1).flatMap { context -> listOf(ActivityType.WRITE,ActivityType.ORDER,ActivityType.GAP).map {
                        engine.make(it,row,3,context)
                    } }
                questions.forEach { q -> validate(q); unique.add(Triple(q.kind,q.prompt,q.solution)) }
            }
        }
        println("A1 validated unique keys = ${unique.size}")
        assertEquals(7000,unique.size)
    }

    @Test fun mixedSeedsLevelsAndNoAudio() {
        var count = 0
        for (topic in topics) {
            val rows = EnglishA1.load(topic)
            repeat(80) { seed ->
                val level = 1 + seed % 4
                val audio = seed % 8 < 4
                val engine = A1Generator(topic,rows,Random(seed))
                val queue = engine.generate(level,emptyMap(),Evidence(),20500,audio,7)
                if (level == 1) {
                    assertTrue(queue.all { it.kind in setOf(Kind.CHOICE,Kind.MATCH,Kind.GAP,Kind.ORDER) })
                    assertTrue(queue.flatMap { it.pairs + it.word }.distinctBy { it.id }.size in 3..5)
                }
                if (!audio) assertTrue(queue.none { it.kind == Kind.LISTEN || it.info!!.audio != null })
                assertTrue(queue.all { it.info!!.level == level })
                queue.forEach { validate(it); count++ }
            }
        }
        assertEquals(14000,count)
    }

    @Test fun difficultyUsesEvidenceWithoutTimePressure() {
        val topic = topics.first()
        val words = EnglishA1.load(topic).take(10).map { UserProgress(it.word.id,4,0,3) }
        fun level(text: String, data: List<UserProgress> = words,rule: GrammarProgress? = null) =
            Adaptation(topics = mapOf(topic.id to Evidence(text))).level(topic.id,data,rule)
        assertEquals(1,level("",emptyList()))
        assertEquals(2,level("++++"))
        assertEquals(3,level("+++++++"))
        assertEquals(4,level("++++++++++++"))
        assertEquals(1,level("+++++++++xxx"))
        assertTrue(level("????????????") < 3)
        assertTrue(level("++++++++++xx",rule = GrammarProgress("be",5,4,0)) < 3)
        for (p in Pace.entries.drop(1)) assertEquals(p.ordinal,Adaptation(p).level(topic.id,emptyList(),null))
        val rows = EnglishA1.load(topic)
        val weak = rows.first().word.id
        val progress = rows.associate { it.word.id to UserProgress(it.word.id,6,0,6,30000) } +
            (weak to UserProgress(weak,7,6,0,1))
        val hits = (1..200).count {
            A1Generator(topic,rows,Random(it)).generate(1,progress,Evidence(),25000,false,5,true).any { it.word.id == weak }
        }
        assertTrue(hits.toString(),hits > 130)
    }

    @Test fun variedVocabularyAndContexts() {
        for (topic in topics) {
            val rows = EnglishA1.load(topic)
            val gen = A1Generator(topic,rows)
            for (row in rows) {
                for (context in 0..1) {
                    val gap = gen.make(ActivityType.GAP,row,2,context)
                    assertEquals(Kind.GAP,gap.kind)
                    assertEquals(gap.prompt,row.sentence(context),
                        gap.prompt.substringAfterLast("\n").replace("____",gap.solution))
                }
                if (!row.entry.synonyms.isNullOrEmpty()) {
                    val word = gen.make(ActivityType.WORD,row,2,0)
                    for (alt in row.entry.synonyms) assertEquals(alt,true,word.assessment(alt)?.correct)
                    validate(gen.make(ActivityType.SYNONYM,row,2,0))
                }
            }
            val q = gen.make(ActivityType.REPLY,rows.first(),3,0)
            for (reply in topic.answers) assertEquals(reply,true,q.assessment(reply)?.correct)
            for (wrong in topic.distractors) assertEquals(wrong,false,q.assessment(wrong)?.correct)
            validate(gen.make(ActivityType.GUIDED,rows.first(),2,0))
            val known = rows.take(5).associate { it.word.id to UserProgress(it.word.id,1,0,1) }
            for (level in 1..4) {
                val review = gen.generate(level,known,Evidence(),20500,true,7,true)
                assertTrue(review.all { it.word.id in known && it.pairs.all { p -> p.id in known } })
            }
        }
    }

    @Test fun freeRequestAndFormConstraints() {
        val t = topics.first { it.id == "food" }
        val rows = EnglishA1.load(t)
        val q = A1Generator(t,rows).make(ActivityType.REPLY,rows.first(),4,0)
        fun check(text: String,v: Verdict) = assertEquals(text,v,q.assessment(text)?.verdict)
        for (s in listOf("I would like a coffee, please.","I'd like a coffee, please.",
            "Can I have a coffee, please?","Could I get a coffee, please?","A coffee, please.")) check(s,Verdict.CORRECT)
        check("I don't want coffee",Verdict.INCORRECT)
        check("I would like an coffee, please.",Verdict.UNDERSTOOD)
        check("A coffee",Verdict.UNKNOWN)
        check("I would like tea, please.",Verdict.INCORRECT)
        check("I'd like a coffe, please.",Verdict.UNDERSTOOD)
        check("Could I see the menu first?",Verdict.UNKNOWN)
        val form = q.copy(info = q.info!!.copy(strict = true))
        assertEquals(false,form.assessment("A coffee, please.")!!.correct)
        val word = q.copy(kind = Kind.WORD,solution = "colour",info = null)
        assertEquals(true,word.assessment("color")!!.correct)
        assertEquals(true,word.copy(solution = "flat").assessment("apartment")!!.correct)
        assertEquals(true,word.copy(solution = "bicycle").assessment("bike")!!.correct)
    }
}
