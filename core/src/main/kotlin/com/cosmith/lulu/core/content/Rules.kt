package com.cosmith.lulu.core.content

/**
 * A reading rule, shown on one screen before the child meets it in syllables and
 * words: the same letters in two words, read two ways. S in « sapin » and in « rose »,
 * C in « café » and in « citron », the H of « hibou » that is not said. Not graded:
 * the syllables and words that follow ask about it.
 *
 * @param key the rule's id, after [Rules.PREFIX].
 * @param sound the contextual sound the rule brings ([Curriculum.contextual]), or null
 * for letters that are not said.
 * @param silent the silent letters the rule is about (« h », « ent »), when [sound] is null.
 * @param usual a word where the letters are read the usual way.
 * @param changed a word where the rule applies.
 * @param phrase what Lulu says after the two words.
 */
data class Rule(
    val key: String,
    val sound: Sound?,
    val silent: String?,
    val usual: Word,
    val changed: Word,
    val phrase: String,
) : Item {
    override val id: String get() = Rules.PREFIX + key
    override val parts: List<Part> get() = listOf(if (sound != null) Part(sound) else Part(null, silent))
    override val spoken: String get() = phrase

    /** The item needs this rule: it has its sound, or its silent letters. */
    fun appliesTo(item: Item): Boolean =
        if (sound != null) item.sounds.any { it.id == sound.id } else item.parts.any { it.silent == silent }
}

object Rules {
    const val PREFIX = "rule:"

    val all: List<Rule> by lazy {
        fun w(text: String) = Words.find(Words.PREFIX + text) ?: error("no word $text")
        fun sound(id: String, usual: String, changed: String, phrase: String) =
            Rule(id, Curriculum[id], null, w(usual), w(changed), phrase)
        fun silent(letters: String, usual: String, changed: String, phrase: String) =
            Rule(letters, null, letters, w(usual), w(changed), phrase)
        listOf(
            sound("s_z", "sapin", "rose", "Entre deux voyelles, le S fait zzz."),
            sound("c_soft", "café", "citron", "Devant E et I, le C fait sss."),
            sound("g_soft", "tigre", "girafe", "Devant E et I, le G fait jjj."),
            silent("h", "olive", "hibou", "Le H ne se dit pas."),
            sound("e_open", "cheval", "veste", "Devant deux consonnes, le E fait è."),
            sound("t_s", "tomate", "potion", "Devant I O N, le T fait souvent sss."),
            silent("ent", "dent", "chantent", "À la fin des verbes, E N T ne se dit pas."),
        )
    }

    private val byId: Map<String, Rule> by lazy { all.associateBy { it.id } }

    fun find(id: String): Rule? = byId[id]

    /** The rules an item needs before the child can read it. */
    fun needed(item: Item): List<Rule> = all.filter { it.appliesTo(item) }
}
