package de.luma.quest

import androidx.room.withTransaction
import de.luma.course.CoursePart
import de.luma.course.Packs
import de.luma.course.json
import de.luma.data.LumaDatabase
import de.luma.domain.Cue
import de.luma.domain.FocusSettings

data class CelebrationOptions(
    val levels: Boolean = true, val ranks: Boolean = true,
    val fewerParticles: Boolean = false, val sounds: Boolean = true
)

enum class RoundKind { TRAINER, COURSE, GRAMMAR, DIALOGUE, MINI }
data class RoundRef(val id: String, val kind: RoundKind)
data class Score(val right: Int,val total: Int)
data class RoundReport(
    val round: RoundRef, val anchor: Int, val endXp: Int, val base: Int = 0,
    val quest: Int = 0, val combo: Int = 0, val missions: List<String> = emptyList(),
    val badges: List<String> = emptyList(), val best: Int = 0, val streak: Int = 0,
    val firstLevel: Int? = null, val lastLevel: Int? = null, val score: Score? = null,
    val promotions: List<Rank> = Rank.entries.filter { it.from > (firstLevel ?: Int.MAX_VALUE) && it.from <= (lastLevel ?: 0) },
    val deep: Boolean = false
) {
    val earned get() = base + quest + combo
    val level get() = JourneyLevel.at(endXp,anchor)
    val advanced get() = firstLevel != null && lastLevel != null
    fun display(options: CelebrationOptions, focus: FocusSettings, game: QuestOptions,
                systemMotion: Boolean, deep: Boolean): Show? {
        if (!advanced || score == null || !game.enabled || !game.ranks || !focus.animate || !systemMotion) return null
        val rank = options.ranks && promotions.isNotEmpty()
        if (!rank && !options.levels) return null
        val quiet = focus.focus || deep || this.deep
        val cue = if (quiet || !game.chimes || !options.sounds || !focus.sounds || focus.volume == 0) null
            else if (!rank) Cue.LEVEL else when (promotions.last()) {
                Rank.NOVICE -> Cue.LEVEL
                Rank.EXPLORER -> Cue.EXPLORER
                Rank.ADVENTURER -> Cue.ADVENTURER
                Rank.SCHOLAR -> Cue.SCHOLAR
                Rank.MASTER -> Cue.MASTER
                Rank.LEGEND -> Cue.LEGEND
            }
        return Show(rank,options.levels,quiet,options.fewerParticles || quiet,cue)
    }
}
data class Show(val rank: Boolean,val levels: Boolean,val quiet: Boolean,val reduced: Boolean,val cue: Cue?)

/** Only records deltas committed by the existing XP and quest transactions. Never grants rewards. */
class CelebrationStore(private val db: LumaDatabase) {
    private val dao = db.course()
    private suspend fun key(kind: RoundKind) = "celebration/${checkNotNull(db.dao().settings()).courseId}/$kind"
    private suspend fun read(key: String) = dao.part(key)?.let { json.fromJson(it,RoundReport::class.java) }
    private suspend fun put(key: String,value: Any) = dao.put(CoursePart(key,json.toJson(value)))
    suspend fun options() = dao.part("celebration/options")?.let {
        json.fromJson(it,CelebrationOptions::class.java)
    } ?: CelebrationOptions()
    suspend fun configure(change: (CelebrationOptions) -> CelebrationOptions) = db.withTransaction {
        change(options()).also { put("celebration/options",it) }
    }

    // One bounded working slot per course and type. Paused rounds can be interleaved.
    internal suspend fun add(ref: RoundRef,old: Journey,next: Journey,base: Int,wins: List<Mission>,
                             badges: List<String>,streak: Int,score: Score?,deepXp: Int? = null) {
        val combo = next.comboXp - old.comboXp
        val prize = next.questXp - old.questXp
        val delta = base + combo + prize
        if (delta == 0 && next.best == old.best && badges.isEmpty() && streak == 0 && score == null) return
        val slot = key(ref.kind)
        val total = db.dao().xp() + next.bonus
        val prior = read(slot)?.takeIf { it.round == ref } ?: RoundReport(ref,next.anchor,total)
        // Compare only this award. A level earned in a different paused round must never be shown twice.
        val before = JourneyLevel.at((total-delta).coerceAtLeast(0),next.anchor)
        val after = JourneyLevel.at(total,next.anchor)
        val up = next.options.enabled && next.options.ranks && after.number > before.number
        val result = prior.copy(endXp = total,base = deepXp ?: (prior.base+base),deep = deepXp != null,
            promotions = if (up) prior.promotions + Rank.entries.filter {
                it.from > before.number && it.from <= after.number
            } else prior.promotions,combo = prior.combo+combo,
            quest = prior.quest+prize, missions = prior.missions + wins.map {
                (if (it.weekly) "Woche" else "Tag") + " · " + it.target.label + "  +${it.reward} XP"
            }, badges = (prior.badges+badges).distinct(),
            best = if (next.best > old.best) next.best else prior.best,
            streak = maxOf(prior.streak,streak),
            firstLevel = prior.firstLevel ?: before.number.takeIf { up },
            lastLevel = if (up) after.number else prior.lastLevel,score = score)
        if (score == null) put(slot,result) else {
            dao.discard(slot)
            put(READY,result)
        }
    }

    suspend fun finishDeep(id: String,score: Score) = db.withTransaction {
        val pack = Packs[checkNotNull(db.dao().settings()).courseId]
        if (db.dao().checkpoint(pack.slot)?.sessionId != id) return@withTransaction
        val j = checkNotNull(db.quests().journey())
        val earned = db.dao().deepXp(id)
        add(RoundRef(id,RoundKind.TRAINER),j,j,0,emptyList(),emptyList(),0,score,earned)
        db.dao().clearRound(id)
    }

    suspend fun ready() = read(READY)
    // Commit consumption before the first frame. Process death can never replay a started show.
    suspend fun take(id: String): RoundReport? = db.withTransaction {
        val report = ready()?.takeIf { it.round.id == id } ?: return@withTransaction null
        dao.discard(READY)
        report
    }
    private companion object { const val READY = "celebration/ready" }
}
