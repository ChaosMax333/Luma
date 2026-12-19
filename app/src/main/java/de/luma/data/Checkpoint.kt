package de.luma.data

import de.luma.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Persist the generated order and results, never a microphone transcript or a typed response. */
fun Session.checkpoint(): SavedRound {
    val items = JSONArray()
    queue.forEach { q ->
        if (q.info != null) {
            items.put(JSONObject().put("expanded",de.luma.course.json.toJson(q)))
            return@forEach
        }
        items.put(JSONObject().put("word", q.word.id).put("kind", q.kind.name)
            .put("prompt", q.prompt).put("solution", q.solution)
            .put("options", JSONArray(q.options)).put("pairs", JSONArray(q.pairs.map { it.id }))
            .put("correction", q.correction).put("reverse", q.reverse))
    }
    val json = JSONObject().put("mode", mode.name).put("lesson", lessonId).put("training", training)
        .put("total", total).put("index", index).put("correct", correct).put("fixed", fixed)
        .put("seed", seed).put("pool", JSONArray(poolIds)).put("answers", JSONArray(answers))
        .put("missed", JSONArray(missedWords.toList())).put("prior", prior).put("priorCorrect", priorCorrect)
        .put("completed",JSONArray(completedKeys.toList())).put("audio",audioEnabled).put("reviewOnly",reviewOnly)
        .put("fieldStep",fieldStep).put("activeMillis", activeMillis).put("speaking", speaking).put("queue", items).put("pending", pending)
    return SavedRound(id = de.luma.course.Packs.byLesson(queue.first().word.lessonId).slot, sessionId = id, payload = json.toString())
}

fun SavedRound.restore(catalog: Catalog): Session {
    val words = catalog.words.associateBy { it.id }
    val data = JSONObject(payload)
    fun JSONObject.strings(name: String) = getJSONArray(name).let { array -> List(array.length()) { array.getString(it) } }
    val items = data.getJSONArray("queue")
    val queue = List(items.length()) { i ->
        val q = items.getJSONObject(i)
        if (q.has("expanded")) de.luma.course.json.fromJson(q.getString("expanded"),Exercise::class.java)
        else Exercise(Kind.valueOf(q.getString("kind")), words.getValue(q.getString("word")),
            q.getString("prompt"), q.getString("solution"), q.strings("options"),
            q.strings("pairs").map(words::getValue), q.getBoolean("correction"), q.getBoolean("reverse"))
    }.map(de.luma.grammar.ExerciseQuality::checked)
    val answers = data.getJSONArray("answers").let { array -> List(array.length()) { array.getBoolean(it) } }
    val index = data.getInt("index")
    require(index in queue.indices && answers.size in index..index + 1)
    val pool = data.strings("pool")
    require(pool.isNotEmpty() && pool.all { key -> key in words ||
        queue.any { it.info != null && it.word.id == key && it.word.lessonId == data.getString("lesson") && it.word.lessonId.contains("-a1-") } })
    return Session(data.getString("lesson"), data.getBoolean("training"), queue, id = sessionId,
        total = data.getInt("total"), index = index, correct = data.getInt("correct"), fixed = data.getInt("fixed"),
        missedWords = data.strings("missed").toSet(), verdict = answers.getOrNull(index),
        mode = Mode.valueOf(data.getString("mode")), seed = data.getInt("seed"), poolIds = pool, answers = answers,
        prior = data.getInt("prior"), priorCorrect = data.getInt("priorCorrect"),
        completedKeys = if (data.has("completed")) data.strings("completed").toSet() else emptySet(),
        audioEnabled = data.optBoolean("audio"), reviewOnly = data.optBoolean("reviewOnly"),
        fieldStep = data.optInt("fieldStep",0), activeMillis = data.getLong("activeMillis"), speaking = data.getBoolean("speaking"))
}
