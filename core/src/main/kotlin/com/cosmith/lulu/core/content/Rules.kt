package com.cosmith.lulu.core.content

/**
 * A reading rule, shown on one screen before the child meets it in syllables and
 * words: the same letter in two words, saying two different sounds. S in « sapin »
 * and in « rose », C in « café » and in « citron ». Not graded: the syllables and
 * words that follow ask about it.
 *
 * @param sound the contextual sound the rule brings ([Curriculum.contextual]).
 * @param usual a word where the letter makes its usual sound.
 * @param changed a word where it makes [sound].
 * @param phrase what Lulu says between the two words.
 */
data class Rule(val sound: Sound, val usual: Word, val changed: Word, val phrase: String) : Item {
    override val id: String get() = Rules.PREFIX + sound.id
    override val parts: List<Part> get() = listOf(Part(sound))
    override val spoken: String get() = phrase
}

object Rules {
    const val PREFIX = "rule:"

    val all: List<Rule> by lazy {
        fun w(text: String) = Words.find(Words.PREFIX + text) ?: error("no word $text")
        listOf(
            Rule(Curriculum["s_z"], w("sapin"), w("rose"), "Entre deux voyelles, le S fait zzz."),
            Rule(Curriculum["c_soft"], w("café"), w("citron"), "Devant E et I, le C fait sss."),
            Rule(Curriculum["g_soft"], w("tigre"), w("girafe"), "Devant E et I, le G fait jjj."),
        )
    }

    private val byId: Map<String, Rule> by lazy { all.associateBy { it.id } }

    fun find(id: String): Rule? = byId[id]

    /** The rule a contextual sound needs, if any. */
    fun forSound(soundId: String): Rule? = all.firstOrNull { it.sound.id == soundId }
}
