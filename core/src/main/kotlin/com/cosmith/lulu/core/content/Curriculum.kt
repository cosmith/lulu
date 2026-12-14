package com.cosmith.lulu.core.content

import java.text.Normalizer
import java.util.Locale

/** Families of sounds. Each one gets its own colour in the app. */
enum class SoundFamily {
    /** Oral vowels: a, é, i, o, u, eu, ou (level 1), e (with the consonants you can hold), then è, oi, au, eau, ai. */
    Vowel,

    /** Consonants you can hold: f, ch, j, v, s, l, r (level 2), then z. */
    Continuant,

    /** Nasal vowels: on, an, in, un (level 3), then en, ain, ein, aim, am, em, om, im, um, oin. */
    NasalVowel,

    /** Short consonants and nasal consonants: p, b, t, d, qu, m, n, gn (level 4), then c, g. */
    StopOrNasal;

    val isVowel: Boolean get() = this == Vowel || this == NasalVowel
}

/**
 * Something a child reads: a sound, a syllable or a word. Its id is stored in
 * progress files: sounds use their own id ("ou"), syllables "syl:…", words "word:…".
 */
sealed interface Item {
    val id: String

    /** What is written, in order: sounds, and silent letters shown in grey. */
    val parts: List<Part>

    /** What text-to-speech says for the whole item. */
    val spoken: String

    fun written(lowercase: Boolean): String = parts.joinToString("") { it.written(lowercase) }

    /** The sounds read aloud, without the silent letters. */
    val sounds: List<Sound> get() = parts.mapNotNull { it.sound }
}

/**
 * One part of an item: a sound, or letters that are not pronounced (the t of "lit").
 * [spelling] writes a sound otherwise than its grapheme: a double consonant, the MM of
 * « pomme », is one sound.
 */
data class Part(val sound: Sound?, val silent: String? = null, val spelling: String? = null) {
    init {
        require((sound == null) != (silent == null)) { "a part is a sound or silent letters" }
    }

    fun written(lowercase: Boolean): String {
        val letters = spelling ?: silent ?: return sound!!.written(lowercase)
        return if (lowercase) letters else letters.uppercase(Locale.FRENCH)
    }
}

/**
 * One grapheme-phoneme correspondence, like "ou" → /u/.
 *
 * @param id stable identifier, stored in profiles; never rename one.
 * @param grapheme how it is written, in lower case.
 * @param ipa the phoneme, for the recognizer and for parents.
 * @param ttsText what to give a French text-to-speech engine when no recording exists.
 * It is only a fallback: consonants cannot be said alone by a TTS engine, so for them
 * it gives the sound followed by a short vowel.
 * @param lookalikes ids of sounds that are easy to confuse with this one, used as
 * decoys once the child knows the sound well.
 * @param lowerLookalikes ids of sounds whose lower-case letters look like this one's
 * (b and d, n and u…), used as decoys for solid lower-case cards.
 * @param voice the sound whose recording to play when this one has none of its own
 * ("au" and "eau" sound like "o"): the parent records each sound only once.
 * @param alone false for the contextual sounds (soft c and g), which only appear in
 * syllables and words, never on a card of their own.
 */
data class Sound(
    override val id: String,
    val grapheme: String,
    val ipa: String,
    val family: SoundFamily,
    val level: Int,
    val ttsText: String,
    val lookalikes: List<String> = emptyList(),
    val lowerLookalikes: List<String> = emptyList(),
    val voice: String? = null,
    val alone: Boolean = true,
) : Item {
    override val parts: List<Part> get() = listOf(Part(this))
    override val spoken: String get() = ttsText

    /** Sounds are shown in capitals first. */
    val capitals: String get() = grapheme.uppercase(Locale.FRENCH)

    /** The lower-case letters, which come once the capitals are solid. */
    val lowercase: String get() = grapheme

    override fun written(lowercase: Boolean) = if (lowercase) this.lowercase else capitals

    /**
     * The phoneme as most French speakers say it today, to tell which sounds a child
     * cannot tell apart by ear. Most people no longer make a difference between « un »
     * and « in » (both /ɛ̃/), and a lone « e » is said like « eu ». [ipa] keeps the
     * textbook phoneme.
     */
    val heard: String get() = HEARD_AS[ipa] ?: ipa

    private companion object {
        val HEARD_AS = mapOf("œ̃" to "ɛ̃", "ə" to "ø")
    }
}

