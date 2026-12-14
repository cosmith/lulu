package com.cosmith.lulu.core.content

/**
 * Syllable shapes, in the order of the progression: consonant-vowel (LA, BU),
 * vowel-consonant (AL, OUF: the inverse pairs, to show that order matters),
 * consonant-vowel-consonant (POUL, FOUR), then two consonants first (TRI, FLA).
 */
enum class SyllableShape { CV, VC, CVC, CCV }

/**
 * A syllable to read, made of sounds the child knows. Many are invented on purpose:
 * POUL is not a word, so the child has to decode it rather than recognise it.
 */
data class Syllable(override val sounds: List<Sound>, val shape: SyllableShape) : Item {
    override val id: String get() = Syllables.PREFIX + sounds.joinToString("-") { it.id }
    override val parts: List<Part> get() = sounds.map { Part(it) }

    /**
     * Spelled so that text-to-speech reads it as one word. Letters put side by side are
     * often spelled out letter by letter (« af » said « a, f »): a syllable that ends on
     * a consonant gets a mute e (AF → « affe », POUL → « poule »), and the vowels that
     * engines spell out alone get a plainer spelling (FE → « feu », FÈ → « fai »).
     */
    override val spoken: String get() = Syllables.spell(sounds)

    /** The same sounds the other way round: FOU and OUF. */
    val inverse: Syllable? get() = when (shape) {
        SyllableShape.CV -> Syllables.find(Syllables.PREFIX + sounds.reversed().joinToString("-") { it.id })
        SyllableShape.VC -> Syllables.find(Syllables.PREFIX + sounds.reversed().joinToString("-") { it.id })
        else -> null
    }
}

/**
 * Every syllable Lulu can ask, built from the sounds of the progression with the
 * spelling rules a beginner can rely on:
 * - hard c and g only before a, o, u, ou, on, an, oi, au (CA, GOU), and soft c and g
 *   only before e, é, è, i (CE, GI);
 * - qu not before u, ou, au;
 * - closing consonants are the ones that are always heard at the end: l, r, f;
 * - two-consonant starts are the French ones: pl, bl, fl, cl, gl, pr, br, tr, dr, fr, vr, cr, gr.
 */
object Syllables {
    const val PREFIX = "syl:"

    private val openVowels = listOf("a", "e_acute", "i", "o", "u", "eu", "ou", "on", "an", "in", "e", "e_grave", "oi", "au", "ai")
    private val closedVowels = listOf("a", "i", "o", "ou", "u", "eu")
    private val finals = listOf("l", "r", "f")
    private val clusterVowels = listOf("a", "e_acute", "i", "o", "u", "eu", "ou", "on", "an", "in", "oi")
    private val clusters = listOf(
        "p" to "l", "b" to "l", "f" to "l", "c" to "l", "g" to "l",
        "p" to "r", "b" to "r", "t" to "r", "d" to "r", "f" to "r", "v" to "r", "c" to "r", "g" to "r",
    )

    /** Consonants that can start a syllable: every consonant of the progression but gn, plus soft c and g. */
    private val onsets: List<Sound> =
        Curriculum.sounds.filter { !it.family.isVowel && it.id !in setOf("gn", "ss", "gu", "ge", "c_cedil", "ph", "x", "k") } +
            Curriculum.contextual.filter { it.id in setOf("c_soft", "g_soft") }

    /** GU and Ç open syllables too (GUI, ÇA), but only consonant-vowel ones. */
    private val openOnsetsOnly: List<Sound> = listOf("gu", "c_cedil").map(Curriculum::get)

    fun fits(consonant: String, vowel: String): Boolean = when (consonant) {
        "c", "g" -> vowel in setOf("a", "o", "u", "ou", "on", "an", "oi", "au")
        "c_soft", "g_soft" -> vowel in setOf("e", "e_acute", "e_grave", "i")
        "qu" -> vowel !in setOf("u", "ou", "au")
        "gu" -> vowel in setOf("e", "e_acute", "i")
        "c_cedil" -> vowel in setOf("a", "o", "u", "ou", "on", "an")
        else -> true
    }

    val all: List<Syllable> by lazy {
        val s = Curriculum::get
        val cv = (onsets + openOnsetsOnly).flatMap { c -> openVowels.filter { fits(c.id, it) }.map { v -> Syllable(listOf(c, s(v)), SyllableShape.CV) } }
        val vc = closedVowels.flatMap { v -> finals.map { c -> Syllable(listOf(s(v), s(c)), SyllableShape.VC) } }
        val cvc = onsets.filter { it.alone }.flatMap { c ->
            // Not the same consonant on both sides (LAL, RAR): odd to read and to hear.
            closedVowels.filter { fits(c.id, it) }.flatMap { v ->
                finals.filter { it != c.id }.map { f -> Syllable(listOf(c, s(v), s(f)), SyllableShape.CVC) }
            }
        }
        val ccv = clusters.flatMap { (a, b) -> clusterVowels.map { v -> Syllable(listOf(s(a), s(b), s(v)), SyllableShape.CCV) } }
        cv + vc + cvc + ccv
    }

    /** How text-to-speech should be given these sounds, read as one syllable. */
    fun spell(sounds: List<Sound>): String = buildString {
        sounds.forEachIndexed { i, sound ->
            val next = sounds.getOrNull(i + 1)
            val last = i == sounds.lastIndex
            append(
                when {
                    // A closing consonant: doubled before a mute e where French spells it so.
                    last && !sound.family.isVowel && i > 0 -> closing(sound, sounds[i - 1])
                    // « fe » and « ve » get spelled out; « feu » is said like a lone e today.
                    sound.id == "e" -> "eu"
                    sound.id == "e_grave" -> "ai"
                    // Before « ai », soft c and g have to be written s and j.
                    sound.id == "c_soft" && next?.id == "e_grave" -> "s"
                    sound.id == "g_soft" && next?.id == "e_grave" -> "j"
                    else -> sound.grapheme
                },
            )
        }
    }

    private fun closing(consonant: Sound, vowel: Sound): String = when (consonant.id) {
        // « ille » says /ij/, « oulle » and « eulle » look odd: one l there.
        "l" -> if (vowel.id in setOf("i", "ou", "eu")) "le" else "lle"
        "r" -> "re"
        "f" -> "ffe"
        else -> consonant.grapheme + "e"
    }

    private val byId: Map<String, Syllable> by lazy { all.associateBy { it.id } }

    fun find(id: String): Syllable? = byId[id]
}
