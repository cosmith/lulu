package com.cosmith.lulu.core.session

import com.cosmith.lulu.core.content.Curriculum
import com.cosmith.lulu.core.content.Word
import com.cosmith.lulu.core.content.Words
import com.cosmith.lulu.core.content.pictureAfterReading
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "Lire et choisir l'image" and "écrire le mot". */
class WordExercisesTest {
    private val t0 = Instant.parse("2027-01-01T10:00:00Z")
    private val scheduler = luluScheduler()
    private val loup = Words.find("word:loup")!!
    private val planner = SessionPlanner(Profile("p", "", 0, t0), Random(1), ZoneOffset.UTC)
    private val allSounds = Curriculum.sounds.fold(Progress()) { p, s -> p.introduce(s, t0) }

    private fun Progress.twice(word: Word, kind: CardKind, at: Instant) =
        record(CardKey(word.id, kind), Rating.Good, at, Judge.Tap, scheduler)
            .record(CardKey(word.id, kind), Rating.Good, at.plusSeconds(700), Judge.Tap, scheduler)

    @Test
    fun aWordIsReadAloudThenAloneThenWritten() {
        val pick = CardKey(loup.id, CardKind.ReadAndPick)
        val build = CardKey(loup.id, CardKind.Build)
        var p = Progress().meet(loup, t0)
        assertNull(p.card(pick))
        p = p.twice(loup, CardKind.SeeAndSay, t0)
        assertNotNull(p.card(pick))
        assertNull(p.card(build))
        p = p.twice(loup, CardKind.ReadAndPick, t0.plusSeconds(3600))
        assertNotNull(p.card(build))
        // Little words have no picture: neither exercise.
        val le = Words.find("word:le")!!
        p = p.meet(le, t0).twice(le, CardKind.SeeAndSay, t0)
        assertNull(p.card(CardKey(le.id, CardKind.ReadAndPick)))
    }

    @Test
    fun aWordKnownBeforeTheseExercisesGetsThemAtItsNextReading() {
        val see = CardKey(loup.id, CardKind.SeeAndSay)
        val pick = CardKey(loup.id, CardKind.ReadAndPick)
        var p = Progress().meet(loup, t0)
        var t = t0
        repeat(6) {
            p = p.record(see, Rating.Good, t, Judge.Parent, scheduler)
            p = p.copy(cards = p.cards - pick.id) // as saved by version 16
            t = p.card(see)!!.memory.due
        }
        p = p.record(see, Rating.Good, t, Judge.Parent, scheduler)
        assertNotNull(p.card(pick))
        assertFalse(p.retired(pick)) // asked even though the word is solid
        p = p.twice(loup, CardKind.ReadAndPick, t)
        assertTrue(p.retired(pick))
        assertNotNull(p.card(CardKey(loup.id, CardKind.Build)))
    }

    @Test
    fun picturesAreThreeAndTellApart() {
        for (word in Words.all.filter { it.pictureAfterReading != null }) {
            for (card in listOf(null, Progress().meet(word, t0).twice(word, CardKind.ReadAndPick, t0).card(CardKey(word.id, CardKind.ReadAndPick)))) {
                val choices = planner.pictureChoices(word, card, Progress())
                assertEquals(3, choices.size, word.text)
                assertTrue(word in choices)
                for (a in choices) for (b in choices) if (a != b) assertFalse(Words.picturesAlike(a, b), "${a.text} ${b.text}")
            }
        }
    }

    @Test
    fun tilesSpellTheWordInOneWayOnly() {
        val words = Words.all.filter { it.buildable }
        assertTrue(words.size > 90, "${words.size} words to write")
        assertFalse(Words.find("word:taureau")!!.buildable) // AU and EAU
        for (word in words) for (lower in listOf(false, true)) {
            val tiles = planner.tilesFor(word, null, allSounds, lower)
            val needed = word.parts.filter { it.sound != null }.map { it.written(lower) }.toSet()
            val written = tiles.map { it.written(lower) }
            assertEquals(written.distinct(), written)
            assertTrue(written.containsAll(needed), word.text)
            assertEquals(1, tiles.size - needed.size, word.text)
            assertTrue(tiles.size <= SessionPlanner.MAX_TILES)
            val heard = word.sounds.map { it.heard }
            assertTrue(tiles.filter { it.written(lower) !in needed }.none { it.sound!!.heard in heard }, word.text)
        }
    }

    @Test
    fun aSessionAsksThem() {
        val few = listOf("l", "ou", "a", "ch").fold(Progress()) { p, id -> p.introduce(Curriculum[id], t0) }
        var p = few.meet(loup, t0).twice(loup, CardKind.SeeAndSay, t0)
        val later = t0.plus(Duration.ofDays(1))
        val kinds = mutableSetOf<String>()
        repeat(120) {
            val step = planner.next(p, later.plusSeconds(it * 10L)) as? Step.Card ?: return@repeat
            kinds += step::class.simpleName!!
            p = p.record(step.key, Rating.Good, later.plusSeconds(it * 10L), Judge.Tap, scheduler)
        }
        assertTrue("ReadAndPick" in kinds && "Build" in kinds, kinds.toString())
    }

    @Test
    fun oneSlipIsHardTwoAreAgain() {
        assertEquals(listOf(Rating.Good, Rating.Hard, Rating.Again, Rating.Again), (0..3).map(Ratings::build))
    }
}
