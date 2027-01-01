package com.cosmith.lulu.core.content

/** How hard a word is to decode, which decides when it can come. */
enum class WordShape {
    /** Only open syllables (consonant-vowel), silent letters aside: vélo, chou, lapin. */
    Open,

    /** A syllable closed by a consonant: jour, lune, tomate. */
    Closed,

    /** Two consonants in a row in a syllable: trou, fleur, chèvre. */
    Cluster,
}

/**
 * The picture shown once an item has been read: a word's or a sentence's. Little words
 * (le, et, une) have none.
 */
val Item.pictureAfterReading: String?
    get() = when (this) {
        is Word -> picture.takeIf { it.isNotBlank() }
        is Sentence -> picture
        else -> null
    }

/**
 * A word to read, cut into the sounds the child knows. [tool] marks the little words
 * (le, la, et, est, une…) that hold sentences together; they have no picture. Silent letters are shown in
 * grey, as in French first readers. Its [picture] comes only after the child has
 * read it, never before, so that the child decodes instead of guessing.
 */
data class Word(val text: String, override val parts: List<Part>, val picture: String, val tool: Boolean = false) : Item {
    override val id: String get() = Words.PREFIX + text
    override val spoken: String get() = text

    val shape: WordShape
        get() {
            val consonant = sounds.map { !it.family.isVowel }
            var shape = WordShape.Open
            for (i in consonant.indices) {
                if (!consonant[i]) continue
                val next = consonant.getOrNull(i + 1)
                when {
                    next == null -> shape = maxOf(shape, WordShape.Closed)
                    next && Words.isCluster(sounds[i], sounds[i + 1]) -> return WordShape.Cluster
                    next -> shape = maxOf(shape, WordShape.Closed)
                }
            }
            return shape
        }
}

private const val MAX_SOUNDS_TO_BUILD = 6

/**
 * The child can write this syllable or this word (one with a picture) from its sounds:
 * a few sounds, and never two spellings of one sound (AU and EAU in « taureau »), which
 * the ear cannot tell apart.
 */
val Item.buildable: Boolean
    get() {
        if (this !is Syllable && !(this is Word && pictureAfterReading != null)) return false
        val spellings = parts.filter { it.sound != null }.groupBy({ it.sound!!.heard }, { it.written(true) })
        return sounds.size in 2..MAX_SOUNDS_TO_BUILD && spellings.values.all { it.distinct().size == 1 }
    }

/**
 * Words a 3-year-old knows, decodable with the sounds of the progression, each with
 * a picture. Only words whose spelling follows rules the child has met: no s read
 * /z/ between vowels, no double consonants, no ill or ph.
 */
object Words {
    const val PREFIX = "word:"

    private val clusterPairs = setOf(
        "pl", "bl", "fl", "cl", "gl", "pr", "br", "tr", "dr", "fr", "vr", "cr", "gr",
    )

    fun isCluster(a: Sound, b: Sound): Boolean = (a.grapheme + b.grapheme) in clusterPairs && b.id in setOf("l", "r")

    /** Parts are sound ids; letters in parentheses are silent; « m=mm » is the sound m written mm. */
    internal fun w(text: String, picture: String, vararg parts: String): Word = build(text, picture, false, parts)

    private fun tool(text: String, vararg parts: String): Word = build(text, "", true, parts)

    private fun build(text: String, picture: String, tool: Boolean, parts: Array<out String>): Word {
        val built = parts.map { p ->
            when {
                p.startsWith("(") -> Part(null, p.removeSurrounding("(", ")"))
                "=" in p -> Part(Curriculum[p.substringBefore("=")], spelling = p.substringAfter("="))
                else -> Part(Curriculum[p])
            }
        }
        val word = Word(text, built, picture, tool)
        require(word.written(lowercase = true) == text) { "$text is spelled ${word.written(true)}" }
        return word
    }

    /** The little words of sentences, read before the sentences that use them. */
    val tools: List<Word> = listOf(
        tool("le", "l", "e"),
        tool("la", "l", "a"),
        tool("de", "d", "e"),
        tool("il", "i", "l"),
        tool("a", "a"),
        tool("les", "l", "e_acute=es"),
        tool("et", "e_acute=et"),
        tool("est", "e_grave=e", "(st)"),
        tool("elle", "e_grave=e", "l=ll", "(e)"),
        tool("une", "u", "n", "(e)"),
        tool("un", "un"),
    )

