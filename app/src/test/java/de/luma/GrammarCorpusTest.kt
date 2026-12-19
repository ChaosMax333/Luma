package de.luma

import de.luma.course.*
import de.luma.data.English
import de.luma.domain.*
import java.io.File
import kotlin.random.Random
import org.junit.Test

/** Only shipped course content. No learner database, personal notes or drafts. */
class GrammarCorpusTest {
    @Test fun generateBilingualReviewCorpus() {
        val file = File("build/reports/grammar/studio.tsv")
        checkNotNull(file.parentFile).mkdirs()
        file.bufferedWriter().use { out ->
            for (pack in Packs.all) {
                val lang = if (pack.id == ORIGINAL) "en-US" else "fr"
                fun emit(area: String, key: String, line: String?) {
                    val text = line?.replace(Regex("\\s+")," ")?.trim()?.takeIf(String::isNotEmpty) ?: return
                    require(!text.contains("{w}") && !text.contains("{s}"))
                    out.appendLine(listOf(lang,area,key,text).joinToString("\t"))
                }
                val catalog = if (pack.id == ORIGINAL) English.catalog() else pack.trainer()
                for (lesson in catalog.lessons) {
                    val words = catalog.wordsFor(lesson.id)
                    for (word in words) {
                        emit("word",word.id,word.target)
                        catalog.frames(lesson,4).forEach { emit("template",word.id,it.targetFor(word)) }
                    }
                    val tasks = ExerciseEngine(catalog,Random(lesson.id.hashCode()))
                        .generate(words,emptyMap(),1,true,count = 18,level = 4,expand = false)
                    for (q in tasks) when (q.kind) {
                        Kind.GAP -> emit("generated",lesson.id,q.prompt.substringAfter("\n\n").replace("____",q.solution))
                        Kind.ORDER,Kind.SENTENCE,Kind.LISTEN -> emit("generated",lesson.id,q.solution)
                        else -> emit("generated",lesson.id,q.word.target)
                    }
                }
                for (topic in A1Courses.topics(pack.target)) {
                    val rows = A1Courses.load(topic)
                    val gen = A1Generator(topic,rows,Random(1))
                    for (w in rows) {
                        emit("word",w.word.id,w.word.target)
                        for (i in 0..1) {
                            val q = gen.make(ActivityType.WRITE,w,4,i)
                            emit("writing",w.word.id,q.solution)
                            q.info?.alternatives.orEmpty().forEach { emit("alternative",w.word.id,it) }
                        }
                    }
                    emit("exam",topic.id,topic.passage)
                    topic.answers.forEach { emit("answer",topic.id,it) }
                }
                for (t in pack.topics) for ((i,example) in t.examples.withIndex()) {
                    val names = if ('@' in example.english) pack.names else listOf("")
                    val cities = if ('#' in example.english) pack.cities else listOf("")
                    for (name in names) for (city in cities) {
                        val e = example.bind(name,city)
                        emit("grammar",t.id + "/" + i,e.sentence)
                        emit("grammar",t.id + "/" + i,e.source)
                        emit("intentional",t.id + "/" + i,e.wrong)
                    }
                }
                for (f in pack.content.fields) {
                    f.words.forEach { emit("academy",f.id,it.example) }
                    for ((i,q) in (f.tasks + f.assessment).withIndex()) {
                        val id = "${f.id}/$i"
                        val area = if (i == f.tasks.size) "exam" else "academy"
                        emit(area,id,q.context?.replace("___",q.key))
                        // Comprehension keys can be German. Check their target-language passage.
                        if (q.kind in setOf(TaskKind.OPEN,TaskKind.REGISTER,TaskKind.SYNONYM,
                                TaskKind.ANTONYM,TaskKind.DICTATION)) emit("solution",id,q.key)
                    }
                }
                for (d in pack.scenes) for ((i,t) in d.turns.withIndex()) {
                    val id = "${d.id}/$i"
                    emit("dialogue",id,t.prompt)
                    for (c in t.choices) {
                        emit("dialogue",id,c.reaction)
                        c.phrases.forEach { emit("dialogue",id,it) }
                    }
                }
            }
        }
        check(file.length() > 100000)
    }
}