/**
 * The sounds of the progression in the spec. Levels 1 to 4 follow the CSEN note of
 * September 2025: the most regular and most frequent correspondences first, and
 * two-letter sounds like "ou" and "ch" early. Level 5 follows the rest of the
 * Sprenger-Charolles and Dehaene progression (Éduscol, 2017): e, z, hard c and g,
 * oi, au and eau, è, ai, en, ain, then er, ez, et, ê, ei, ss, gu, ge, ç, then the other spellings of nasal vowels (ein, aim, am, em, om, im, um) and oin;
 * soft c and g come through syllables and words.
 * Syllables (level 6) and words (level 7) are in [Syllables] and [Words].
 */
/**
 * A key word for a sound that is hard to read, with its picture: ON as in « bonbon ».
 * The picture helps the child find the sound back, and fades away once the sound is read
 * reliably (see [com.cosmith.lulu.core.store.Progress.anchorFor]).
 *
 * @param picture an emoji.
 * @param phrase what Lulu says after the sound, « comme dans bonbon » by default.
 */
data class Anchor(val word: String, val picture: String, val phrase: String = "comme dans $word")

object Curriculum {
    /**
     * A key word for every sound, the classic classroom kind, each with a picture.
     * Sounds of two letters or more show it when they are met; one-letter sounds only
     * when the child gets them wrong or asks for help.
     */
    val anchors: Map<String, Anchor> = mapOf(
        "a" to Anchor("ananas", "🍍"),
        "e_acute" to Anchor("bébé", "👶"),
        "i" to Anchor("lit", "🛏️"),
        "o" to Anchor("moto", "🏍️"),
        "u" to Anchor("lune", "🌙"),
        "eu" to Anchor("feu", "🔥"),
        "ou" to Anchor("loup", "🐺"),
        "f" to Anchor("fée", "🧚"),
        "ch" to Anchor("chat", "🐱"),
        "j" to Anchor("jus", "🧃"),
        "v" to Anchor("vache", "🐄"),
        "s" to Anchor("soleil", "☀️"),
        "l" to Anchor("lion", "🦁"),
        "r" to Anchor("robot", "🤖"),
        "on" to Anchor("bonbon", "🍬"),
        "an" to Anchor("éléphant", "🐘"),
        "in" to Anchor("lapin", "🐰"),
        "p" to Anchor("pomme", "🍎"),
        "b" to Anchor("banane", "🍌"),
        "t" to Anchor("tomate", "🍅"),
        "d" to Anchor("dé", "🎲"),
        "qu" to Anchor("requin", "🦈"),
        "m" to Anchor("mouton", "🐑"),
        "n" to Anchor("nuage", "☁️"),
        "gn" to Anchor("champignon", "🍄"),
        // A hand showing one finger: « un », as when counting.
        "un" to Anchor("un", "☝️", phrase = "comme quand on compte : un !"),
        "e" to Anchor("renard", "🦊"),
        "z" to Anchor("zèbre", "🦓"),
        "c" to Anchor("carotte", "🥕"),
        "g" to Anchor("gâteau", "🎂"),
        "oi" to Anchor("roi", "👑"),
        "au" to Anchor("dinosaure", "🦕"),
        "eau" to Anchor("bateau", "⛵"),
        "e_grave" to Anchor("chèvre", "🐐"),
        "ai" to Anchor("lait", "🥛"),
        "en" to Anchor("dent", "🦷"),
        "ain" to Anchor("pain", "🍞"),
        "er" to Anchor("panier", "🧺"),
        "ez" to Anchor("nez", "👃"),
        "et" to Anchor("jouet", "🧸"),
        "e_circ" to Anchor("fête", "🎉"),
        "ei" to Anchor("neige", "❄️"),
        "ss" to Anchor("poisson", "🐟"),
        "gu" to Anchor("guitare", "🎸"),
        "ge" to Anchor("fromage", "🧀"),
        "c_cedil" to Anchor("garçon", "👦"),
        "ill" to Anchor("chenille", "🐛"),
        "ail" to Anchor("ail", "🧄"),
        "eil" to Anchor("réveil", "⏰"),
        "euil" to Anchor("écureuil", "🐿️"),
        "ouill" to Anchor("grenouille", "🐸"),
        "ph" to Anchor("phoque", "🦭"),
        "ien" to Anchor("chien", "🐶"),
        "ay" to Anchor("crayon", "✏️"),
        "oy" to Anchor("noyau", "🥑"),
        "oeu" to Anchor("cœur", "❤️"),
        "x" to Anchor("taxi", "🚕"),
        "y" to Anchor("stylo", "🖊️"),
        "k" to Anchor("koala", "🐨"),
        "w" to Anchor("kiwi", "🥝"),
        "ein" to Anchor("peinture", "🎨"),
        "aim" to Anchor("faim", "😋", phrase = "comme dans : j'ai faim !"),
        "am" to Anchor("jambe", "🦵"),
        "em" to Anchor("tempête", "⛈️"),
        "om" to Anchor("pompier", "🚒"),
        "im" to Anchor("imprimante", "🖨️"),
        "um" to Anchor("parfum", "🧴"),
        // The duck says « coin coin ».
        "oin" to Anchor("coin", "🦆", phrase = "comme le canard : coin coin !"),
    )