    val all: List<Word> = tools + listOf(
        // Open syllables only
        w("fou", "🤪", "f", "ou"),
        w("chou", "🥬", "ch", "ou"),
        w("jeu", "🎮", "j", "eu"),
        w("feu", "🔥", "f", "eu"),
        w("dé", "🎲", "d", "e_acute"),
        w("lit", "🛏️", "l", "i", "(t)"),
        w("riz", "🍚", "r", "i", "(z)"),
        w("rat", "🐀", "r", "a", "(t)"),
        w("chat", "🐱", "ch", "a", "(t)"),
        w("loup", "🐺", "l", "ou", "(p)"),
        w("nid", "🪺", "n", "i", "(d)"),
        w("vélo", "🚲", "v", "e_acute", "l", "o"),
        w("moto", "🏍️", "m", "o", "t", "o"),
        w("lama", "🦙", "l", "a", "m", "a"),
        w("bébé", "👶", "b", "e_acute", "b", "e_acute"),
        w("papa", "👨", "p", "a", "p", "a"),
        w("maman", "👩", "m", "a", "m", "an"),
        w("dodo", "😴", "d", "o", "d", "o"),
        w("tutu", "🩰", "t", "u", "t", "u"),
        w("judo", "🥋", "j", "u", "d", "o"),
        w("radio", "📻", "r", "a", "d", "i", "o"),
        w("piano", "🎹", "p", "i", "a", "n", "o"),
        w("mouton", "🐑", "m", "ou", "t", "on"),
        w("bonbon", "🍬", "b", "on", "b", "on"),
        w("lapin", "🐰", "l", "a", "p", "in"),
        w("sapin", "🎄", "s", "a", "p", "in"),
        w("lion", "🦁", "l", "i", "on"),
        w("souris", "🐭", "s", "ou", "r", "i", "(s)"),
        w("dent", "🦷", "d", "en", "(t)"),
        w("melon", "🍈", "m", "e", "l", "on"),
        w("fée", "🧚", "f", "e_acute", "(e)"),
        w("épée", "🗡️", "e_acute", "p", "e_acute", "(e)"),
        w("café", "☕", "c", "a", "f", "e_acute"),
        w("cadeau", "🎁", "c", "a", "d", "eau"),
        w("bateau", "⛵", "b", "a", "t", "eau"),
        w("seau", "🪣", "s", "eau"),
        w("chameau", "🐫", "ch", "a", "m", "eau"),
        w("chapeau", "🎩", "ch", "a", "p", "eau"),
        w("taureau", "🐂", "t", "au", "r", "eau"),
        w("roi", "🤴", "r", "oi"),
        w("bois", "🪵", "b", "oi", "(s)"),
        w("lait", "🥛", "l", "ai", "(t)"),
        w("balai", "🧹", "b", "a", "l", "ai"),
        w("pain", "🍞", "p", "ain"),
        w("main", "✋", "m", "ain"),
        w("bain", "🛁", "b", "ain"),
        // A syllable closed by a consonant
        w("jour", "☀️", "j", "ou", "r"),
        w("tour", "🗼", "t", "ou", "r"),
        w("mur", "🧱", "m", "u", "r"),
        w("sac", "👜", "s", "a", "c"),
        w("lac", "🏞️", "l", "a", "c"),
        w("bus", "🚌", "b", "u", "s"),
        w("lune", "🌙", "l", "u", "n", "(e)"),
        w("pile", "🔋", "p", "i", "l", "(e)"),
        w("robe", "👗", "r", "o", "b", "(e)"),
        w("poule", "🐔", "p", "ou", "l", "(e)"),
        w("vache", "🐄", "v", "a", "ch", "(e)"),
        w("bouche", "👄", "b", "ou", "ch", "(e)"),
        w("douche", "🚿", "d", "ou", "ch", "(e)"),
        w("soupe", "🍲", "s", "ou", "p", "(e)"),
        w("route", "🛣️", "r", "ou", "t", "(e)"),
        w("loupe", "🔍", "l", "ou", "p", "(e)"),
        w("tomate", "🍅", "t", "o", "m", "a", "t", "(e)"),
        w("banane", "🍌", "b", "a", "n", "a", "n", "(e)"),
        w("salade", "🥗", "s", "a", "l", "a", "d", "(e)"),
        w("tulipe", "🌷", "t", "u", "l", "i", "p", "(e)"),
        w("olive", "🫒", "o", "l", "i", "v", "(e)"),
        w("pirate", "🏴‍☠️", "p", "i", "r", "a", "t", "(e)"),
        w("tortue", "🐢", "t", "o", "r", "t", "u", "(e)"),
        w("cheval", "🐴", "ch", "e", "v", "a", "l"),
        w("renard", "🦊", "r", "e", "n", "a", "r", "(d)"),
        w("canard", "🦆", "c", "a", "n", "a", "r", "(d)"),
        w("étoile", "⭐", "e_acute", "t", "oi", "l", "(e)"),
        w("voiture", "🚗", "v", "oi", "t", "u", "r", "(e)"),
        w("poire", "🍐", "p", "oi", "r", "(e)"),
        w("miroir", "🪞", "m", "i", "r", "oi", "r"),
        w("girafe", "🦒", "g_soft", "i", "r", "a", "f", "(e)"),
        // Two consonants in a row
        w("trou", "🕳️", "t", "r", "ou"),
        w("fleur", "🌸", "f", "l", "eu", "r"),
        w("train", "🚆", "t", "r", "ain"),
        w("flèche", "🏹", "f", "l", "e_grave", "ch", "(e)"),
        w("chèvre", "🐐", "ch", "e_grave", "v", "r", "(e)"),
        w("zèbre", "🦓", "z", "e_grave", "b", "r", "(e)"),
        w("citron", "🍋", "c_soft", "i", "t", "r", "on"),
        w("glace", "🍦", "g", "l", "a", "c_soft", "(e)"),
        w("tigre", "🐯", "t", "i", "g", "r", "(e)"),
        // É, È and S written otherwise
        w("nez", "👃", "n", "ez"),
        w("panier", "🧺", "p", "a", "n", "i", "er"),
        w("rocher", "🪨", "r", "o", "ch", "er"),
        w("jouet", "🧸", "j", "ou", "et"),
        w("poulet", "🍗", "p", "ou", "l", "et"),
        w("fête", "🎉", "f", "e_circ", "t", "(e)"),
        w("forêt", "🌲", "f", "o", "r", "e_circ", "(t)"),
        w("neige", "❄️", "n", "ei", "g_soft", "(e)"),
        w("baleine", "🐋", "b", "a", "l", "ei", "n", "(e)"),
        w("poisson", "🐟", "p", "oi", "ss", "on"),
        w("tasse", "🍵", "t", "a", "ss", "(e)"),
        w("rose", "🌹", "r", "o", "s_z", "(e)"),
        w("maison", "🏠", "m", "ai", "s_z", "on"),
        w("valise", "🧳", "v", "a", "l", "i", "s_z", "(e)"),
        w("fraise", "🍓", "f", "r", "ai", "s_z", "(e)"),
        w("cerise", "🍒", "c_soft", "e", "r", "i", "s_z", "(e)"),
        // Double consonants: one sound
        w("pomme", "🍎", "p", "o", "m=mm", "(e)"),
        w("balle", "⚽", "b", "a", "l=ll", "(e)"),
        w("bulle", "🫧", "b", "u", "l=ll", "(e)"),
        w("patte", "🐾", "p", "a", "t=tt", "(e)"),
        w("carotte", "🥕", "c", "a", "r", "o", "t=tt", "(e)"),
        // G and C that keep or change their sound
        w("guitare", "🎸", "gu", "i", "t", "a", "r", "(e)"),
        w("pigeon", "🐦", "p", "i", "ge", "on"),
        w("nuage", "☁️", "n", "u", "a", "ge"),
        w("fromage", "🧀", "f", "r", "o", "m", "a", "ge"),
        w("bagage", "🧳", "b", "a", "g", "a", "ge"),
        // ILL, AIL, EIL, EUIL, OUILL
        w("fille", "👧", "f", "ill", "(e)"),
        w("chenille", "🐛", "ch", "e", "n", "ill", "(e)"),
        w("gorille", "🦍", "g", "o", "r", "ill", "(e)"),
        w("ail", "🧄", "ail"),
        w("paille", "🥤", "p", "ail", "(le)"),
        w("éventail", "🪭", "e_acute", "v", "en", "t", "ail"),
        w("réveil", "⏰", "r", "e_acute", "v", "eil"),
        w("soleil", "☀️", "s", "o", "l", "eil"),
        w("abeille", "🐝", "a", "b", "eil", "(le)"),
        w("oreille", "👂", "o", "r", "eil", "(le)"),
        w("écureuil", "🐿️", "e_acute", "c", "u", "r", "euil"),
        w("feuille", "🍃", "f", "euil", "(le)"),
        w("grenouille", "🐸", "g", "r", "e", "n", "ouill", "(e)"),
        w("citrouille", "🎃", "c_soft", "i", "t", "r", "ouill", "(e)"),
        // PH and the silent H
        w("phoque", "🦭", "ph", "o", "qu", "(e)"),
        w("dauphin", "🐬", "d", "au", "ph", "in"),
        w("éléphant", "🐘", "e_acute", "l", "e_acute", "ph", "an", "(t)"),
        w("hibou", "🦉", "(h)", "i", "b", "ou"),
        w("hérisson", "🦔", "(h)", "e_acute", "r", "i", "ss", "on"),
        w("hippopotame", "🦛", "(h)", "i", "p=pp", "o", "p", "o", "t", "a", "m", "(e)"),
        // Rarer spellings
        w("chien", "🐶", "ch", "ien"),
        w("magicien", "🧙", "m", "a", "g_soft", "i", "c_soft", "ien"),
        w("crayon", "✏️", "c", "r", "ay", "on"),
        w("noyau", "🥑", "n", "oy", "au"),
        w("cœur", "❤️", "c", "oeu", "r"),
        w("œuf", "🥚", "oeu", "f"),
        w("taxi", "🚕", "t", "a", "x", "i"),
        w("boxe", "🥊", "b", "o", "x", "(e)"),
        w("stylo", "🖊️", "s", "t", "y", "l", "o"),
        w("koala", "🐨", "k", "o", "a", "l", "a"),
        w("kangourou", "🦘", "k", "an", "g", "ou", "r", "ou"),
        w("kiwi", "🥝", "k", "i", "w", "i"),
        // E read È, T read S, silent ENT
        w("mer", "🌊", "m", "e_open", "r"),
        w("veste", "🧥", "v", "e_open", "s", "t", "(e)"),
        w("terre", "🌍", "t", "e_open", "r=rr", "(e)"),
        w("potion", "🧪", "p", "o", "t_s", "i", "on"),
        w("natation", "🏊", "n", "a", "t", "a", "t_s", "i", "on"),
        w("chantent", "🎶", "ch", "an", "t", "(ent)"),
        w("garçon", "👦", "g", "a", "r", "c_cedil", "on"),
        w("glaçon", "🧊", "g", "l", "a", "c_cedil", "on"),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): Word? = byId[id]

    /** Words whose pictures a child could take for one another: never offered side by side. */
    private val alike: List<Set<String>> = listOf(
        "rat souris", "sapin forêt bois feuille", "jour soleil", "valise bagage sac panier", "papa maman garçon fille bébé roi",
        "poule poulet canard pigeon", "lait tasse café paille", "bain douche", "fleur rose tulipe", "mer lac route baleine poisson dauphin bateau",
        "lion tigre chat", "loup renard chien", "jeu dé", "robe tutu", "cheval zèbre", "chapeau magicien", "nuage neige glaçon",
        "crayon stylo", "fée magicien", "lit dodo", "patte main", "œuf poule nid", "salade chou", "cerise pomme fraise",
        "tour maison", "train bus voiture", "riz soupe", "judo boxe", "mer natation", "poire pomme", "chameau lama", "phoque baleine dauphin",
    ).map { it.split(" ").toSet() }

    fun picturesAlike(a: Word, b: Word): Boolean =
        a.picture == b.picture || alike.any { a.text in it && b.text in it }
}
