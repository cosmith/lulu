package com.cosmith.lulu.core.session

import com.cosmith.lulu.core.content.Curriculum
import com.cosmith.lulu.core.content.Sound
import com.cosmith.lulu.core.fsrs.Rating
import com.cosmith.lulu.core.store.CardKey
import com.cosmith.lulu.core.store.CardKind
import com.cosmith.lulu.core.store.Judge
import com.cosmith.lulu.core.store.Profile
import com.cosmith.lulu.core.store.Progress
import com.cosmith.lulu.core.store.V12_RELEASE
import com.cosmith.lulu.core.store.luluScheduler
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Version 12: ON, AN and IN come one at a time, each with a key word that fades away. */
class NasalTest {
    private val t0 = Instant.parse("2026-11-21T17:00:00Z")
    private val scheduler = luluScheduler()
    private val profile = Profile("p1", "", avatar = 0, createdAt = t0)

    /** Sounds met and answered right over two weeks, so that they are solid. */
    private fun known(vararg ids: String, start: Instant = t0, progress: Progress = Progress()): Progress {
        var p = progress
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

    /** Met, but its reading card is still shaky. */
    private fun shaky(progress: Progress, id: String, at: Instant): Progress {
        var p = progress.introduce(Curriculum[id], at)
        p = p.record(CardKey(id, CardKind.ListenAndChoose), Rating.Good, at, Judge.Tap, scheduler)
        p = p.record(CardKey(id, CardKind.ListenAndChoose), Rating.Good, at.plusSeconds(700), Judge.Tap, scheduler)
        p = p.record(CardKey(id, CardKind.SeeAndSay), Rating.Good, at.plusSeconds(800), Judge.Parent, scheduler)
        p = p.record(CardKey(id, CardKind.SeeAndSay), Rating.Good, at.plusSeconds(1500), Judge.Parent, scheduler)
        return p
    }

    private fun newSounds(progress: Progress, now: Instant): List<String> {
        val planner = SessionPlanner(profile, Random(1), ZoneOffset.UTC, soundsPerWeek = Int.MAX_VALUE)
        var p = progress
        var t = now
        val met = mutableListOf<String>()
        repeat(120) {
            val step = planner.next(p, t, timeLeft = Duration.ofMinutes(4)) ?: return met
            if (step is Step.Meet) {
                val item = step.item
                p = if (item is Sound && step.lowercase) p.meetLowercase(item, t) else p.meet(item, t)
                if (item is Sound && !step.lowercase) met += item.id
            } else if (step is Step.Card) {
                p = p.record(step.key, Rating.Good, t, Judge.Tap, scheduler)
            }
            t = t.plusSeconds(10)
        }
        return met
    }

    private val level12 = arrayOf("a", "e_acute", "i", "o", "u", "eu", "ou", "f", "ch", "j", "v", "s", "l", "r")

    @Test
    fun theMigrationTakesBackOnAnAndIn() {
        val p = known(*level12, "on", "an", "in", "p")
        val migrated = p.migrated()
        assertEquals(listOf(*level12, "p").toList(), migrated.introduced)
        assertTrue(migrated.cards.values.none { it.key.itemId in setOf("on", "an", "in") })
        assertEquals(p.reviews, migrated.reviews)
        assertEquals(migrated, migrated.migrated())
        // Met again after the release: kept.
        val back = migrated.introduce(Curriculum["on"], V12_RELEASE.plus(Duration.ofDays(1)))
        assertEquals(back, back.migrated())
    }

    @Test
    fun aNasalVowelWaitsUntilTheOneBeforeIsReadReliably() {
        // Soon after the last reviews, so that few cards are due.
        val now = t0.plus(Duration.ofDays(13))
        var p = known(*level12)
        p = shaky(p, "on", now.minus(Duration.ofDays(1)))
        val met = newSounds(p, now)
        assertTrue("an" !in met && "in" !in met, met.toString())
        // Other sounds can come meanwhile (E, then D, P…).
        assertNotNull(met.firstOrNull(), met.toString())

        // Rule screens (the silent H…) are not the point here: shown already.
        val solid = com.cosmith.lulu.core.content.Rules.all.fold(known(*level12, "e", "p", "b", "t", "d", "on")) { p, r -> p.meet(r, t0) }
        assertEquals("an", newSounds(solid, now).firstOrNull())
    }

    @Test
    fun theKeyWordFadesOnceReadingIsSolid() {
        val now = t0.plus(Duration.ofDays(30))
        val key = CardKey("on", CardKind.SeeAndSay)
        assertNotNull(shaky(known(*level12), "on", now).anchorFor(key))
        assertNull(known(*level12, "on").anchorFor(key))
        assertNull(shaky(known(*level12), "on", now).anchorFor(CardKey("on", CardKind.ListenAndChoose)))
        assertNull(known(*level12).anchorFor(CardKey("a", CardKind.SeeAndSay)))
    }

    @Test
    fun everySoundHasAKeyWordThatContainsIt() {
        for (sound in Curriculum.sounds) {
            val anchor = assertNotNull(Curriculum.anchors[sound.id], sound.id)
            assertTrue(sound.grapheme in anchor.word, "${sound.id}: ${anchor.word}")
        }
        assertNull(Curriculum.anchorAtMeeting(Curriculum["a"]))
        assertNotNull(Curriculum.anchorAtMeeting(Curriculum["ou"]))
    }

    @Test
    fun twoNewSoundsAWeekAtMost() {
        val now = t0.plus(Duration.ofDays(13))
        val p = known(*level12)
        val met = mutableListOf<String>()
        var progress = p
        for (day in 0L..6L) {
            val planner = SessionPlanner(profile, Random(day), ZoneOffset.UTC)
            var t = now.plus(Duration.ofDays(day))
            repeat(60) {
                val step = planner.next(progress, t, timeLeft = Duration.ofMinutes(4)) ?: return@repeat
                if (step is Step.Meet) {
                    val item = step.item
                    progress = if (item is Sound && step.lowercase) progress.meetLowercase(item, t) else progress.meet(item, t)
                    if (item is Sound && !step.lowercase) met += item.id
                } else if (step is Step.Card) {
                    progress = progress.record(step.key, Rating.Good, t, Judge.Tap, scheduler)
                }
                t = t.plusSeconds(10)
            }
        }
        assertTrue(met.size <= SessionPlanner.NEW_SOUNDS_PER_WEEK, met.toString())
    }
}