    /** Shown when the sound is met: sounds of two letters or more (OU, ON, AIN…). */
    fun anchorAtMeeting(sound: Sound): Anchor? = anchors[sound.id]?.takeIf { sound.grapheme.length > 1 }

    val sounds: List<Sound> = listOf(
        // 1. Voyelles
        Sound("a", "a", "a", SoundFamily.Vowel, 1, "a"),
        // A lone "é" is spelled out by TTS engines ("e accent aigu"); the word "et" says /e/.
        Sound("e_acute", "é", "e", SoundFamily.Vowel, 1, "et"),
        Sound("i", "i", "i", SoundFamily.Vowel, 1, "i", lowerLookalikes = listOf("j", "l")),
        Sound("o", "o", "o", SoundFamily.Vowel, 1, "o", lookalikes = listOf("ou")),
        Sound("u", "u", "y", SoundFamily.Vowel, 1, "u", lookalikes = listOf("ou"), lowerLookalikes = listOf("n")),
        Sound("eu", "eu", "ø", SoundFamily.Vowel, 1, "eux", lookalikes = listOf("ou", "u")),
        Sound("ou", "ou", "u", SoundFamily.Vowel, 1, "ou", lookalikes = listOf("o", "u", "on")),
        // 2. Consonnes qu'on peut tenir
        Sound("f", "f", "f", SoundFamily.Continuant, 2, "feu", lookalikes = listOf("v"), lowerLookalikes = listOf("t", "l")),
        Sound("ch", "ch", "ʃ", SoundFamily.Continuant, 2, "cheu", lookalikes = listOf("j", "s")),
        Sound("j", "j", "ʒ", SoundFamily.Continuant, 2, "jeu", lookalikes = listOf("ch", "i"), lowerLookalikes = listOf("i")),
        Sound("v", "v", "v", SoundFamily.Continuant, 2, "veu", lookalikes = listOf("f", "u")),
        Sound("s", "s", "s", SoundFamily.Continuant, 2, "ceux", lookalikes = listOf("ch")),
        Sound("l", "l", "l", SoundFamily.Continuant, 2, "leu", lookalikes = listOf("i"), lowerLookalikes = listOf("i", "t")),
        // The e of « le », « je », « de »: early, for the little words of sentences.
        Sound("e", "e", "ə", SoundFamily.Vowel, 2, "e", lookalikes = listOf("eu", "e_acute")),
        Sound("r", "r", "ʁ", SoundFamily.Continuant, 2, "reu", lowerLookalikes = listOf("n")),
        // 3. Consonnes courtes et nasales
        Sound("p", "p", "p", SoundFamily.StopOrNasal, 4, "peu", lookalikes = listOf("b", "t"), lowerLookalikes = listOf("b", "d", "qu")),
        Sound("b", "b", "b", SoundFamily.StopOrNasal, 4, "beu", lookalikes = listOf("p", "d"), lowerLookalikes = listOf("d", "p")),
        Sound("t", "t", "t", SoundFamily.StopOrNasal, 4, "teu", lookalikes = listOf("d", "p"), lowerLookalikes = listOf("f", "l")),
        Sound("d", "d", "d", SoundFamily.StopOrNasal, 4, "deux", lookalikes = listOf("t", "b"), lowerLookalikes = listOf("b", "p")),
        // 4. Voyelles nasales, after the first short consonants, one at a time ("en" waits: it reads "an" or "in")
        Sound("on", "on", "ɔ̃", SoundFamily.NasalVowel, 3, "on", lookalikes = listOf("an", "ou"), lowerLookalikes = listOf("an", "un")),
        Sound("an", "an", "ɑ̃", SoundFamily.NasalVowel, 3, "an", lookalikes = listOf("on", "in"), lowerLookalikes = listOf("on", "un")),
        Sound("in", "in", "ɛ̃", SoundFamily.NasalVowel, 3, "hein", lookalikes = listOf("un", "an")),
        Sound("qu", "qu", "k", SoundFamily.StopOrNasal, 4, "queue", lookalikes = listOf("ou"), lowerLookalikes = listOf("p", "gn")),
        Sound("m", "m", "m", SoundFamily.StopOrNasal, 4, "meu", lookalikes = listOf("n"), lowerLookalikes = listOf("n")),
        Sound("n", "n", "n", SoundFamily.StopOrNasal, 4, "neu", lookalikes = listOf("m", "gn"), lowerLookalikes = listOf("u", "m", "r")),
        Sound("gn", "gn", "ɲ", SoundFamily.StopOrNasal, 4, "gneu", lookalikes = listOf("n"), lowerLookalikes = listOf("qu")),
        // "un" waits until after the short consonants: rare, and said like "in" by most people.
        Sound("un", "un", "œ̃", SoundFamily.NasalVowel, 3, "un", lookalikes = listOf("in", "on"), lowerLookalikes = listOf("an", "on")),
        // 5. Suite de la progression (Sprenger-Charolles et Dehaene)
        Sound("z", "z", "z", SoundFamily.Continuant, 5, "zeu", lookalikes = listOf("s", "j")),
        Sound("c", "c", "k", SoundFamily.StopOrNasal, 5, "queue", lookalikes = listOf("qu", "g"), voice = "qu"),
        Sound("g", "g", "g", SoundFamily.StopOrNasal, 5, "gueu", lookalikes = listOf("c", "qu"), lowerLookalikes = listOf("qu")),
        Sound("oi", "oi", "wa", SoundFamily.Vowel, 5, "oie", lookalikes = listOf("ou", "o")),
        Sound("au", "au", "o", SoundFamily.Vowel, 5, "au", lookalikes = listOf("eau", "ou", "o"), voice = "o"),
        Sound("eau", "eau", "o", SoundFamily.Vowel, 5, "eau", lookalikes = listOf("au", "eu"), voice = "o"),
        // "est" says /ɛ/; a lone "è" would be spelled out like "é".
        Sound("e_grave", "è", "ɛ", SoundFamily.Vowel, 5, "est", lookalikes = listOf("e_acute", "e", "ai")),
        Sound("ai", "ai", "ɛ", SoundFamily.Vowel, 5, "est", lookalikes = listOf("e_grave", "oi"), voice = "e_grave"),
        Sound("en", "en", "ɑ̃", SoundFamily.NasalVowel, 5, "en", lookalikes = listOf("an", "on", "un"), lowerLookalikes = listOf("an", "on"), voice = "an"),
        Sound("ain", "ain", "ɛ̃", SoundFamily.NasalVowel, 5, "hein", lookalikes = listOf("in", "an", "ai"), voice = "in"),
        // É, È et S écrits autrement, et les écritures de G et C qui changent leur son.
        Sound("er", "er", "e", SoundFamily.Vowel, 5, "et", lookalikes = listOf("e_acute", "ez", "et"), voice = "e_acute"),
        Sound("ez", "ez", "e", SoundFamily.Vowel, 5, "et", lookalikes = listOf("e_acute", "er", "et"), voice = "e_acute"),
        // A final « et » says /ɛ/: jouet, poulet.
        Sound("et", "et", "ɛ", SoundFamily.Vowel, 5, "est", lookalikes = listOf("e_grave", "er", "ez"), voice = "e_grave"),
        Sound("e_circ", "ê", "ɛ", SoundFamily.Vowel, 5, "est", lookalikes = listOf("e_grave", "e_acute", "e"), voice = "e_grave"),
        Sound("ei", "ei", "ɛ", SoundFamily.Vowel, 5, "est", lookalikes = listOf("ai", "e_grave", "eu"), voice = "e_grave"),
        Sound("ss", "ss", "s", SoundFamily.Continuant, 5, "ceux", lookalikes = listOf("s", "z"), voice = "s"),
        // GU keeps G hard before e, i; GE says /ʒ/ (orage, nuage, pigeon); Ç keeps C soft.
        Sound("gu", "gu", "g", SoundFamily.StopOrNasal, 5, "gueu", lookalikes = listOf("g", "qu"), voice = "g"),
        Sound("ge", "ge", "ʒ", SoundFamily.Continuant, 5, "jeu", lookalikes = listOf("j", "g"), voice = "j"),
        Sound("c_cedil", "ç", "s", SoundFamily.Continuant, 5, "ceux", lookalikes = listOf("c", "s"), voice = "s"),
        // ILL, AIL, EIL…: the sound /j/ after a vowel. Then PH.
        Sound("ill", "ill", "ij", SoundFamily.Vowel, 5, "ille", lookalikes = listOf("i", "l", "eil")),
        Sound("ail", "ail", "aj", SoundFamily.Vowel, 5, "aïe", lookalikes = listOf("ai", "eil", "a")),
        Sound("eil", "eil", "ɛj", SoundFamily.Vowel, 5, "eille", lookalikes = listOf("ail", "ei", "euil")),
        Sound("euil", "euil", "œj", SoundFamily.Vowel, 5, "œil", lookalikes = listOf("eil", "eu", "ouill")),
        Sound("ouill", "ouill", "uj", SoundFamily.Vowel, 5, "ouille", lookalikes = listOf("ou", "ill", "euil")),
        Sound("ph", "ph", "f", SoundFamily.Continuant, 5, "feu", lookalikes = listOf("f", "p"), voice = "f"),
        // Les autres écritures des voyelles nasales, et OIN. AM, EM, OM, IM, UM : un M devant B ou P.
        Sound("ein", "ein", "ɛ̃", SoundFamily.NasalVowel, 5, "hein", lookalikes = listOf("ain", "in", "en"), voice = "in"),
        Sound("aim", "aim", "ɛ̃", SoundFamily.NasalVowel, 5, "hein", lookalikes = listOf("ain", "am", "im"), voice = "in"),
        Sound("am", "am", "ɑ̃", SoundFamily.NasalVowel, 5, "an", lookalikes = listOf("an", "om", "em"), voice = "an"),
        Sound("em", "em", "ɑ̃", SoundFamily.NasalVowel, 5, "en", lookalikes = listOf("en", "am", "om"), voice = "an"),
        Sound("om", "om", "ɔ̃", SoundFamily.NasalVowel, 5, "on", lookalikes = listOf("on", "am", "um"), voice = "on"),
        Sound("im", "im", "ɛ̃", SoundFamily.NasalVowel, 5, "hein", lookalikes = listOf("in", "um", "am"), voice = "in"),
        Sound("um", "um", "œ̃", SoundFamily.NasalVowel, 5, "un", lookalikes = listOf("un", "im", "om"), voice = "un"),
        // Rarer spellings.
        Sound("ien", "ien", "jɛ̃", SoundFamily.NasalVowel, 5, "ien", lookalikes = listOf("in", "ein", "an")),
        Sound("ay", "ay", "ɛj", SoundFamily.Vowel, 5, "eille", lookalikes = listOf("ai", "oy", "eil")),
        Sound("oy", "oy", "waj", SoundFamily.Vowel, 5, "ouaille", lookalikes = listOf("oi", "ay", "ou")),
        Sound("oeu", "œu", "œ", SoundFamily.Vowel, 5, "eux", lookalikes = listOf("eu", "ou", "oi"), voice = "eu"),
        Sound("x", "x", "ks", SoundFamily.StopOrNasal, 5, "kseu", lookalikes = listOf("s", "z", "k")),
        Sound("y", "y", "i", SoundFamily.Vowel, 5, "i", lookalikes = listOf("i", "j", "v"), voice = "i"),
        Sound("k", "k", "k", SoundFamily.StopOrNasal, 5, "queue", lookalikes = listOf("qu", "c", "x"), voice = "qu"),
        Sound("w", "w", "w", SoundFamily.Vowel, 5, "oui", lookalikes = listOf("v", "ou", "y")),
        Sound("oin", "oin", "wɛ̃", SoundFamily.NasalVowel, 5, "oint", lookalikes = listOf("oi", "in", "on")),
    )

