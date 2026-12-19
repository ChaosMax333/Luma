package de.luma

import de.luma.data.English
import de.luma.domain.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private val catalog = English.catalog()
    private val engine = ExerciseEngine(catalog, Random(12))
    private val drinks = catalog.wordsFor(catalog.lessons.first().id)

    @Test fun speakingRoundContainsWordsAndSentencesWithWrittenFallback() {
        for (lesson in catalog.lessons) {
            val words = catalog.wordsFor(lesson.id)
            val round = engine.generate(words, emptyMap(), 1, audio = false, speaking = true)
            assertEquals(18, round.size)
            assertEquals(10,round.map { it.word }.distinct().size)
            assertEquals(6, round.count { it.written().kind == Kind.WORD })
            assertEquals(12, round.count { it.written().kind == Kind.SENTENCE })
            for (q in round) {
                assertEquals(Kind.SPEAK, q.kind)
                assertTrue(q.prompt.contains(q.word.source))
                assertTrue(q.solution.contains(q.word.target))
                assertTrue(q.evaluate(q.solution.lowercase()).values.single())
                assertFalse(q.evaluate("something else").values.single())
                assertEquals(q.solution, q.written().solution)
                assertEquals(q.prompt, q.written().prompt)
            }
        }
    }

    @Test fun missedSpokenSentenceIsRepeatedOnlyOnce() {
        val q = engine.generate(drinks.take(1), emptyMap(), 1, audio = true, speaking = true).last()
        val retry = Session(q.word.lessonId, false, listOf(q)).graded(q.evaluate("water")).next()
        assertEquals(Kind.SPEAK, retry.question.kind)
        assertTrue(retry.question.correction)
        val final = retry.graded(q.evaluate(q.solution))
        assertTrue(final.last)
        assertEquals(1, final.fixed)
        assertEquals(5, final.xp)
    }

    @Test fun allLessonsGenerateSolvableVariedRounds() {
        for (lesson in catalog.lessons) {
            val words = catalog.wordsFor(lesson.id)
            val phrase = catalog.templates.any { it.lessonId == lesson.id && it.form == "phrase" }
            val frames = catalog.frames(lesson, lesson.difficulty)
            val possibilities = words.flatMap { word -> frames.map { it.targetFor(word) } }.toSet()
            assertTrue(possibilities.size >= 10)
            val sentences = mutableSetOf<String>()
            repeat(80) {
                val round = engine.generate(words, emptyMap(), 20000, true, count = 7, expand = false)
                assertEquals(Kind.entries.toSet() - Kind.SPEAK, round.map { it.kind }.toSet())
                assertTrue(round.all { it.word in words })
                assertEquals(4,round.map { it.word.id }.distinct().size)
                for (q in round) {
                    assertFalse(q.prompt.contains('{') || q.solution.contains('{'))
                    if (q.kind != Kind.ORDER) assertEquals(q.options.size, q.options.distinct().size)
                    val matches = q.pairs.associate { it.id to it.target }
                    assertTrue(q.evaluate(q.solution, matches).values.all { it })
                    when (q.kind) {
                        Kind.CHOICE, Kind.GAP -> {
                            assertEquals(4, q.options.size)
                            assertEquals(1, q.options.count { q.evaluate(it).values.single() })
                            assertTrue(q.options.all { option -> words.any { it.target == option } })
                        }
                        Kind.MATCH -> {
                            assertEquals(matches.values.toSet(), q.options.toSet())
                            assertEquals(3, q.pairs.size)
                        }
                        Kind.ORDER -> {
                            val parts = q.solution.trimEnd('?').split(' ')
                            assertNotEquals(parts, q.options)
                            assertEquals(parts.sorted(), q.options.sorted())
                        }
                        Kind.SENTENCE -> {
                            sentences += q.solution
                            assertTrue(frames.any { it.sourceFor(q.word) == q.prompt && it.targetFor(q.word) == q.solution })
                            if (!phrase) {
                                val (subject, verb, noun) = q.solution.split(' ')
                                assertEquals(q.word.target, noun)
                                assertEquals(subject == "He" || subject == "Mia", verb.endsWith("s"))
                            }
                        }
                        else -> Unit
                    }
                }
            }
            assertTrue(sentences.size >= if (phrase) 8 else 10)
        }
    }

    @Test fun singleWordTrainerHasDistractorsAndAudioFallback() {
        val round = engine.generate(drinks.take(1), emptyMap(), 10, false)
        assertTrue(round.all { it.word == drinks.first() && it.kind != Kind.LISTEN })
        assertEquals(4, round.first().options.size)
        val reverse = round.single { it.reverse }
        assertEquals(drinks.first().target, reverse.prompt)
        assertEquals(drinks.first().source, reverse.solution)
        assertEquals(1, reverse.options.count { reverse.evaluate(it).values.single() })
        val audio = engine.generate(drinks, emptyMap(), 10, true).first { it.kind == Kind.LISTEN }
        assertEquals(audio.word.source, audio.silent().prompt)
        assertEquals(Kind.WORD, audio.silent().kind)
    }

    @Test fun evaluationIgnoresSpacingCaseAndPunctuationButRejectsWrongAnswers() {
        val q = engine.generate(drinks, emptyMap(), 1, true).first { it.kind == Kind.SENTENCE }
        assertTrue(q.evaluate("  " + q.solution.uppercase().replace(" ", "   ") + ". ").values.single())
        assertFalse(q.evaluate(q.solution + "s").values.single())
        assertFalse(q.evaluate("").values.single())
    }

    @Test fun incorrectMatchDoesNotPenalizeEveryWord() {
        val q = engine.generate(drinks, emptyMap(), 1, false).first { it.kind == Kind.MATCH }
        val results = q.evaluate("", mapOf(q.word.id to q.word.target))
        assertEquals(true, results[q.word.id])
        assertEquals(2, results.values.count { !it })
    }

    @Test fun errorsIncreaseSelectionAndProgressUnlocksNewForms() {
        val hard = drinks.first()
        val progress = drinks.associate {
            it.id to if (it == hard) UserProgress(it.id, attempts = 5, errors = 5)
            else UserProgress(it.id, stage = 3, dueDay = 60)
        }
        val rounds = List(100) { engine.generate(drinks, progress, 5, false, count = 7, expand = false) }
        assertTrue(rounds.count { it.first().word == hard } >= 70)
        assertTrue(rounds.any { it.any { q -> q.solution.startsWith("He ") } })
    }

    @Test(expected = IllegalArgumentException::class)
    fun ambiguousTranslationsAreRejected() {
        val extra = drinks.first().copy(id = "other", source = "Anderes Wort")
        ExerciseEngine(catalog.copy(words = catalog.words + extra))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPatternIsRejectedBeforePlay() {
        val missing = catalog.templates.first().copy(targetPattern = "{s} see")
        ExerciseEngine(catalog.copy(templates = catalog.templates + missing))
    }

    @Test fun onlyTwoLiteralPlaceholdersAreAllowedInEachLanguage() {
        val template = catalog.templates.first()
        fun validate(value: String, source: Boolean) {
            val edited = if (source) template.copy(sourcePattern = value) else template.copy(targetPattern = value)
            ExerciseEngine(catalog.copy(templates = listOf(edited) + catalog.templates.drop(1)))
        }
        for (source in listOf(true, false)) {
            validate("{s} see {w}", source)
            validate("{w} ... {s}", source)
            for (bad in listOf("{s} {s} {w}", "{s} {w} {x}", "{s} {w}}", "{s} {w", "{{s} {w}", "{w}")) {
                assertThrows(IllegalArgumentException::class.java) { validate(bad, source) }
            }
        }
    }

    @Test fun retryCannotInflateXpOrLoopForever() {
        val q = engine.generate(drinks, emptyMap(), 1, false).first()
        val missed = Session(q.word.lessonId, false, listOf(q)).graded(q.evaluate("wrong"))
        assertFalse(missed.last)
        val retry = missed.next()
        assertTrue(retry.question.correction)
        assertTrue(retry.graded(q.evaluate("wrong")).last)
        val fixed = retry.graded(q.evaluate(q.solution))
        assertTrue(fixed.last)
        assertEquals(1, fixed.fixed)
        assertEquals(0, fixed.correct)
        assertEquals(5, fixed.xp)
    }

    @Test fun incompleteFieldsAreRemovedFromAllTrainingPools() {
        val unit = catalog.units.first().id
        val ids = catalog.lessons.filter { it.unitId == unit }.map { it.id }.toSet()
        val damaged = catalog.copy(words = catalog.words.filterNot { it.lessonId in ids })
        val safe = damaged.playable()
        assertTrue(safe.units.any { it.id == unit })
        assertEquals(48, safe.lessons.size)
        assertTrue(safe.lessons.none { it.unitId == unit })
        assertTrue(safe.words.none { it.lessonId in ids })
        assertEquals(53, catalog.copy(words = catalog.words.drop(2)).playable().lessons.size)
        assertEquals(53, catalog.copy(templates = catalog.templates.drop(6)).playable().lessons.size)
        assertEquals(53, catalog.copy(words = listOf(drinks.first().copy(target = "")) + catalog.words.drop(1)).playable().lessons.size)
        assertTrue(catalog.copy(words = emptyList()).playable().lessons.isEmpty())
        ExerciseEngine(safe)
    }

    @Test fun everyUnitIsSolvableAcrossSeedsAndModes() {
        val ready = catalog.playable()
        assertEquals(54, ready.lessons.size)
        repeat(24) { seed ->
            val engine = ExerciseEngine(ready, Random(seed))
            for (lesson in ready.lessons) {
                val round = engine.generate(ready.wordsFor(lesson.id), emptyMap(), seed.toLong(),
                    audio = seed % 2 == 0, speaking = seed % 3 == 0)
                assertEquals(18, round.size)
                for (q in round) {
                    assertTrue(q.solution.isNotBlank())
                    if (q.kind == Kind.ORDER) assertTrue(q.options.size >= 2)
                    val answer = if (q.kind == Kind.ORDER) q.solution.trimEnd('?') else q.solution
                    assertTrue(q.evaluate(answer, q.pairs.associate { it.id to it.target }).values.all { it })
                }
            }
        }
    }
}
