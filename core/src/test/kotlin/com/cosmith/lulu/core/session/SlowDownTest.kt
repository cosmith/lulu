package com.cosmith.lulu.core.session

import com.cosmith.lulu.core.content.Curriculum
import com.cosmith.lulu.core.fsrs.Rating
import com.cosmith.lulu.core.store.CardKey
import com.cosmith.lulu.core.store.CardKind
import com.cosmith.lulu.core.store.Judge
import com.cosmith.lulu.core.store.Profile
import com.cosmith.lulu.core.store.Progress
import com.cosmith.lulu.core.store.V10_RELEASE
import com.cosmith.lulu.core.store.luluScheduler
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Version 10: reading aloud must hold before anything new, stuck cards come back, rushed sounds are taken back. */
class SlowDownTest {
    private val t0 = Instant.parse("2026-11-21T17:00:00Z")
    private val scheduler = luluScheduler()
    private val profile = Profile("p1", "", avatar = 0, createdAt = t0)

    /** Sounds met and answered right on two days, so that they are solid. */
    private fun known(vararg ids: String, start: Instant = t0): Progress {
        var p = Progress()
        var t = start
        for (id in ids) {
            p = p.introduce(Curriculum[id], t)
            for (kind in listOf(CardKind.ListenAndChoose, CardKind.SeeAndSay)) {
                val key = CardKey(id, kind)
                for (day in 0L..3L) {
                    val at = t.plus(Duration.ofDays(day * 4)).plusSeconds(kind.ordinal * 30L)
                    p = p.record(key, Rating.Good, at, if (kind.reading) Judge.Parent else Judge.Tap, scheduler)
                    p = p.record(key, Rating.Good, at.plusSeconds(700), if (kind.reading) Judge.Parent else Judge.Tap, scheduler)
                }
            }
            t = t.plusSeconds(5)
        }
        return p
    }

    private fun firstNew(progress: Progress, now: Instant): Step? {
        val planner = SessionPlanner(profile, Random(1), ZoneOffset.UTC)
        val p = progress
        var t = now
        repeat(30) {
            val step = planner.next(p, t, timeLeft = Duration.ofMinutes(4)) ?: return null
            if (step is Step.Meet) return step
            t = t.plusSeconds(10)
        }
        return null
    }

    @Test
    fun nothingNewWhileReadingAloudIsBelowEightyPercent() {
        val base = known("a", "e_acute", "i")
        val now = t0.plus(Duration.ofDays(20))
        assertNotNull(firstNew(base, now), "reading holds: something new comes")
        // 5 misses in the last 20 reading answers: 75 %.
        var p = base
        val key = CardKey("a", CardKind.SeeAndSay)
        repeat(20) { i ->
            p = p.record(key, if (i % 4 == 0) Rating.Again else Rating.Good, now.minusSeconds(4000L - i * 100), Judge.Parent, scheduler)
        }
        assertEquals(0.75, p.readingSuccess(SessionPlanner.RECENT_READING))
        assertNull(firstNew(p, now.plus(Duration.ofDays(1))))
    }

    @Test
    fun aStuckReadingCardComesBackEvenBeforeItIsDue() {
        var p = known("a", "e_acute", "i")
        val now = t0.plus(Duration.ofDays(20))
        val key = CardKey("i", CardKind.SeeAndSay)
        p = p.record(key, Rating.Again, now, Judge.Parent, scheduler)
        p = p.record(key, Rating.Good, now.plusSeconds(700), Judge.Parent, scheduler)
        p = p.record(key, Rating.Good, now.plusSeconds(1400), Judge.Parent, scheduler)
        p = p.record(key, Rating.Again, now.plusSeconds(2100), Judge.Parent, scheduler)
        p = p.record(key, Rating.Good, now.plusSeconds(2800), Judge.Parent, scheduler)
        assertTrue(p.struggling(key))
        val later = now.plusSeconds(4 * 3600)
        assertTrue(p.card(key)!!.memory.due.isAfter(later))
        val planner = SessionPlanner(profile, Random(1), ZoneOffset.UTC)
        val shown = mutableListOf<CardKey>()
        var t = later
        repeat(6) {
            val step = planner.next(p, t, timeLeft = Duration.ofMinutes(4)) as? Step.Card ?: return@repeat
            shown += step.key
            p = p.record(step.key, Rating.Good, t, Judge.Tap, scheduler)
            t = t.plusSeconds(10)
        }
        assertTrue(key in shown, shown.toString())
    }

    @Test
    fun aSoundIsLearnedUntilItsReadingSettles() {
        var p = Progress().introduce(Curriculum["a"], t0)
        p = p.record(CardKey("a", CardKind.ListenAndChoose), Rating.Good, t0, Judge.Tap, scheduler)
        p = p.record(CardKey("a", CardKind.ListenAndChoose), Rating.Good, t0.plusSeconds(700), Judge.Tap, scheduler)
        p = p.record(CardKey("a", CardKind.SeeAndSay), Rating.Good, t0.plusSeconds(800), Judge.Parent, scheduler)
        p = p.record(CardKey("a", CardKind.SeeAndSay), Rating.Again, t0.plusSeconds(900), Judge.Parent, scheduler)
        assertEquals(listOf("a"), p.soundsInLearning())
        assertTrue(known("a").soundsInLearning().isEmpty())
    }

    @Test
    fun theMigrationTakesBackRushedSoundsOnce() {
        val before = V10_RELEASE.minus(Duration.ofDays(10))
        var p = known("a", "d", "qu", start = before)
        p = p.meet(com.cosmith.lulu.core.content.Syllables.all.first { s -> s.sounds.map { it.id } == listOf("d", "a") }, before)
        val migrated = p.migrated()
        assertEquals(listOf("a"), migrated.introduced)
        assertTrue(migrated.cards.values.none { it.key.itemId == "d" || it.key.itemId == "qu" || it.key.itemId.startsWith("syl:d") })
        assertEquals(p.reviews, migrated.reviews)
        assertEquals(migrated, migrated.migrated())

        // Met again after the release: kept, and its old reviews no longer count.
        val again = V10_RELEASE.plus(Duration.ofDays(3))
        val back = migrated.introduce(Curriculum["d"], again)
        assertEquals(back, back.migrated())
        assertTrue(back.reviewsOf(CardKey("d", CardKind.SeeAndSay)).isEmpty())
        assertFalse(back.struggling(CardKey("d", CardKind.SeeAndSay)))
    }
}