    /**
     * c and g before e, é, è, i: soft, like s and j; s between two vowels: like z. They
     * have no card of their own: a rule screen shows them ([Rules]), then the child meets
     * them in syllables (CE, GI) and words (citron, girafe, rose) once the sounds they
     * stand between are known.
     */
    val contextual: List<Sound> = listOf(
        Sound("c_soft", "c", "s", SoundFamily.Continuant, 5, "ceux", voice = "s", alone = false),
        Sound("g_soft", "g", "ʒ", SoundFamily.Continuant, 5, "jeu", voice = "j", alone = false),
        // S between two vowels says /z/: rose, maison.
        Sound("s_z", "s", "z", SoundFamily.Continuant, 5, "zeu", voice = "z", alone = false),
        // E before two consonants or a final one says /ɛ/: veste, mer, terre.
        Sound("e_open", "e", "ɛ", SoundFamily.Vowel, 5, "est", voice = "e_grave", alone = false),
        // T before « ion » often says /s/: potion, natation.
        Sound("t_s", "t", "s", SoundFamily.Continuant, 5, "ceux", voice = "s", alone = false),
    )

    /** What a contextual sound needs the child to know first. */
    val prerequisites: Map<String, List<String>> = mapOf("c_soft" to listOf("c", "s"), "g_soft" to listOf("g", "j"), "s_z" to listOf("s", "z"), "e_open" to listOf("e", "e_grave"), "t_s" to listOf("t", "s"))

