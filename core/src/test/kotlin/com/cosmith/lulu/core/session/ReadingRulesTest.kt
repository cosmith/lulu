package com.cosmith.lulu.core.session

import com.cosmith.lulu.core.content.Curriculum
import com.cosmith.lulu.core.content.Rules
import com.cosmith.lulu.core.content.Sound
import com.cosmith.lulu.core.content.Syllable
import com.cosmith.lulu.core.content.Words
import com.cosmith.lulu.core.fsrs.Rating
import com.cosmith.lulu.core.store.CardKey
import com.cosmith.lulu.core.store.CardKind
import com.cosmith.lulu.core.store.Judge
import com.cosmith.lulu.core.store.Profile
import com.cosmith.lulu.core.store.Progress
import com.cosmith.lulu.core.store.luluScheduler
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Soft C and G, S between vowels: a rule screen first, then syllables and words that contrast them. */
class ReadingRulesTest {
    private val t0 = Instant.parse("2026-11-21T17:00:00Z")
    private val scheduler = luluScheduler()
    private val profile = Profile("p1", "", avatar = 0, createdAt = t0)

    private fun known(vararg ids: String): Progress {
        var p = Progress()
        for ((n, id) in ids.withIndex()) {
            val t = t0.plusSeconds(n * 5L)
            p = p.introduce(Curriculum[id], t)
            for (kind in listOf(CardKind.ListenAndChoose, CardKind.SeeAndSay)) {
                val key = CardKey(id, kind)
                for (day in 0L..3L) {
                    val at = t.plus(Duration.ofDays(day * 4)).plusSeconds(kind.ordinal * 30L)
                    p = p.record(key, Rating.Good, at, Judge.Tap, scheduler)
                    p = p.record(key, Rating.Good, at.plusSeconds(700), Judge.Tap, scheduler)
                }
            }
        }
        return p
    }

    @Test
    fun theRuleComesBeforeAnySyllableThatNeedsIt() {
        val p0 = known("a", "e_acute", "i", "o", "u", "ou", "f", "s", "l", "r", "p", "c", "t", "on")
        val planner = SessionPlanner(profile, Random(3), ZoneOffset.UTC)
        var p = p0
        var t = t0.plus(Duration.ofDays(13))
        val met = mutableListOf<String>()
        repeat(200) {
            val step = planner.next(p, t, timeLeft = Duration.ofMinutes(4)) ?: return@repeat
            if (step is Step.Meet) {
                met += step.item.id
                val item = step.item
                p = if (item is Sound && step.lowercase) p.meetLowercase(item, t) else p.meet(item, t)
            } else if (step is Step.Card) {
                p = p.record(step.key, Rating.Good, t, Judge.Tap, scheduler)
            }
            t = t.plusSeconds(if (it % 20 == 19) 86_400L else 10L)
        }
        val rule = met.indexOf("rule:c_soft")
        assertTrue(rule >= 0, met.toString())
        val firstSoft = met.indexOfFirst { id -> id.startsWith("syl:") && "c_soft" in id }
        assertTrue(firstSoft == -1 || firstSoft > rule, met.toString())
    }

    @Test
    fun aSoftCSyllableIsAskedAgainstAHardOne() {
        var p = known("a", "e_acute", "i", "o", "s", "c", "t")
        for (r in Rules.all) p = p.meet(r, t0)
        val ci = Curriculum.item("syl:c_soft-i") as Syllable
        p = p.meet(ci, t0.plus(Duration.ofDays(13)))
        val key = CardKey(ci.id, CardKind.ListenAndChoose)
        repeat(3) { i -> p = p.record(key, Rating.Good, t0.plus(Duration.ofDays(13L + i * 5)), Judge.Tap, scheduler) }
        val planner = SessionPlanner(profile, Random(5), ZoneOffset.UTC)
        var t = t0.plus(Duration.ofDays(40))
        repeat(40) {
            val step = planner.next(p, t, timeLeft = Duration.ofMinutes(4))
            if (step is Step.ListenAndChoose && step.item.id == ci.id) {
                assertTrue(step.choices.any { c -> c.sounds.first().id == "c" }, step.choices.map { it.id }.toString())
                return
            }
            if (step is Step.Card) p = p.record(step.key, Rating.Good, t, Judge.Tap, scheduler)
            t = t.plusSeconds(10)
        }
        error("CI was not asked")
    }

    @Test
    fun newSpellingsAndDoubleConsonants() {
        assertEquals("POMME", Words.find("word:pomme")!!.written(false))
        assertEquals(listOf("p", "o", "m"), Words.find("word:pomme")!!.sounds.map { it.id })
        assertEquals(listOf("r", "o", "s_z"), Words.find("word:rose")!!.sounds.map { it.id })
        assertNotNull(Curriculum.item("rule:s_z"))
        assertNotNull(Curriculum.item("syl:gu-i"))
        assertNotNull(Curriculum.item("syl:c_cedil-a"))
        assertEquals(null, Curriculum.item("syl:ss-a"))
        assertEquals(null, Curriculum.initialSoundOf("Eric")?.id?.takeIf { it == "er" })
    }

    @Test
    fun wordsNeedTheirRules() {
        fun needed(word: String) = Rules.needed(Words.find(Words.PREFIX + word)!!).map { it.id }
        assertEquals(listOf("rule:h"), needed("hibou"))
        assertEquals(listOf("rule:s_z"), needed("rose"))
        assertEquals(listOf("rule:ent"), needed("chantent"))
        assertEquals(emptyList(), needed("dent"))
    }
}