    private val byId = (sounds + contextual).associateBy { it.id }

    operator fun get(id: String): Sound = byId.getValue(id)

    fun find(id: String): Sound? = byId[id]

    /** Any item by its id: a sound, a syllable or a word. */
    fun item(id: String): Item? = when {
        id.startsWith(Syllables.PREFIX) -> Syllables.find(id)
        id.startsWith(Words.PREFIX) -> Words.find(id)
        id.startsWith(Rules.PREFIX) -> Rules.find(id)
        id.startsWith(Sentences.PREFIX) -> Sentences.find(id)
        else -> find(id)
    }

    /**
     * The order in which a child meets the sounds. The sound of the first letter of
     * their first name, when it is one of ours, moves up to third place: the spec
     * places the initial early, without expecting a miracle from it.
     */
    fun orderFor(firstName: String?): List<Sound> {
        val initial = initialSoundOf(firstName) ?: return sounds
        val index = sounds.indexOf(initial)
        if (index <= INITIAL_SLOT) return sounds
        return sounds.toMutableList().apply {
            removeAt(index)
            add(INITIAL_SLOT, initial)
        }
    }

    /**
     * "Élodie" → é, "Charlotte" → ch, "Quentin" → qu, "Oumar" → ou, "Antoine" → an, "Lucas" → l.
     * Letters that do not make the card's sound fall through: "Anna" and "Inès" start
     * with a, i (the n belongs to the next syllable), "Chloé" starts with a /k/ we do not teach.
     */
    fun initialSoundOf(firstName: String?): Sound? {
        val name = firstName?.trim()?.lowercase(Locale.FRENCH)?.takeIf { it.isNotEmpty() } ?: return null
        val plain = stripAccents(name)
        val twoLetters = plain.take(2)
        val third = plain.getOrNull(2)
        // "Aïcha": the diaeresis splits the letters.
        if (name.getOrNull(1) in setOf('ï', 'ë', 'ü')) return sounds.firstOrNull { it.grapheme == plain.take(1) && it.id != "e" }
        val digraph = sounds.firstOrNull { it.grapheme.length == 2 && it.grapheme == twoLetters && it.id !in NOT_INITIAL }
        val digraphHolds = when (digraph?.family) {
            null -> false
            SoundFamily.NasalVowel -> third == null || third !in "aeiouyhnm"
            else -> !(digraph.id == "ch" && third != null && third in "rl")
        }
        if (digraph != null && digraphHolds) return digraph
        // é keeps its accent; other accented first letters (È, Ê) have no card of their own.
        if (name.first() == 'é') return get("e_acute")
        // "Céline", "Gilles": a soft c or g, which has no card of its own.
        if (plain.length > 1 && plain.first() in "cg" && plain[1] in "eiy") return null
        // A plain "e" at the start of a name is rarely the sound of « le » (Emma, Eva).
        return sounds.firstOrNull { it.grapheme.length == 1 && it.grapheme == name.take(1) && it.id != "e" && it.id !in NOT_INITIAL }
    }

    private fun stripAccents(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    private const val INITIAL_SLOT = 2

    /** Spellings that make their sound at the end of a word or before a, o, never at the start of a name (Eric, Ethan, Gérard). */
    private val NOT_INITIAL = setOf("er", "ez", "et", "ei", "ge", "ss", "ay", "oy", "x", "y")
}
